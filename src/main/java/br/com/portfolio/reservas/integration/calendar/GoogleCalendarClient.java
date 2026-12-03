package br.com.portfolio.reservas.integration.calendar;

import java.util.Map;
import br.com.portfolio.reservas.model.SincronizacaoCalendario.Envio;
import br.com.portfolio.reservas.exception.IntegracaoCalendarioException;
import org.springframework.stereotype.Component;
import org.springframework.web.client.*;

@Component
public class GoogleCalendarClient {
    private static final String EVENTOS = "https://www.googleapis.com/calendar/v3/calendars/{agenda}/events";
    private final GoogleOAuthClient oauth;
    private final RestClient http;

    @org.springframework.beans.factory.annotation.Autowired
    public GoogleCalendarClient(GoogleOAuthClient oauth, RestClient.Builder builder) {
        this(oauth, GoogleOAuthClient.cliente(builder));
    }

    GoogleCalendarClient(GoogleOAuthClient oauth, RestClient http) {
        this.oauth = oauth;
        this.http = http;
    }

    public void sincronizar(Envio envio) {
        String evento = envio.reservaId().toString().replace("-", "");
        try {
            String token = oauth.obterToken();
            try {
                if (envio.remover()) {
                    http.delete().uri(EVENTOS + "/{evento}", envio.calendario(), evento)
                            .headers(h -> h.setBearerAuth(token)).retrieve().toBodilessEntity();
                } else {
                    var corpo = Map.of("id", evento, "summary", envio.sala(),
                            "start", Map.of("dateTime", envio.inicio().toString()),
                            "end", Map.of("dateTime", envio.fim().toString()));
                    http.post().uri(EVENTOS, envio.calendario()).headers(h -> h.setBearerAuth(token))
                            .body(corpo).retrieve().toBodilessEntity();
                }
            } catch (RestClientResponseException e) {
                int status = e.getStatusCode().value();
                if ((!envio.remover() && status == 409) || (envio.remover() && (status == 404 || status == 410))) return;
                if (status == 401) {
                    oauth.invalidar();
                    throw new IntegracaoCalendarioException("TOKEN_RECUSADO", true);
                }
                throw e;
            }
        } catch (RestClientResponseException e) {
            int status = e.getStatusCode().value();
            boolean limite = status == 403 && e.getResponseBodyAsString().contains("RateLimitExceeded");
            limite |= status == 403 && e.getResponseBodyAsString().contains("rateLimitExceeded");
            throw new IntegracaoCalendarioException("HTTP_" + status, limite || status == 429 || status == 408 || status >= 500);
        } catch (RestClientException e) {
            throw new IntegracaoCalendarioException("FALHA_COMUNICACAO", true);
        }
    }
}
