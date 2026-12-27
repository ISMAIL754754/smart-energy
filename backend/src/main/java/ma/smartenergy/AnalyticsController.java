package ma.smartenergy;

import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/analytics")
public class AnalyticsController {

    private final JdbcClient jdbc;
    private final Access access;

    AnalyticsController(JdbcClient jdbc, Access access) {
        this.jdbc = jdbc;
        this.access = access;
    }

    @GetMapping("/kpis")
    Map<String, Object> kpis(Authentication auth,
                             @RequestParam(required = false) Long buildingId,
                             @RequestParam(required = false) LocalDate from,
                             @RequestParam(required = false) LocalDate to) {
        var ids = access.scope(auth, buildingId);
        var period = new Period(from, to);
        var result = new HashMap<>(jdbc.sql("""
                        SELECT coalesce(sum(jour), 0) AS total,
                               round(avg(jour), 2) AS "moyenneJour",
                               max(jour) AS pic
                        FROM (SELECT sum(kwh) AS jour FROM readings
                              WHERE building_id IN (:ids) AND date BETWEEN :from AND :to AND kwh IS NOT NULL
                              GROUP BY date) j
                        """)
                .param("ids", ids).param("from", period.from()).param("to", period.to())
                .query().singleRow());

        // Dernier mois de la période comparé au mois précédent (moyenne par jour avec relevé).
        var variation = jdbc.sql("""
                        WITH jours AS (SELECT date AS d, sum(kwh) AS jour FROM readings
                                       WHERE building_id IN (:ids) AND date <= :to AND kwh IS NOT NULL
                                       GROUP BY date),
                             dernier AS (SELECT date_trunc('month', max(d))::date AS mois FROM jours WHERE d >= :from),
                             moyennes AS (SELECT avg(jour) FILTER (WHERE d >= mois) AS actuel,
                                                 avg(jour) FILTER (WHERE d < mois
                                                     AND d >= (mois - INTERVAL '1 month')) AS precedent
                                          FROM jours, dernier)
                        SELECT round((actuel - precedent) / nullif(precedent, 0) * 100, 2) AS v FROM moyennes
                        """)
                .param("ids", ids).param("from", period.from()).param("to", period.to())
                .query().singleRow();
        result.put("variationMois", variation.get("v"));

        result.put("nbAnomalies", jdbc.sql("SELECT count(*) FROM results WHERE type = 'ANOMALIE' "
                        + "AND building_id IN (:ids) AND results.date BETWEEN :from AND :to")
                .param("ids", ids).param("from", period.from()).param("to", period.to())
                .query(Long.class).single());
        return result;
    }

    /** Répartition, classement et comparaison entre bâtiments. */
    @GetMapping("/buildings")
    List<Map<String, Object>> byBuilding(Authentication auth,
                                         @RequestParam(required = false) LocalDate from,
                                         @RequestParam(required = false) LocalDate to) {
        var period = new Period(from, to);
        return jdbc.sql("""
                        SELECT b.id AS "buildingId", b.nom, sum(r.kwh) AS total, round(avg(r.kwh), 2) AS moyenne,
                               min(r.kwh) AS minimum, max(r.kwh) AS maximum
                        FROM readings r JOIN buildings b ON b.id = r.building_id
                        WHERE b.id IN (:ids) AND r.date BETWEEN :from AND :to AND r.kwh IS NOT NULL
                        GROUP BY b.id, b.nom ORDER BY total DESC
                        """)
                .param("ids", access.scope(auth, null))
                .param("from", period.from()).param("to", period.to())
                .query().listOfRows();
    }

    /** Corrélation de Pearson des consommations journalières entre paires de bâtiments. */
    @GetMapping("/correlations")
    List<Map<String, Object>> correlations(Authentication auth,
                                           @RequestParam(required = false) LocalDate from,
                                           @RequestParam(required = false) LocalDate to) {
        var period = new Period(from, to);
        return jdbc.sql("""
                        SELECT a.nom AS a, b.nom AS b, round(corr(x.kwh, y.kwh)::numeric, 3) AS correlation
                        FROM readings x
                        JOIN readings y ON x.date = y.date AND x.building_id < y.building_id
                        JOIN buildings a ON a.id = x.building_id
                        JOIN buildings b ON b.id = y.building_id
                        WHERE x.building_id IN (:ids) AND y.building_id IN (:ids) AND x.date BETWEEN :from AND :to
                        GROUP BY a.nom, b.nom ORDER BY a.nom, b.nom
                        """)
                .param("ids", access.scope(auth, null))
                .param("from", period.from()).param("to", period.to())
                .query().listOfRows();
    }
}
