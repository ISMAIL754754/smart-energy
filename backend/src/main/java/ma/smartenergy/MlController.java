package ma.smartenergy;

import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** Appelle le service ML et enregistre les réponses dans la table results. */
@RestController
public class MlController {

    private final JdbcClient jdbc;
    private final Access access;
    private final MlClient ml;
    private final ResultStore results;

    MlController(JdbcClient jdbc, Access access, MlClient ml, ResultStore results) {
        this.jdbc = jdbc;
        this.access = access;
        this.ml = ml;
        this.results = results;
    }

    @GetMapping("/predictions")
    @SuppressWarnings("unchecked")
    Map<String, Object> predictions(Authentication auth, @RequestParam long buildingId) {
        access.check(auth, buildingId);
        var response = ml.post("/ml/predict", history(buildingId));
        var rows = (List<Map<String, Object>>) response.get("predictions");
        results.replace(buildingId, "PREVISION", rows, "kwh", (String) response.get("version"));
        return response;
    }

    @GetMapping("/anomalies")
    @SuppressWarnings("unchecked")
    Map<String, Object> anomalies(Authentication auth, @RequestParam long buildingId) {
        access.check(auth, buildingId);
        var response = ml.post("/ml/anomalies", history(buildingId));
        var rows = (List<Map<String, Object>>) response.get("anomalies");
        results.replace(buildingId, "ANOMALIE", rows, "score", null);
        return response;
    }

    /** Qualité du dernier fichier importé (données brutes), sinon des relevés en base. */
    @GetMapping("/quality")
    Map<String, Object> quality(Authentication auth, @RequestParam long buildingId) {
        access.check(auth, buildingId);
        var stored = jdbc.sql("SELECT valeur AS score, to_char(date, 'YYYY-MM-DD') AS date FROM results "
                        + "WHERE building_id = :id AND type = 'QUALITE' ORDER BY results.date DESC, id DESC LIMIT 1")
                .param("id", buildingId).query().listOfRows();
        if (!stored.isEmpty()) {
            var response = new HashMap<>(stored.get(0));
            response.put("origine", "import");
            return response;
        }
        var response = new HashMap<>(ml.post("/ml/quality", history(buildingId)));
        results.quality(buildingId, LocalDate.now(), (Number) response.get("score"));
        response.put("origine", "base");
        return response;
    }

    private List<Map<String, Object>> history(long buildingId) {
        var rows = jdbc.sql("SELECT building_id, to_char(date, 'YYYY-MM-DD') AS date, kwh FROM readings "
                        + "WHERE building_id = :id ORDER BY readings.date")
                .param("id", buildingId).query().listOfRows();
        if (rows.isEmpty()) {
            throw ApiException.invalid("Aucun relevé pour ce bâtiment");
        }
        return rows;
    }
}
