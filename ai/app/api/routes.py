import asyncio
import json
from pathlib import Path
from typing import AsyncGenerator

from fastapi import APIRouter, Query, Request
from fastapi.responses import FileResponse, StreamingResponse

from app.schemas.telemetry import GameTelemetry
from app.schemas.decisions import EvaluationResponse
from app.service.evaluation_service import evaluate_telemetry
from app.service.telemetry_history import history_store

router = APIRouter()

DASHBOARD_HTML = Path(__file__).resolve().parent.parent / "static" / "dashboard.html"


@router.get("/", include_in_schema=False)
@router.get("/dashboard", include_in_schema=False)
def dashboard_page() -> FileResponse:
    return FileResponse(DASHBOARD_HTML)


@router.post("/evaluate", response_model=EvaluationResponse)
def evaluate(telemetry: GameTelemetry) -> EvaluationResponse:
    current_score = history_store.get_current_score(telemetry.match_id)
    decision = evaluate_telemetry(telemetry, current_score=current_score)
    history_store.record(telemetry, decision)
    return decision


@router.get("/api/dashboard")
def get_dashboard_data(limit: int = Query(default=60, ge=1, le=200)) -> dict:
    return history_store.snapshot(limit=limit)


@router.get("/api/dashboard/stream")
async def stream_dashboard_data(request: Request) -> StreamingResponse:
    queue = history_store.subscribe()

    async def event_generator() -> AsyncGenerator[str, None]:
        try:
            initial = history_store.snapshot(limit=60)
            yield f"data: {json.dumps(initial)}\n\n"
            while True:
                if await request.is_disconnected():
                    break
                try:
                    payload = await asyncio.wait_for(queue.get(), timeout=15.0)
                    yield f"data: {json.dumps(payload)}\n\n"
                except asyncio.TimeoutError:
                    yield ": keep-alive\n\n"
        finally:
            history_store.unsubscribe(queue)

    return StreamingResponse(
        event_generator(),
        media_type="text/event-stream",
        headers={
            "Cache-Control": "no-cache",
            "X-Accel-Buffering": "no",
        },
    )


@router.post("/api/dashboard/clear")
def clear_dashboard_data() -> dict[str, str]:
    history_store.clear()
    return {"status": "cleared"}
