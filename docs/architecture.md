# Architecture

## Problème métier
Suivre la consommation électrique de bâtiments, repérer les surconsommations et prévoir les 7 prochains jours.

## Utilisateurs
Visiteur, Utilisateur, Analyste, Administrateur.

## Composants
```mermaid
flowchart LR
  W[Web React] --> A[API Spring Boot]
  M[Mobile Flutter] --> A
  A --> DB[(PostgreSQL)]
  A --> ML[Service FastAPI]
```
Seul le backend accède à la base. Le service ML est sans état : il reçoit les relevés et renvoie les résultats, que le backend enregistre dans `results`.

## Modèle de données
`users` 1-n `datasets` ; `buildings` 1-n `readings` et `results` ; `datasets` 1-n `readings`.
Schéma : `backend/src/main/resources/db/migration/V1__schema.sql`.

## KPI
| KPI | Formule |
|---|---|
| Consommation totale | somme des kWh de la période |
| Moyenne journalière | total / nombre de jours avec relevé |
| Pic | maximum journalier |
| Variation mensuelle | (moyenne/jour du mois − moyenne/jour du mois précédent) / mois précédent × 100 |
| Anomalies | nombre d’anomalies sur la période |
