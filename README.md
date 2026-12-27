# Smart Energy Data Platform

## Lancement
```bash
cp .env.example .env      # puis changer les mots de passe
docker compose up --build
```
| Service | Adresse |
|---|---|
| Web | http://localhost:3000 |
| API | http://localhost:8081/api/actuator/health |
| ML | http://localhost:8000/docs |
| PostgreSQL | localhost:5432 |

Versions : Java 21, Spring Boot 4.2.1, PostgreSQL 17, Node 22, Python 3.12 (détail : `ml/requirements.txt`, `web/package-lock.json`).

## ML en local
```bash
cd ml
pip install -r requirements.txt
python data/generate.py && python data/clean.py
python -m app.train
python -m pytest -q
uvicorn app.main:app --reload
```

## Mobile (première fois)
Flutter 3.35 ou plus récent.
```bash
cd mobile
flutter create . && rm -rf test
flutter run     # téléphone réel : ajouter --dart-define=API_URL=http://<IP du PC>:8081/api
```
Pour une API en HTTP, autoriser le trafic non chiffré dans le manifeste Android de développement (`android:usesCleartextTraffic="true"`).

## Première utilisation (démonstration)
1. `.env` : définir `JWT_SECRET` (32 caractères minimum), `ADMIN_EMAIL`, `ADMIN_PASSWORD`. Un ancien `.env` doit recevoir les deux variables `ADMIN_*`.
2. Ouvrir http://localhost:3000 et se connecter avec le compte administrateur.
3. Administration : créer `Administration`, `Bibliotheque`, `Laboratoires`, `Amphitheatres`, `Residence`.
4. Datasets : importer `ml/data/consumption_raw.csv`. Les lignes en double ou sans valeur sont signalées.
5. Tableau de bord : KPI, courbes, prévision, anomalies, qualité.
6. Créer un compte utilisateur, le désigner responsable d’un bâtiment.
7. Mobile : se connecter avec ce compte, saisir un relevé, puis le retrouver dans « Relevés » sur le Web.

## Tests
```bash
cp .env.example .env
docker compose up -d db
cd backend && mvn verify      # Java 21 ; utilise la base locale, chaque test est annulé
```
Les tests supposent le mot de passe `changez-moi` pour la base (sinon définir `SPRING_DATASOURCE_PASSWORD`). Ils couvrent l’authentification et les rôles, l’import et la saisie.

Documentation de l’API : `docs/contrat-api.md`.

## Limites
- Données simulées ; le modèle ignore la météo et les jours fériés.
- Photo du compteur (facultative) non réalisée.
- Sur mobile, le jeton reste en mémoire : reconnexion à chaque lancement.
- Sur le Web, le jeton est dans `localStorage` (exposé en cas de faille XSS).
- Pas de HTTPS, de limitation des tentatives de connexion ni de jeton de rafraîchissement.
- Les listes de relevés ne sont pas paginées côté serveur.
- Un relevé erroné se corrige seulement en supprimant son dataset (import) ; une saisie manuelle n’est pas modifiable.
- Prévisions et anomalies sont recalculées à chaque affichage du tableau de bord.

## Améliorations possibles
Modification des relevés, pagination serveur, photo du compteur, stockage sécurisé du jeton mobile, tâche planifiée pour les prévisions, météo et calendrier dans le modèle.
