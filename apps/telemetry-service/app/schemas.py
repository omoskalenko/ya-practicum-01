from datetime import datetime
from uuid import UUID

from pydantic import BaseModel, Field


class TelemetryIn(BaseModel):
    device_id: UUID
    metric: str = Field(min_length=1, max_length=64)
    value: float
    unit: str | None = Field(default=None, max_length=16)
    recorded_at: datetime


class TelemetryOut(BaseModel):
    id: UUID
    device_id: UUID
    metric: str
    value: float
    unit: str | None
    recorded_at: datetime
    created_at: datetime


class HealthOut(BaseModel):
    status: str

