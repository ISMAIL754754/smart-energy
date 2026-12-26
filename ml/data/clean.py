from pathlib import Path
import pandas as pd

here = Path(__file__).parent
df = pd.read_csv(here / "consumption_raw.csv", parse_dates=["date"])
n = len(df)
df = df.drop_duplicates(["building", "date"]).dropna(subset=["kwh"])
df = df[df.kwh >= 0].sort_values(["building", "date"])
df.to_csv(here / "consumption_clean.csv", index=False)
print(f"{n} lignes -> {len(df)} lignes propres")
