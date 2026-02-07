import json
import os
import threading
import time
from typing import Callable

import pika


def _conn_params() -> pika.ConnectionParameters:
    host = os.getenv("RABBITMQ_HOST", "localhost")
    port = int(os.getenv("RABBITMQ_PORT", "5672"))
    username = os.getenv("RABBITMQ_USERNAME", "guest")
    password = os.getenv("RABBITMQ_PASSWORD", "guest")
    credentials = pika.PlainCredentials(username, password)
    return pika.ConnectionParameters(host=host, port=port, credentials=credentials, heartbeat=30)


def publish(routing_key: str, payload: dict) -> None:
    params = _conn_params()
    with pika.BlockingConnection(params) as conn:
        ch = conn.channel()
        # default exchange; routing_key == queue name
        ch.queue_declare(queue=routing_key, durable=True)
        ch.basic_publish(
            exchange="",
            routing_key=routing_key,
            body=json.dumps(payload).encode("utf-8"),
        )


def start_consumer(queue_name: str, on_message: Callable[[dict], None]) -> threading.Thread:
    def _run() -> None:
        while True:
            try:
                params = _conn_params()
                conn = pika.BlockingConnection(params)
                ch = conn.channel()
                ch.queue_declare(queue=queue_name, durable=True)

                def _callback(_ch, _method, _props, body: bytes):
                    try:
                        msg = json.loads(body.decode("utf-8"))
                        on_message(msg)
                    except Exception:
                        # MVP: swallow malformed messages
                        pass

                ch.basic_consume(queue=queue_name, on_message_callback=_callback, auto_ack=True)
                ch.start_consuming()
            except Exception:
                time.sleep(2)

    t = threading.Thread(target=_run, name=f"rabbit-consumer-{queue_name}", daemon=True)
    t.start()
    return t

