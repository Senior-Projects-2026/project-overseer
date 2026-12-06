import asyncio
from collections import deque
from dataclasses import dataclass
from datetime import datetime, timezone
from threading import Lock
from typing import Any

from app.schemas.decisions import EvaluationResponse
from app.schemas.telemetry import GameTelemetry
from app.engine.world_pressure_engine import calculate_world_pressure


@dataclass
class TelemetryRecord:
    recorded_at: str
    telemetry: dict[str, Any]
    decision: dict[str, Any]
    player_stress: float
    world_pressure: float


class TelemetryHistoryStore:
    def __init__(self, max_entries: int = 200) -> None:
        self._records: deque[TelemetryRecord] = deque(maxlen=max_entries)
        self._scores_by_match: dict[str, float] = {}
        self._subscribers: set[tuple[asyncio.AbstractEventLoop, asyncio.Queue[dict[str, Any]]]] = set()
        self._lock = Lock()

    def get_current_score(self, match_id: str, default: float = 0.5) -> float:
        with self._lock:
            return self._scores_by_match.get(match_id, default)

    def subscribe(self) -> asyncio.Queue[dict[str, Any]]:
        loop = asyncio.get_running_loop()
        queue: asyncio.Queue[dict[str, Any]] = asyncio.Queue(maxsize=32)
        with self._lock:
            self._subscribers.add((loop, queue))
        return queue

    def unsubscribe(self, queue: asyncio.Queue[dict[str, Any]]) -> None:
        with self._lock:
            self._subscribers = {
                (loop, q) for (loop, q) in self._subscribers if q is not queue
            }

    def record(
        self,
        telemetry: GameTelemetry,
        decision: EvaluationResponse,
    ) -> None:
        pressure = round(calculate_world_pressure(telemetry), 3)
        stress = self._compute_player_stress(telemetry, pressure)

        entry = TelemetryRecord(
            recorded_at=datetime.now(timezone.utc).strftime("%H:%M:%S"),
            telemetry=telemetry.model_dump(mode="json"),
            decision=decision.model_dump(mode="json"),
            player_stress=stress,
            world_pressure=pressure,
        )

        with self._lock:
            self._scores_by_match[telemetry.match_id] = decision.difficulty.score
            self._records.append(entry)
            subscribers = list(self._subscribers)

        payload = self.snapshot(limit=60)
        self._notify_subscribers(subscribers, payload)

    def snapshot(self, limit: int = 60) -> dict[str, Any]:
        with self._lock:
            items = list(self._records)[-limit:]

        serialized = [
            {
                "recorded_at": item.recorded_at,
                "telemetry": item.telemetry,
                "decision": item.decision,
                "player_stress": item.player_stress,
                "world_pressure": item.world_pressure,
            }
            for item in items
        ]

        return {
            "total_recorded": len(serialized),
            "latest": serialized[-1] if serialized else None,
            "history": serialized,
        }

    def clear(self) -> None:
        with self._lock:
            self._records.clear()
            self._scores_by_match.clear()
            subscribers = list(self._subscribers)

        self._notify_subscribers(subscribers, self.snapshot(limit=60))

    @staticmethod
    def _notify_subscribers(
        subscribers: list[tuple[asyncio.AbstractEventLoop, asyncio.Queue[dict[str, Any]]]],
        payload: dict[str, Any],
    ) -> None:
        for loop, queue in subscribers:
            def _push(q: asyncio.Queue[dict[str, Any]] = queue) -> None:
                if q.full():
                    try:
                        q.get_nowait()
                    except asyncio.QueueEmpty:
                        pass
                try:
                    q.put_nowait(payload)
                except asyncio.QueueFull:
                    pass

            loop.call_soon_threadsafe(_push)

    @staticmethod
    def _compute_player_stress(
        telemetry: GameTelemetry,
        world_pressure: float,
    ) -> float:
        players = telemetry.players
        enemies = telemetry.enemies

        if players.alive == 0:
            return 1.0

        health_deficit = max(0.0, (100.0 - players.average_health) / 100.0)
        death_factor = min(players.deaths_last_5_minutes / 3.0, 1.0)
        ratio_factor = min(enemies.alive / max(players.alive * 4.0, 1.0), 1.0)
        pressure_factor = max(0.0, (world_pressure - 1.0) / 0.7)

        raw = (
            0.35 * health_deficit
            + 0.30 * death_factor
            + 0.20 * ratio_factor
            + 0.15 * pressure_factor
        )
        return round(max(0.0, min(raw, 1.0)), 3)


history_store = TelemetryHistoryStore()
