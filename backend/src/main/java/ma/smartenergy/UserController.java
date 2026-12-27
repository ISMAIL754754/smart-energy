package ma.smartenergy;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.util.List;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.security.crypto.password.PasswordEncoder;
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
@RequestMapping("/users")
public class UserController {

    record Profile(@NotBlank @Size(max = 100) String nom,
                   @NotBlank @Email @Size(max = 150) String email) {
    }

    record NewUser(@NotBlank @Size(max = 100) String nom,
                   @NotBlank @Email @Size(max = 150) String email,
                   @NotBlank @Size(min = 8, max = 72) String motDePasse,
                   @NotBlank @Pattern(regexp = "UTILISATEUR|ANALYSTE|ADMIN") String role) {
    }

    record UpdateUser(@NotBlank @Size(max = 100) String nom,
                      @NotBlank @Email @Size(max = 150) String email,
                      @NotBlank @Pattern(regexp = "UTILISATEUR|ANALYSTE|ADMIN") String role) {
    }

    private final JdbcClient jdbc;
    private final PasswordEncoder passwords;

    UserController(JdbcClient jdbc, PasswordEncoder passwords) {
        this.jdbc = jdbc;
        this.passwords = passwords;
    }

    @GetMapping("/me")
    Map<String, Object> me(Authentication auth) {
        return find(Long.parseLong(auth.getName()));
    }

    @PutMapping("/me")
    Map<String, Object> updateMe(Authentication auth, @Valid @RequestBody Profile body) {
        long id = Long.parseLong(auth.getName());
        jdbc.sql("UPDATE users SET nom = :nom, email = :email WHERE id = :id")
                .param("nom", body.nom().trim())
                .param("email", body.email().trim().toLowerCase())
                .param("id", id)
                .update();
        return find(id);
    }

    @GetMapping
    @PreAuthorize("hasRole('ADMIN')")
    List<Map<String, Object>> list() {
        return jdbc.sql("SELECT id, nom, email, role FROM users ORDER BY nom").query().listOfRows();
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    Map<String, Object> get(@PathVariable long id) {
        return find(id);
    }

    @PostMapping
    @PreAuthorize("hasRole('ADMIN')")
    @ResponseStatus(HttpStatus.CREATED)
    Map<String, Object> create(@Valid @RequestBody NewUser body) {
        long id = jdbc.sql("INSERT INTO users (nom, email, mot_de_passe_hash, role) "
                        + "VALUES (:nom, :email, :hash, :role) RETURNING id")
                .param("nom", body.nom().trim())
                .param("email", body.email().trim().toLowerCase())
                .param("hash", passwords.encode(body.motDePasse()))
                .param("role", body.role())
                .query(Long.class).single();
        return find(id);
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    Map<String, Object> update(Authentication auth, @PathVariable long id, @Valid @RequestBody UpdateUser body) {
        if (Long.parseLong(auth.getName()) == id && !body.role().equals("ADMIN")) {
            throw ApiException.conflict("Vous ne pouvez pas retirer votre propre rôle administrateur");
        }
        find(id);
        jdbc.sql("UPDATE users SET nom = :nom, email = :email, role = :role WHERE id = :id")
                .param("nom", body.nom().trim())
                .param("email", body.email().trim().toLowerCase())
                .param("role", body.role())
                .param("id", id)
                .update();
        return find(id);
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Transactional
    public void delete(Authentication auth, @PathVariable long id) {
        if (Long.parseLong(auth.getName()) == id) {
            throw ApiException.conflict("Vous ne pouvez pas supprimer votre propre compte");
        }
        find(id);
        long datasets = jdbc.sql("SELECT count(*) FROM datasets WHERE proprietaire_id = :id")
                .param("id", id).query(Long.class).single();
        if (datasets > 0) {
            throw ApiException.conflict("Supprimez d'abord les datasets de cet utilisateur");
        }
        jdbc.sql("UPDATE buildings SET responsable_id = NULL WHERE responsable_id = :id").param("id", id).update();
        jdbc.sql("UPDATE readings SET saisi_par = NULL WHERE saisi_par = :id").param("id", id).update();
        jdbc.sql("DELETE FROM users WHERE id = :id").param("id", id).update();
    }

    private Map<String, Object> find(long id) {
        return jdbc.sql("SELECT id, nom, email, role FROM users WHERE id = :id")
                .param("id", id).query().listOfRows().stream().findFirst()
                .orElseThrow(() -> ApiException.notFound("Utilisateur introuvable"));
    }
}
