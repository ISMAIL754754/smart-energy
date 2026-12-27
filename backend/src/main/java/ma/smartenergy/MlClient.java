package ma.smartenergy;

import java.time.Duration;
import java.util.List;
import java.util.Map;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

@Component
public class MlClient {

    private final RestClient client;

    MlClient(@Value("${ml.url}") String url) {
        // HTTP/1.1 simple : uvicorn ne gère pas la mise à niveau HTTP/2 du client Java par défaut.
        var factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(Duration.ofSeconds(3));
        factory.setReadTimeout(Duration.ofSeconds(30));
        this.client = RestClient.builder().baseUrl(url).requestFactory(factory).build();
    }

    Map<String, Object> post(String path, List<Map<String, Object>> readings) {
        try {
            return client.post().uri(path)
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(Map.of("readings", readings))
                    .retrieve()
                    .body(new ParameterizedTypeReference<Map<String, Object>>() {
                    });
        } catch (HttpClientErrorException e) {
            throw ApiException.invalid(path.endsWith("predict")
                    ? "Prévision impossible : 35 jours d'historique minimum"
                    : path.endsWith("anomalies")
                    ? "Détection impossible : 30 relevés minimum"
                    : "Données refusées par le service ML");
        } catch (RestClientException e) {
            throw new ApiException(HttpStatus.SERVICE_UNAVAILABLE, "Service ML indisponible");
        }
    }
}
