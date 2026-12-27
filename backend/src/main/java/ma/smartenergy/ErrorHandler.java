package ma.smartenergy;

import java.util.Map;
import java.util.stream.Collectors;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

@RestControllerAdvice
public class ErrorHandler extends ResponseEntityExceptionHandler {

    private static ResponseEntity<Object> error(HttpStatusCode status, String message) {
        return ResponseEntity.status(status).body(Map.of("status", status.value(), "message", message));
    }

    @ExceptionHandler(ApiException.class)
    ResponseEntity<Object> business(ApiException e) {
        return error(e.status, e.getMessage());
    }

    @ExceptionHandler(AccessDeniedException.class)
    ResponseEntity<Object> denied(AccessDeniedException e) {
        return error(HttpStatus.FORBIDDEN, "Accès refusé");
    }

    @ExceptionHandler(DataIntegrityViolationException.class)
    ResponseEntity<Object> integrity(DataIntegrityViolationException e) {
        return error(HttpStatus.CONFLICT, "Opération impossible : doublon ou données liées");
    }

    @ExceptionHandler(Exception.class)
    ResponseEntity<Object> unexpected(Exception e) {
        LoggerFactory.getLogger(ErrorHandler.class).error("Erreur inattendue", e);
        return error(HttpStatus.INTERNAL_SERVER_ERROR, "Erreur interne");
    }

    /** Erreurs levées par Spring MVC (paramètre manquant, JSON illisible, validation...). */
    @Override
    protected ResponseEntity<Object> handleExceptionInternal(Exception ex, Object body, HttpHeaders headers,
                                                             HttpStatusCode status, WebRequest request) {
        if (ex instanceof MethodArgumentNotValidException invalid) {
            String message = invalid.getBindingResult().getFieldErrors().stream()
                    .map(f -> f.getField() + " : " + f.getDefaultMessage())
                    .collect(Collectors.joining(", "));
            return error(HttpStatus.UNPROCESSABLE_CONTENT, message);
        }
        return error(status, "Requête invalide");
    }
}
