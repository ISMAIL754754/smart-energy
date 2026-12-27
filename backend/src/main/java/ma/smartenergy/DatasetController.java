package ma.smartenergy;

import java.io.IOException;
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
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/datasets")
@PreAuthorize("hasAnyRole('ANALYSTE','ADMIN')")
public class DatasetController {

    private static final String SELECT = "SELECT d.id, d.titre, d.description, d.categorie, d.source, "
            + "to_char(d.date_import, 'YYYY-MM-DD HH24:MI') AS \"dateImport\", "
            + "d.proprietaire_id AS \"proprietaireId\", u.nom AS proprietaire, "
            + "d.nb_lignes AS \"nbLignes\", d.nb_manquantes AS \"nbManquantes\", "
            + "d.nb_doublons AS \"nbDoublons\", d.nb_negatives AS \"nbNegatives\" "
            + "FROM datasets d JOIN users u ON u.id = d.proprietaire_id ";

    private final JdbcClient jdbc;
    private final ImportService imports;

    DatasetController(JdbcClient jdbc, ImportService imports) {
        this.jdbc = jdbc;
        this.imports = imports;
    }

    @PostMapping("/import")
    @ResponseStatus(HttpStatus.CREATED)
    ImportService.Report importCsv(Authentication auth,
                                   @RequestParam("file") MultipartFile file,
                                   @RequestParam String titre,
                                   @RequestParam(required = false) String description,
                                   @RequestParam(required = false) String categorie,
                                   @RequestParam(required = false) String source) throws IOException {
        if (titre.isBlank() || titre.length() > 150) {
            throw ApiException.invalid("Titre obligatoire (150 caractères maximum)");
        }
        if ((categorie != null && categorie.length() > 80) || (source != null && source.length() > 200)) {
            throw ApiException.invalid("Catégorie (80) ou source (200) trop longue");
        }
        return imports.run(file.getBytes(), titre.trim(), description, categorie, source, Access.userId(auth));
    }

    @GetMapping
    List<Map<String, Object>> list() {
        return jdbc.sql(SELECT + "ORDER BY d.id DESC").query().listOfRows();
    }

    /** Exploration : métadonnées, colonnes, types, valeurs manquantes, statistiques et lignes. */
    @GetMapping("/{id}")
    Map<String, Object> explore(@PathVariable long id) {
        var dataset = find(id);
        var stats = jdbc.sql("SELECT count(*) AS lignes, coalesce(sum(kwh), 0) AS total, "
                        + "round(avg(kwh), 2) AS moyenne, min(kwh) AS minimum, max(kwh) AS maximum, "
                        + "round((percentile_cont(0.5) WITHIN GROUP (ORDER BY kwh))::numeric, 2) AS mediane, "
                        + "round(stddev_samp(kwh), 2) AS \"ecartType\" FROM readings WHERE dataset_id = :id")
                .param("id", id).query().singleRow();
        var rows = jdbc.sql("SELECT b.nom AS building, to_char(r.date, 'YYYY-MM-DD') AS date, r.kwh "
                        + "FROM readings r JOIN buildings b ON b.id = r.building_id "
                        + "WHERE r.dataset_id = :id ORDER BY r.date, b.nom")
                .param("id", id).query().listOfRows();
        var columns = List.of(
                Map.of("nom", "building", "type", "texte"),
                Map.of("nom", "date", "type", "date"),
                Map.of("nom", "kwh", "type", "nombre décimal"));
        return Map.of("dataset", dataset, "colonnes", columns, "statistiques", stats, "lignes", rows);
    }

    /** Un analyste supprime ses propres datasets ; un administrateur, tous. */
    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Transactional
    public void delete(Authentication auth, @PathVariable long id) {
        var dataset = find(id);
        if (!Access.has(auth, "ADMIN")
                && ((Number) dataset.get("proprietaireId")).longValue() != Access.userId(auth)) {
            throw ApiException.forbidden();
        }
        jdbc.sql("DELETE FROM results WHERE building_id IN "
                        + "(SELECT DISTINCT building_id FROM readings WHERE dataset_id = :id)")
                .param("id", id).update();
        jdbc.sql("DELETE FROM datasets WHERE id = :id").param("id", id).update();
    }

    private Map<String, Object> find(long id) {
        return jdbc.sql(SELECT + "WHERE d.id = :id").param("id", id)
                .query().listOfRows().stream().findFirst()
                .orElseThrow(() -> ApiException.notFound("Dataset introuvable"));
    }
}
