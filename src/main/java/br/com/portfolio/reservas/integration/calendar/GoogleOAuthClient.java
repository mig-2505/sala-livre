package br.com.portfolio.reservas.integration.calendar;

import java.time.Instant;
import br.com.portfolio.reservas.config.GoogleCalendarConfig.Credenciais;
import br.com.portfolio.reservas.exception.IntegracaoCalendarioException;
import com.fasterxml.jackson.annotation.JsonProperty;
import org.springframework.boot.http.client.ClientHttpRequestFactoryBuilder;
import org.springframework.boot.http.client.ClientHttpRequestFactorySettings;
import java.time.Duration;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.web.client.RestClient;

@Component
public class GoogleOAuthClient {
    private final Credenciais config;
    private final RestClient http;
    private String token;
    private Instant renovarEm = Instant.MIN;

    @org.springframework.beans.factory.annotation.Autowired
    public GoogleOAuthClient(Credenciais config, RestClient.Builder builder) {
        this(config, cliente(builder));
    }

    GoogleOAuthClient(Credenciais config, RestClient http) {
        this.config = config;
        this.http = http;
    }

    static RestClient cliente(RestClient.Builder builder) {
        var ajustes = ClientHttpRequestFactorySettings.defaults()
                .withConnectTimeout(Duration.ofSeconds(5)).withReadTimeout(Duration.ofSeconds(10));
        return builder.requestFactory(ClientHttpRequestFactoryBuilder.simple().build(ajustes)).build();
    }

    private record Resposta(@JsonProperty("access_token") String token, @JsonProperty("expires_in") long segundos) {}

    synchronized String obterToken() {
        if (Instant.now().isBefore(renovarEm)) return token;
        var form = new LinkedMultiValueMap<String, String>();
        form.add("grant_type", "refresh_token");
        form.add("refresh_token", config.refreshToken());
        form.add("client_id", config.clientId());
        form.add("client_secret", config.clientSecret());
        var resposta = http.post().uri("https://oauth2.googleapis.com/token")
                .contentType(MediaType.APPLICATION_FORM_URLENCODED).body(form).retrieve().body(Resposta.class);
        if (resposta == null || resposta.token() == null || resposta.token().isBlank()) {
            throw new IntegracaoCalendarioException("RESPOSTA_OAUTH_INVALIDA", false);
        }
        token = resposta.token();
        renovarEm = Instant.now().plusSeconds(Math.max(0, resposta.segundos() - 60));
        return token;
    }

    synchronized void invalidar() {
        renovarEm = Instant.MIN;
    }
}
