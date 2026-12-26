# Contrat d’API

## Backend (à développer), base `/api`
Authentification : `Authorization: Bearer <jwt>`. Erreurs : `{"status":422,"message":"..."}`.

| Méthode et route | Corps ou paramètres | Réponse |
|---|---|---|
| POST /auth/register | `{nom,email,motDePasse}` | 201 `{id,nom,email,role}` |
| POST /auth/login | `{email,motDePasse}` | `{token,role}` |
| GET, PUT /users/me | `{nom,email}` | profil |
| CRUD /users (admin), /buildings | `{nom,type,ville}` | objet ou liste |
| POST /datasets/import | multipart : `file`, `titre`, `description`, `categorie`, `source` | `{datasetId,importees,rejetees:[{ligne,motif}]}` |
| GET /datasets, DELETE /datasets/{id} | | liste, 204 |
| GET /readings | `buildingId,from,to` | `[{id,buildingId,date,kwh}]` |
| POST /readings | `{buildingId,date,kwh}` | 201 |
| GET /analytics/kpis | `buildingId,from,to` | `{total,moyenneJour,pic,variationMois,nbAnomalies}` |
| GET /predictions, /anomalies, /quality | `buildingId` | résultats du service ML |

CSV d’import : `building,date,kwh`. Le nom `building` correspond à `buildings.nom`.

## Service ML (prêt), port 8000, documentation sur `/docs`
Corps commun : `{"readings":[{"building_id":1,"date":"2026-09-01","kwh":412.5}]}`

| Route | Condition | Réponse |
|---|---|---|
| POST /ml/predict (`horizon` 1 à 7) | 35 jours d’historique par bâtiment | `{version,predictions:[{building_id,date,kwh}]}` |
| POST /ml/anomalies | 30 relevés par bâtiment | `{anomalies:[{building_id,date,kwh,score}]}` |
| POST /ml/quality (`kwh` peut être null) | 1 relevé | `{rows,missing,duplicates,negative,score}` |

Envoyer au moins 3 mois d’historique pour des anomalies fiables.
