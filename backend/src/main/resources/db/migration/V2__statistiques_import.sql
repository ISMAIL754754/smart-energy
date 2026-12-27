-- Statistiques du fichier brut, conservées pour l'exploration des datasets.
ALTER TABLE datasets
  ADD COLUMN nb_lignes INTEGER NOT NULL DEFAULT 0,
  ADD COLUMN nb_manquantes INTEGER NOT NULL DEFAULT 0,
  ADD COLUMN nb_doublons INTEGER NOT NULL DEFAULT 0,
  ADD COLUMN nb_negatives INTEGER NOT NULL DEFAULT 0;
