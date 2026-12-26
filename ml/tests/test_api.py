from datetime import date, timedelta
from fastapi.testclient import TestClient
from app.main import app

client = TestClient(app)


def readings(n=60):
    return [{"building_id": 1, "date": str(date(2026, 9, 1) + timedelta(i)), "kwh": 400 + i % 7} for i in range(n)]


def test_predict():
    r = client.post("/ml/predict", json={"readings": readings(), "horizon": 7})
    assert r.status_code == 200 and len(r.json()["predictions"]) == 7


def test_anomaly_detected():
    data = readings()
    data[30]["kwh"] = 1200
    r = client.post("/ml/anomalies", json={"readings": data})
    assert data[30]["date"] in [a["date"] for a in r.json()["anomalies"]]


def test_quality():
    data = readings(10)
    data[0]["kwh"] = None
    assert client.post("/ml/quality", json={"readings": data}).json()["score"] == 90.0


def test_history_too_short():
    assert client.post("/ml/predict", json={"readings": readings(10)}).status_code == 422
