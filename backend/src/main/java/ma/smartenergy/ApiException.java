package ma.smartenergy;

import org.springframework.http.HttpStatus;

/** Erreur métier transformée en {"status":..,"message":..}. */
public class ApiException extends RuntimeException {
    final HttpStatus status;

    ApiException(HttpStatus status, String message) {
        super(message);
        this.status = status;
    }

    static ApiException notFound(String message) {
        return new ApiException(HttpStatus.NOT_FOUND, message);
    }

    static ApiException invalid(String message) {
        return new ApiException(HttpStatus.UNPROCESSABLE_CONTENT, message);
    }

    static ApiException conflict(String message) {
        return new ApiException(HttpStatus.CONFLICT, message);
    }

    static ApiException forbidden() {
        return new ApiException(HttpStatus.FORBIDDEN, "Accès refusé");
    }
}
