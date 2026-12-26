# Modèle Data Science

- Cible : consommation journalière par bâtiment, horizon 1 à 7 jours.
- Variables : jour de semaine, mois, valeurs à J-7 et J-14, moyenne sur 28 jours.
- Test : les 60 derniers jours (découpage temporel).

| Modèle | MAE (kWh) | RMSE (kWh) |
|---|---|---|
| reference_j-7 | 23.15 | 37.34 |
| regression_lineaire | 23.47 | 33.54 |
| random_forest | 20.63 | 31.62 |

Retenu : Random Forest.

Anomalies : Isolation Forest sur le rapport entre la consommation et la médiane du même jour de semaine et du même mois.

## Limites
- Données simulées : les scores ne valent pas pour des bâtiments réels.
- Le gain sur la référence J-7 est modeste.
- Pas de météo ni de jours fériés.
