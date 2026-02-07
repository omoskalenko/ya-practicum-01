from datetime import datetime, timezone
import os
import threading
import time
from uuid import UUID

import requests
from fastapi import Depends, FastAPI, HTTPException, Query
from sqlalchemy import select, desc, text
from sqlalchemy.orm import Session

from .db import Base, SessionLocal, engine
from .models import TelemetryData
from .schemas import HealthOut, TelemetryIn, TelemetryOut
from .rabbit import publish, start_consumer


app = FastAPI(title="Telemetry Service", version="0.1.0")

_legacy_lock = threading.Lock()
_legacy_sensor_to_device: dict[int, UUID] = {}


def _parse_rfc3339(ts: str) -> datetime:
    # Go's time.Time marshals as RFC3339, e.g. "2026-02-06T10:00:00Z"
    # Python's fromisoformat doesn't like 'Z', so convert it.
    if ts.endswith("Z"):
        ts = ts[:-1] + "+00:00"
    return datetime.fromisoformat(ts)


def _normalize_unit(unit: str | None) -> str | None:
    if not unit:
        return None
    return unit.replace("°", "")


def _save_telemetry_row(
    *,
    db: Session,
    device_id: UUID,
    metric: str,
    value: float,
    unit: str | None,
    recorded_at: datetime,
) -> TelemetryData:
    row = TelemetryData(
        device_id=device_id,
        metric=metric,
        value=value,
        unit=unit,
        recorded_at=recorded_at,
        created_at=datetime.now(timezone.utc),
    )
    db.add(row)
    db.commit()
    db.refresh(row)

    publish(
        "telemetry.data_saved",
        {
            "event": "telemetry.data_saved",
            "telemetry_id": str(row.id),
            "device_id": str(row.device_id),
            "metric": row.metric,
            "value": row.value,
            "unit": row.unit,
            "recorded_at": row.recorded_at.isoformat(),
            "occurred_at": datetime.now(timezone.utc).isoformat(),
        },
    )

    return row


def get_db():
    db = SessionLocal()
    try:
        yield db
    finally:
        db.close()


@app.on_event("startup")
def on_startup():
    Base.metadata.create_all(bind=engine)

    # Load pre-seeded legacy mappings from telemetry DB (transition period).
    # This keeps the demo deterministic without calling other services.
    try:
        with engine.connect() as conn:
            rows = conn.execute(text("SELECT legacy_sensor_id, device_id FROM legacy_device_mappings")).all()
        with _legacy_lock:
            for legacy_sensor_id, device_id in rows:
                try:
                    _legacy_sensor_to_device[int(legacy_sensor_id)] = UUID(str(device_id))
                except Exception:
                    continue
    except Exception:
        # Table may not exist (or DB not yet initialized) – we still can learn mappings from events.
        pass

    # Optional: listen for device.registered (for demo / future enrichment)
    def _on_device_registered(_msg: dict) -> None:
        # MVP: remember legacy devices to poll Temperature API (transition period).
        try:
            device_id_raw = _msg.get("device_id") or _msg.get("deviceId")
            legacy_sensor_id = _msg.get("legacy_sensor_id")
            if legacy_sensor_id is None:
                legacy_sensor_id = _msg.get("legacySensorId")

            if not device_id_raw or legacy_sensor_id is None:
                return

            device_id = UUID(str(device_id_raw))
            sensor_id_int = int(legacy_sensor_id)

            with _legacy_lock:
                _legacy_sensor_to_device[sensor_id_int] = device_id
        except Exception:
            # MVP: swallow malformed messages
            return

    start_consumer("device.registered", _on_device_registered)

    # Transition period: poll Temperature API for legacy devices
    enabled = os.getenv("LEGACY_POLL_ENABLED", "true").lower() in ("1", "true", "yes", "on")
    if not enabled:
        return

    base_url = os.getenv("TEMPERATURE_API_URL", "http://temperature-api:8081").rstrip("/")
    interval_sec = int(os.getenv("LEGACY_POLL_INTERVAL_SEC", "10"))
    timeout_sec = float(os.getenv("LEGACY_POLL_TIMEOUT_SEC", "3"))

    def _poll_legacy_temperatures() -> None:
        while True:
            time.sleep(max(interval_sec, 1))

            with _legacy_lock:
                items = list(_legacy_sensor_to_device.items())

            if not items:
                continue

            for sensor_id, device_id in items:
                try:
                    r = requests.get(f"{base_url}/temperature/{sensor_id}", timeout=timeout_sec)
                    if r.status_code != 200:
                        continue
                    data = r.json()

                    value = float(data["value"])
                    unit = _normalize_unit(data.get("unit"))
                    recorded_at = _parse_rfc3339(str(data["timestamp"]))

                    db = SessionLocal()
                    try:
                        _save_telemetry_row(
                            db=db,
                            device_id=device_id,
                            metric="temperature",
                            value=value,
                            unit=unit,
                            recorded_at=recorded_at,
                        )
                    finally:
                        db.close()
                except Exception:
                    # MVP: best-effort polling
                    continue

    t = threading.Thread(target=_poll_legacy_temperatures, name="legacy-temperature-poller", daemon=True)
    t.start()


