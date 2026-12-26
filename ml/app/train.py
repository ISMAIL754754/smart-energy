"""Compare les modèles, puis enregistre le meilleur et le détecteur d'anomalies."""
import json
from pathlib import Path
import joblib
import numpy as np
import pandas as pd
from sklearn.ensemble import IsolationForest, RandomForestRegressor
from sklearn.linear_model import LinearRegression
from sklearn.metrics import mean_absolute_error, root_mean_squared_error
from app.features import daily, make_features, ratio

ROOT = Path(__file__).resolve().parents[1]


def main():
    df = pd.read_csv(ROOT / "data/consumption_clean.csv", parse_dates=["date"])
    parts = []
    for _, g in df.groupby("building"):
        s = daily(g)
        parts.append(make_features(s).assign(kwh=s).dropna())
    data = pd.concat(parts)
    cut = data.index.max() - pd.Timedelta(days=60)
    train, test = data[data.index <= cut], data[data.index > cut]
    models = {"regression_lineaire": LinearRegression(),
              "random_forest": RandomForestRegressor(100, min_samples_leaf=5, random_state=42)}
    preds = {"reference_j-7": test.lag7}
    for name, m in models.items():
        preds[name] = m.fit(train.drop(columns="kwh"), train.kwh).predict(test.drop(columns="kwh"))
    scores = {n: {"MAE": round(float(mean_absolute_error(test.kwh, p)), 2),
                  "RMSE": round(float(root_mean_squared_error(test.kwh, p)), 2)} for n, p in preds.items()}
    best = min(models, key=lambda n: scores[n]["MAE"])
    models[best].fit(data.drop(columns="kwh"), data.kwh)
    r = np.concatenate([ratio(g).to_numpy() for _, g in df.groupby("building")])
    detector = IsolationForest(contamination=0.02, random_state=42).fit(r.reshape(-1, 1))
    (ROOT / "model").mkdir(exist_ok=True)
    joblib.dump({"model": models[best], "version": f"{best}-v1", "detector": detector}, ROOT / "model/model.joblib")
    (ROOT / "model/metrics.json").write_text(json.dumps(scores, indent=2))
    print(json.dumps(scores, indent=2), "\nRetenu :", best)
    return scores


if __name__ == "__main__":
    main()
