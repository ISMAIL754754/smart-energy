package ma.smartenergy;

import java.util.List;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Component;

/** Un UTILISATEUR ne voit que ses bâtiments ; ANALYSTE et ADMIN les voient tous. */
@Component
public class Access {

    private final JdbcClient jdbc;

    Access(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    static long userId(Authentication auth) {
        return Long.parseLong(auth.getName());
    }

    static boolean has(Authentication auth, String role) {
        return auth.getAuthorities().stream().anyMatch(a -> ("ROLE_" + role).equals(a.getAuthority()));
    }

    static boolean seesAll(Authentication auth) {
        return has(auth, "ADMIN") || has(auth, "ANALYSTE");
    }

    void check(Authentication auth, long buildingId) {
        var rows = jdbc.sql("SELECT responsable_id FROM buildings WHERE id = :id")
                .param("id", buildingId).query().listOfRows();
        if (rows.isEmpty()) {
            throw ApiException.notFound("Bâtiment introuvable");
        }
        Number owner = (Number) rows.get(0).get("responsable_id");
        if (!seesAll(auth) && (owner == null || owner.longValue() != userId(auth))) {
            throw ApiException.forbidden();
        }
    }

    /** Bâtiments visibles, ou seulement celui demandé. La liste contient -1 si elle serait vide. */
    List<Long> scope(Authentication auth, Long buildingId) {
        if (buildingId != null) {
            check(auth, buildingId);
            return List.of(buildingId);
        }
        List<Long> ids = jdbc.sql("SELECT id FROM buildings WHERE :tous OR responsable_id = :user")
                .param("tous", seesAll(auth))
                .param("user", userId(auth))
                .query(Long.class).list();
        return ids.isEmpty() ? List.of(-1L) : ids;
    }
}
