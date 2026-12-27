package ma.smartenergy;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Map;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/auth")
public class AuthController {

    record Register(@NotBlank @Size(max = 100) String nom,
                    @NotBlank @Email @Size(max = 150) String email,
                    @NotBlank @Size(min = 8, max = 72) String motDePasse) {
    }

    record Login(@NotBlank String email, @NotBlank String motDePasse) {
    }

    private final JdbcClient jdbc;
    private final PasswordEncoder passwords;
    private final JwtEncoder jwt;
    private final long expirationMinutes;

    AuthController(JdbcClient jdbc, PasswordEncoder passwords, JwtEncoder jwt,
                   @Value("${app.jwt-expiration-minutes}") long expirationMinutes) {
        this.jdbc = jdbc;
        this.passwords = passwords;
        this.jwt = jwt;
        this.expirationMinutes = expirationMinutes;
    }

    @PostMapping("/register")
    @ResponseStatus(HttpStatus.CREATED)
    Map<String, Object> register(@Valid @RequestBody Register body) {
        String email = body.email().trim().toLowerCase();
        long exists = jdbc.sql("SELECT count(*) FROM users WHERE email = :email")
                .param("email", email).query(Long.class).single();
        if (exists > 0) {
            throw ApiException.conflict("Email déjà utilisé");
        }
        long id = jdbc.sql("INSERT INTO users (nom, email, mot_de_passe_hash) VALUES (:nom, :email, :hash) RETURNING id")
                .param("nom", body.nom().trim())
                .param("email", email)
                .param("hash", passwords.encode(body.motDePasse()))
                .query(Long.class).single();
        return Map.of("id", id, "nom", body.nom().trim(), "email", email, "role", "UTILISATEUR");
    }

    @PostMapping("/login")
    Map<String, Object> login(@Valid @RequestBody Login body) {
        var user = jdbc.sql("SELECT id, mot_de_passe_hash, role FROM users WHERE email = :email")
                .param("email", body.email().trim().toLowerCase())
                .query().listOfRows().stream().findFirst()
                .filter(u -> passwords.matches(body.motDePasse(), (String) u.get("mot_de_passe_hash")))
                .orElseThrow(() -> new ApiException(HttpStatus.UNAUTHORIZED, "Email ou mot de passe incorrect"));
        Instant now = Instant.now();
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .subject(user.get("id").toString())
                .issuedAt(now)
                .expiresAt(now.plus(expirationMinutes, ChronoUnit.MINUTES))
                .build();
        String token = jwt.encode(JwtEncoderParameters.from(JwsHeader.with(MacAlgorithm.HS256).build(), claims))
                .getTokenValue();
        return Map.of("token", token, "role", user.get("role"));
    }
}
