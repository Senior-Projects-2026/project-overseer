# Project Overseer — AI Director & Live Dashboard

FastAPI microservice that evaluates Java server telemetry, computes adaptive difficulty and enemy spawn recommendations, and serves a real-time web dashboard over Server-Sent Events (SSE).

## Quick Start (Windows)

From the `ai/` directory, run or double-click:

```powershell
.\start_dashboard.bat

```

## Manual Start (All Platforms)
```
cd ai
python -m venv .venv
.\.venv\Scripts\python.exe -m pip install -r app/requirements.txt
.\.venv\Scripts\python.exe -m uvicorn app.main:app --reload --port 8000

```
## Tests (after virtual environment is created and dependencies are installed)

```powershell
cd ai
.\.venv\Scripts\python.exe -m pytest -v --tb=short
    
```

Then open [http://127.0.0.1:8000](http://127.0.0.1:8000)