@app.get("/health", response_model=HealthOut)
def health():
    return {"status": "ok"}


@app.post("/v1/telemetry", response_model=TelemetryOut)
def ingest(payload: TelemetryIn, db: Session = Depends(get_db)):
    row = _save_telemetry_row(
        db=db,
        device_id=payload.device_id,
        metric=payload.metric,
        value=payload.value,
        unit=payload.unit,
        recorded_at=payload.recorded_at,
    )
    return TelemetryOut(
        id=row.id,
        device_id=row.device_id,
        metric=row.metric,
        value=row.value,
        unit=row.unit,
        recorded_at=row.recorded_at,
        created_at=row.created_at,
    )


@app.get("/v1/telemetry", response_model=list[TelemetryOut])
def query(
    device_id: UUID,
    metric: str | None = None,
    from_: datetime | None = Query(default=None, alias="from"),
    to_: datetime | None = Query(default=None, alias="to"),
    limit: int = 100,
    db: Session = Depends(get_db),
):
    if limit < 1 or limit > 1000:
        raise HTTPException(status_code=400, detail="limit must be 1..1000")

    stmt = select(TelemetryData).where(TelemetryData.device_id == device_id)
    if metric:
        stmt = stmt.where(TelemetryData.metric == metric)
    if from_:
        stmt = stmt.where(TelemetryData.recorded_at >= from_)
    if to_:
        stmt = stmt.where(TelemetryData.recorded_at <= to_)
    stmt = stmt.order_by(desc(TelemetryData.recorded_at)).limit(limit)

    rows = db.execute(stmt).scalars().all()
    return [
        TelemetryOut(
            id=r.id,
            device_id=r.device_id,
            metric=r.metric,
            value=r.value,
            unit=r.unit,
            recorded_at=r.recorded_at,
            created_at=r.created_at,
        )
        for r in rows
    ]


@app.get("/v1/telemetry/latest", response_model=TelemetryOut)
def latest(device_id: UUID, metric: str, db: Session = Depends(get_db)):
    stmt = (
        select(TelemetryData)
        .where(TelemetryData.device_id == device_id, TelemetryData.metric == metric)
        .order_by(desc(TelemetryData.recorded_at))
        .limit(1)
    )
    row = db.execute(stmt).scalars().first()
    if not row:
        raise HTTPException(status_code=404, detail="not found")
    return TelemetryOut(
        id=row.id,
        device_id=row.device_id,
        metric=row.metric,
        value=row.value,
        unit=row.unit,
        recorded_at=row.recorded_at,
        created_at=row.created_at,
    )

