# Contrat d’API

## Backend, base `/api`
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

### Routes ajoutées
| Méthode et route | Paramètres | Réponse |
|---|---|---|
| GET /datasets/{id} | | `{dataset,colonnes,statistiques,lignes}` (exploration) |
| GET /analytics/buildings | `from,to` | total, moyenne, min, max par bâtiment, classés |
| GET /analytics/correlations | `from,to` | `[{a,b,correlation}]` |

### Droits
| Action | UTILISATEUR | ANALYSTE | ADMIN |
|---|---|---|---|
| Profil | oui | oui | oui |
| Bâtiments, relevés, analyses, ML | ses bâtiments (`responsableId`) | tous | tous |
| Import, datasets | non | oui (supprime les siens) | oui |
| Utilisateurs, création et modification des bâtiments | non | non | oui |

### Détails
- `/buildings` accepte aussi `responsableId`. `POST /users` attend `{nom,email,motDePasse,role}`, `PUT /users/{id}` attend `{nom,email,role}`.
- Mot de passe : 8 à 72 caractères. Jeton valable 120 minutes (`JWT_EXPIRATION_MINUTES`).
- Codes d’erreur : 400 requête illisible, 401, 403, 404, 409 conflit, 422 validation, 503 service ML indisponible.
- `buildingId`, `from` et `to` sont facultatifs sur `/readings` et `/analytics/kpis`.
- `nbAnomalies` compte les anomalies enregistrées : appeler `/anomalies` avant `/analytics/kpis`.
- `/quality` renvoie `{score,date,origine:"import"}` pour le dernier fichier importé, sinon le calcul sur les relevés en base (`origine:"base"`).
- Import : une ligne sans kWh, négative, en double, datée dans le futur ou d’un bâtiment inconnu est rejetée avec son motif.

### Exemple
```bash
TOKEN=$(curl -s localhost:8081/api/auth/login -H 'Content-Type: application/json' \
  -d '{"email":"admin@smartenergy.ma","motDePasse":"<ADMIN_PASSWORD>"}' | python3 -c 'import sys,json;print(json.load(sys.stdin)["token"])')
curl -H "Authorization: Bearer $TOKEN" localhost:8081/api/analytics/kpis
curl -H "Authorization: Bearer $TOKEN" -F file=@ml/data/consumption_raw.csv -F titre=Essai localhost:8081/api/datasets/import
```

## Service ML (prêt), port 8000, documentation sur `/docs`
Corps commun : `{"readings":[{"building_id":1,"date":"2026-09-01","kwh":412.5}]}`

| Route | Condition | Réponse |
|---|---|---|
| POST /ml/predict (`horizon` 1 à 7) | 35 jours d’historique par bâtiment | `{version,predictions:[{building_id,date,kwh}]}` |
| POST /ml/anomalies | 30 relevés par bâtiment | `{anomalies:[{building_id,date,kwh,score}]}` |
| POST /ml/quality (`kwh` peut être null) | 1 relevé | `{rows,missing,duplicates,negative,score}` |

Envoyer au moins 3 mois d’historique pour des anomalies fiables.
