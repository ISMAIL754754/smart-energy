package ma.smartenergy;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

/** Crée le premier administrateur à partir de ADMIN_EMAIL et ADMIN_PASSWORD. */
@Component
public class AdminBootstrap implements ApplicationRunner {

    private final JdbcClient jdbc;
    private final PasswordEncoder passwords;
    private final String email;
    private final String password;

    AdminBootstrap(JdbcClient jdbc, PasswordEncoder passwords,
                   @Value("${app.admin-email}") String email,
                   @Value("${app.admin-password}") String password) {
        this.jdbc = jdbc;
        this.passwords = passwords;
        this.email = email.trim().toLowerCase();
        this.password = password;
    }

    @Override
    public void run(ApplicationArguments args) {
        if (email.isBlank() || password.isBlank()) {
            return;
        }
        jdbc.sql("INSERT INTO users (nom, email, mot_de_passe_hash, role) "
                        + "VALUES ('Administrateur', :email, :hash, 'ADMIN') ON CONFLICT (email) DO NOTHING")
                .param("email", email)
                .param("hash", passwords.encode(password))
                .update();
    }
}
