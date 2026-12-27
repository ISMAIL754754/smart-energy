package ma.smartenergy;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Import CSV au format building,date,kwh. Les lignes invalides sont signalées, pas enregistrées. */
@Service
public class ImportService {

    record Rejected(int ligne, String motif) {
    }

    record Report(long datasetId, int importees, List<Rejected> rejetees) {
    }

    private static final BigDecimal MAX_KWH = new BigDecimal("99999999.99");

    private final JdbcClient jdbc;
    private final MlClient ml;
    private final ResultStore results;

    ImportService(JdbcClient jdbc, MlClient ml, ResultStore results) {
        this.jdbc = jdbc;
        this.ml = ml;
        this.results = results;
    }

    @Transactional
    public Report run(byte[] content, String titre, String description, String categorie, String source, long userId) {
        String text = new String(content, StandardCharsets.UTF_8).replace("\uFEFF", "");
        List<String> lines = text.lines().toList();
        if (lines.isEmpty() || !lines.get(0).replace(" ", "").equalsIgnoreCase("building,date,kwh")) {
            throw ApiException.invalid("En-tête attendu : building,date,kwh");
        }

        Map<String, Long> buildings = new HashMap<>();
        jdbc.sql("SELECT id, nom FROM buildings").query().listOfRows()
                .forEach(b -> buildings.put((String) b.get("nom"), ((Number) b.get("id")).longValue()));

        long datasetId = jdbc.sql("INSERT INTO datasets (titre, description, categorie, source, proprietaire_id) "
                        + "VALUES (:titre, :description, :categorie, :source, :user) RETURNING id")
                .param("titre", titre)
                .param("description", description)
                .param("categorie", categorie)
                .param("source", source)
                .param("user", userId)
                .query(Long.class).single();

        List<Rejected> rejected = new ArrayList<>();
        Map<Long, List<Map<String, Object>>> raw = new LinkedHashMap<>();
        var seen = new HashSet<String>();
        int total = 0;
        int imported = 0;
        int missing = 0;
        int duplicates = 0;
        int negative = 0;

        for (int i = 1; i < lines.size(); i++) {
            if (lines.get(i).isBlank()) {
                continue;
            }
            total++;
            int number = i + 1;
            String[] cells = lines.get(i).split(",", -1);
            if (cells.length != 3) {
                rejected.add(new Rejected(number, "3 colonnes attendues"));
                continue;
            }
            Long building = buildings.get(cells[0].trim());
            if (building == null) {
                rejected.add(new Rejected(number, "Bâtiment inconnu : " + cells[0].trim()));
                continue;
            }
            LocalDate date;
            try {
                date = LocalDate.parse(cells[1].trim());
            } catch (DateTimeParseException e) {
                rejected.add(new Rejected(number, "Date invalide (AAAA-MM-JJ)"));
                continue;
            }
            if (date.isAfter(LocalDate.now()) || date.getYear() < 1900) {
                rejected.add(new Rejected(number, "Date hors limites"));
                continue;
            }
            BigDecimal kwh = null;
            String value = cells[2].trim();
            if (!value.isEmpty()) {
                try {
                    kwh = new BigDecimal(value);
                } catch (NumberFormatException e) {
                    rejected.add(new Rejected(number, "kwh non numérique"));
                    continue;
                }
                if (kwh.abs().compareTo(MAX_KWH) > 0) {
                    rejected.add(new Rejected(number, "kwh trop grand"));
                    continue;
                }
            }
            // La qualité se calcule sur le fichier brut : manquants, doublons et négatifs compris.
            var reading = new HashMap<String, Object>();
            reading.put("building_id", building);
            reading.put("date", date.toString());
            reading.put("kwh", kwh);
            raw.computeIfAbsent(building, k -> new ArrayList<>()).add(reading);

            if (!seen.add(building + "|" + date)) {
                duplicates++;
                rejected.add(new Rejected(number, "Doublon dans le fichier"));
                continue;
            }
            if (kwh == null) {
                missing++;
                rejected.add(new Rejected(number, "kwh manquant"));
                continue;
            }
            if (kwh.signum() < 0) {
                negative++;
                rejected.add(new Rejected(number, "kwh négatif"));
                continue;
            }
            int inserted = jdbc.sql("INSERT INTO readings (building_id, dataset_id, date, kwh, saisi_par) "
                            + "VALUES (:building, :dataset, :date, :kwh, :user) "
                            + "ON CONFLICT (building_id, date) DO NOTHING")
                    .param("building", building)
                    .param("dataset", datasetId)
                    .param("date", date)
                    .param("kwh", kwh)
                    .param("user", userId)
                    .update();
            if (inserted == 0) {
                rejected.add(new Rejected(number, "Relevé déjà enregistré"));
            } else {
                imported++;
            }
        }

        jdbc.sql("UPDATE datasets SET nb_lignes = :lignes, nb_manquantes = :manquantes, "
                        + "nb_doublons = :doublons, nb_negatives = :negatives WHERE id = :id")
                .param("lignes", total)
                .param("manquantes", missing)
                .param("doublons", duplicates)
                .param("negatives", negative)
                .param("id", datasetId)
                .update();

        saveQuality(raw);
        return new Report(datasetId, imported, rejected);
    }

    /** Une panne du service ML ne doit pas bloquer l'import. */
    private void saveQuality(Map<Long, List<Map<String, Object>>> raw) {
        for (var entry : raw.entrySet()) {
            try {
                var response = ml.post("/ml/quality", entry.getValue());
                results.quality(entry.getKey(), LocalDate.now(), (Number) response.get("score"));
            } catch (ApiException e) {
                return;
            }
        }
    }
}
