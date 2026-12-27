-- Exploration et suppression d'un dataset, lecture des anomalies par bâtiment.
CREATE INDEX idx_readings_dataset ON readings (dataset_id);
CREATE INDEX idx_results_building ON results (building_id, type, date);
