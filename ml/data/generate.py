"""Génère un jeu SIMULÉ (graine fixe) avec des défauts volontaires."""
from pathlib import Path
import numpy as np
import pandas as pd

rng = np.random.default_rng(42)
dates = pd.date_range("2025-01-01", "2026-11-30")
# nom: (base kWh, facteur week-end, amplitude saisonnière)
buildings = {"Administration": (420, .45, .18), "Bibliotheque": (310, .70, .15),
             "Laboratoires": (650, .60, .10), "Amphitheatres": (280, .30, .20),
             "Residence": (500, 1.15, .25)}
frames = []
for name, (base, weekend, season) in buildings.items():
    day = dates.dayofyear.to_numpy()
    s = 1 + season * np.cos(4 * np.pi * (day - 15) / 365)  # pics hiver et été
    w = np.where(dates.dayofweek >= 5, weekend, 1.0)
    kwh = base * s * w * rng.normal(1, .05, len(dates))
    idx = rng.choice(len(dates), 12, replace=False)
    kwh[idx] *= rng.choice([0.3, 1.8], 12)                  # anomalies
    kwh[rng.choice(len(dates), 8, replace=False)] = np.nan  # manquants
    frames.append(pd.DataFrame({"building": name, "date": dates, "kwh": kwh.round(2)}))
raw = pd.concat(frames, ignore_index=True)
raw = pd.concat([raw, raw.sample(15, random_state=1)])      # doublons
raw.to_csv(Path(__file__).parent / "consumption_raw.csv", index=False)
