CREATE TABLE users (
  id BIGSERIAL PRIMARY KEY,
  nom VARCHAR(100) NOT NULL,
  email VARCHAR(150) NOT NULL UNIQUE,
  mot_de_passe_hash VARCHAR(100) NOT NULL,
  role VARCHAR(20) NOT NULL DEFAULT 'UTILISATEUR' CHECK (role IN ('UTILISATEUR','ANALYSTE','ADMIN'))
);
CREATE TABLE buildings (
  id BIGSERIAL PRIMARY KEY,
  nom VARCHAR(100) NOT NULL UNIQUE,
  type VARCHAR(50),
  ville VARCHAR(80),
  responsable_id BIGINT REFERENCES users(id)
);
CREATE TABLE datasets (
  id BIGSERIAL PRIMARY KEY,
  titre VARCHAR(150) NOT NULL,
  description TEXT,
  categorie VARCHAR(80),
  source VARCHAR(200),
  date_import TIMESTAMP NOT NULL DEFAULT now(),
  proprietaire_id BIGINT NOT NULL REFERENCES users(id)
);
CREATE TABLE readings (
  id BIGSERIAL PRIMARY KEY,
  building_id BIGINT NOT NULL REFERENCES buildings(id),
  dataset_id BIGINT REFERENCES datasets(id) ON DELETE CASCADE,
  date DATE NOT NULL,
  kwh NUMERIC(10,2) CHECK (kwh >= 0),
  saisi_par BIGINT REFERENCES users(id),
  UNIQUE (building_id, date)
);
CREATE TABLE results (
  id BIGSERIAL PRIMARY KEY,
  building_id BIGINT REFERENCES buildings(id),
  type VARCHAR(20) NOT NULL CHECK (type IN ('PREVISION','ANOMALIE','QUALITE')),
  date DATE NOT NULL,
  valeur NUMERIC(12,4) NOT NULL,
  version_modele VARCHAR(30)
);
