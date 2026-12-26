import numpy as np
import pandas as pd

COLS = ["dayofweek", "month", "lag7", "lag14", "mean28"]


def daily(df):
    """Série journalière continue d'un bâtiment (trous interpolés)."""
    s = df.drop_duplicates("date").set_index("date")["kwh"].astype(float)
    return s.sort_index().asfreq("D").interpolate()


def make_features(s):
    return pd.DataFrame({"dayofweek": s.index.dayofweek, "month": s.index.month,
                         "lag7": s.shift(7), "lag14": s.shift(14),
                         "mean28": s.shift(7).rolling(28).mean()}, index=s.index)


def ratio(df):
    """Consommation / médiane du même jour de semaine et du même mois."""
    keys = [df.date.dt.month, df.date.dt.dayofweek]
    return (df.kwh / df.groupby(keys).kwh.transform("median").replace(0, np.nan)).fillna(1)
