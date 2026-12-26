import datetime as dt
from pathlib import Path
import joblib
import pandas as pd
from fastapi import FastAPI, HTTPException
from pydantic import BaseModel, Field
from app.features import COLS, daily, make_features, ratio

app = FastAPI(title="Smart Energy ML")
bundle = joblib.load(Path(__file__).resolve().parents[1] / "model/model.joblib")


class Reading(BaseModel):
    building_id: int
    date: dt.date
    kwh: float | None = None


class Request(BaseModel):
    readings: list[Reading] = Field(min_length=1)


class PredictRequest(Request):
    horizon: int = Field(7, ge=1, le=7)


def frame(req):
    df = pd.DataFrame([r.model_dump() for r in req.readings])
    df["date"] = pd.to_datetime(df["date"])
    df["kwh"] = df["kwh"].astype(float)
    return df


@app.get("/health")
def health():
    return {"status": "ok", "model": bundle["version"]}


@app.post("/ml/predict")
def predict(req: PredictRequest):
    out = []
    for bid, g in frame(req).dropna(subset=["kwh"]).groupby("building_id"):
        s = daily(g)
        if len(s) < 35:
            raise HTTPException(422, f"Bâtiment {bid} : 35 jours d'historique minimum")
        future = pd.date_range(s.index[-1] + pd.Timedelta(days=1), periods=req.horizon)
        x = make_features(s.reindex(s.index.append(future))).loc[future, COLS]
        out += [{"building_id": int(bid), "date": d.date(), "kwh": round(float(v), 2)}
                for d, v in zip(future, bundle["model"].predict(x))]
    return {"version": bundle["version"], "predictions": out}


@app.post("/ml/anomalies")
def anomalies(req: Request):
    out = []
    df = frame(req).dropna(subset=["kwh"])
    for bid, g in df.groupby("building_id"):
        if len(g) < 30:
            raise HTTPException(422, f"Bâtiment {bid} : 30 relevés minimum")
        x = ratio(g).to_numpy().reshape(-1, 1)
        flags, scores = bundle["detector"].predict(x), bundle["detector"].decision_function(x)
        out += [{"building_id": int(bid), "date": d.date(), "kwh": k, "score": round(float(sc), 4)}
                for d, k, f, sc in zip(g.date, g.kwh, flags, scores) if f == -1]
    return {"anomalies": out}


@app.post("/ml/quality")
def quality(req: Request):
    df = frame(req)
    missing = int(df.kwh.isna().sum())
    duplicates = int(df.duplicated(["building_id", "date"]).sum())
    negative = int((df.kwh < 0).sum())
    bad = df.kwh.isna() | (df.kwh < 0) | df.duplicated(["building_id", "date"])
    return {"rows": len(df), "missing": missing, "duplicates": duplicates, "negative": negative,
            "score": round(100 * (1 - bad.sum() / len(df)), 1)}
