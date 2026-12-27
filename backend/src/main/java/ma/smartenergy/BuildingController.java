package ma.smartenergy;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.util.List;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/buildings")
public class BuildingController {

    record Building(@NotBlank @Size(max = 100) String nom,
                    @Size(max = 50) String type,
                    @Size(max = 80) String ville,
                    Long responsableId) {
    }

    private final JdbcClient jdbc;
    private final Access access;

    BuildingController(JdbcClient jdbc, Access access) {
        this.jdbc = jdbc;
        this.access = access;
    }

    @GetMapping
    List<Map<String, Object>> list(Authentication auth) {
        return jdbc.sql("SELECT id, nom, type, ville, responsable_id AS \"responsableId\" "
                        + "FROM buildings WHERE id IN (:ids) ORDER BY nom")
                .param("ids", access.scope(auth, null))
                .query().listOfRows();
    }

    @GetMapping("/{id}")
    Map<String, Object> get(Authentication auth, @PathVariable long id) {
        access.check(auth, id);
        return find(id);
    }

    @PostMapping
    @PreAuthorize("hasRole('ADMIN')")
    @ResponseStatus(HttpStatus.CREATED)
    Map<String, Object> create(@Valid @RequestBody Building b) {
        long id = jdbc.sql("INSERT INTO buildings (nom, type, ville, responsable_id) "
                        + "VALUES (:nom, :type, :ville, :responsable) RETURNING id")
                .param("nom", b.nom().trim())
                .param("type", b.type())
                .param("ville", b.ville())
                .param("responsable", b.responsableId())
                .query(Long.class).single();
        return find(id);
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    Map<String, Object> update(@PathVariable long id, @Valid @RequestBody Building b) {
        find(id);
        jdbc.sql("UPDATE buildings SET nom = :nom, type = :type, ville = :ville, "
                        + "responsable_id = :responsable WHERE id = :id")
                .param("nom", b.nom().trim())
                .param("type", b.type())
                .param("ville", b.ville())
                .param("responsable", b.responsableId())
                .param("id", id)
                .update();
        return find(id);
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Transactional
    public void delete(@PathVariable long id) {
        find(id);
        long readings = jdbc.sql("SELECT count(*) FROM readings WHERE building_id = :id")
                .param("id", id).query(Long.class).single();
        if (readings > 0) {
            throw ApiException.conflict("Ce bâtiment possède des relevés");
        }
        jdbc.sql("DELETE FROM results WHERE building_id = :id").param("id", id).update();
        jdbc.sql("DELETE FROM buildings WHERE id = :id").param("id", id).update();
    }

    private Map<String, Object> find(long id) {
        return jdbc.sql("SELECT id, nom, type, ville, responsable_id AS \"responsableId\" FROM buildings WHERE id = :id")
                .param("id", id).query().listOfRows().stream().findFirst()
                .orElseThrow(() -> ApiException.notFound("Bâtiment introuvable"));
    }
}
