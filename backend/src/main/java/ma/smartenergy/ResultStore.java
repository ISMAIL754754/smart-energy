package ma.smartenergy;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
public class ResultStore {

    private final JdbcClient jdbc;

    ResultStore(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    /** Remplace les résultats précédents du même type pour ce bâtiment. */
    @Transactional
    public void replace(long buildingId, String type, List<Map<String, Object>> rows, String valueKey, String version) {
        jdbc.sql("DELETE FROM results WHERE building_id = :id AND type = :type")
                .param("id", buildingId).param("type", type).update();
        for (var row : rows) {
            insert(buildingId, type, LocalDate.parse((String) row.get("date")), (Number) row.get(valueKey), version);
        }
    }

    @Transactional
    public void quality(long buildingId, LocalDate date, Number score) {
        jdbc.sql("DELETE FROM results WHERE building_id = :id AND type = 'QUALITE' AND results.date = :date")
                .param("id", buildingId).param("date", date).update();
        insert(buildingId, "QUALITE", date, score, null);
    }

    private void insert(long buildingId, String type, LocalDate date, Number value, String version) {
        jdbc.sql("INSERT INTO results (building_id, type, date, valeur, version_modele) "
                        + "VALUES (:building, :type, :date, :value, :version)")
                .param("building", buildingId)
                .param("type", type)
                .param("date", date)
                .param("value", value.doubleValue())
                .param("version", version)
                .update();
    }
}
