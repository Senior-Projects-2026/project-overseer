from fastapi.testclient import TestClient

from app.main import app
from app.service.telemetry_history import history_store

client = TestClient(app)


def sample_payload(tick: int = 1, phase: str = "day", avg_health: float = 80.0) -> dict:
    return {
        "match_id": "test-match-1",
        "tick": tick,
        "players": {
            "alive": 2,
            "average_health": avg_health,
            "deaths_last_5_minutes": 0,
            "kills_last_5_minutes": 3,
            "average_equipment_level": 1.5,
        },
        "enemies": {
            "alive": 4,
            "killed_last_5_minutes": 3,
        },
        "world": {
            "day": 2,
            "elapsed_seconds": 60.0,
            "phase": phase,
        },
        "performance": {
            "server_tick_ms": 4.2,
            "server_load": 0.08,
        },
    }


def test_dashboard_html_served():
    history_store.clear()
    response = client.get("/")
    assert response.status_code == 200
    assert "Project Overseer" in response.text


def test_evaluate_records_history_and_updates_dashboard_api():
    history_store.clear()

    eval_res = client.post("/evaluate", json=sample_payload(tick=1, phase="night", avg_health=45.0))
    assert eval_res.status_code == 200

    dash_res = client.get("/api/dashboard")
    assert dash_res.status_code == 200
    body = dash_res.json()

    assert body["total_recorded"] == 1
    assert body["latest"]["telemetry"]["tick"] == 1
    assert "NIGHT_PHASE" in body["latest"]["decision"]["reason_codes"]
    assert 0.0 <= body["latest"]["player_stress"] <= 1.0

    clear_res = client.post("/api/dashboard/clear")
    assert clear_res.status_code == 200
    assert client.get("/api/dashboard").json()["total_recorded"] == 0
