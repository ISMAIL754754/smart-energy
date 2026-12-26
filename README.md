# Smart Energy Data Platform

## Lancement
```bash
cp .env.example .env      # puis changer les mots de passe
docker compose up --build
```
| Service | Adresse |
|---|---|
| Web | http://localhost:3000 |
| API | http://localhost:8080/api/actuator/health |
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
```bash
cd mobile
flutter create . && rm -rf test
flutter run
```
Pour une API en HTTP, autoriser le trafic non chiffré dans le manifeste Android de développement (`android:usesCleartextTraffic="true"`).

## Git
```bash
git init -b main && git add . && git commit -m "Socle du projet (phase 1)"
git remote add origin <URL_DU_DEPOT> && git push -u origin main
```

## Passation au développeur
- [ ] `docker compose up --build` démarre les 4 services
- [ ] La CI est verte sur GitHub
- [ ] Un appel à `/ml/predict` répond
- [ ] Lire `docs/contrat-api.md`

Reste à faire : authentification (ajouter Spring Security), API, Web, mobile, tests, documentation de l’API.
