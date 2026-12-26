# Datasets

**Données simulées**, produites par `generate.py` (graine 42). Ce ne sont pas des mesures réelles.

- Période : 01/01/2025 au 30/11/2026, pas journalier, 5 bâtiments fictifs.
- `consumption_raw.csv` : contient des valeurs manquantes, des doublons et des anomalies ajoutés volontairement.
- `consumption_clean.csv` : après `clean.py` ; les anomalies sont conservées.
- Format d'import CSV : `building,date,kwh`.
