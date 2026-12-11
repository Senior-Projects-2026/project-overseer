#!/usr/bin/env bash
set -e

# chmod +x start_dashboard.sh to run this

cd "$(dirname "$0")"

VENV_PY=".venv/bin/python"
URL="http://127.0.0.1:8000"

if [ ! -x "$VENV_PY" ]; then
    echo "Creating virtual environment..."
    python3 -m venv .venv
fi

if ! "$VENV_PY" -c "import uvicorn" 2>/dev/null; then
    echo "Installing dependencies..."
    "$VENV_PY" -m pip install -r app/requirements.txt
fi

echo "Opening Overseer Dashboard at $URL ..."
if command -v xdg-open >/dev/null 2>&1; then
    # Give the server a moment to start before opening the browser
    (sleep 2 && xdg-open "$URL" >/dev/null 2>&1) &
fi

exec "$VENV_PY" -m uvicorn app.main:app --reload --port 8000
