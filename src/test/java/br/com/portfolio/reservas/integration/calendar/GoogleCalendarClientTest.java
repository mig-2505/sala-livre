package br.com.portfolio.reservas.integration.calendar;

import br.com.portfolio.reservas.config.GoogleCalendarConfig.Credenciais;
import br.com.portfolio.reservas.exception.IntegracaoCalendarioException;
import br.com.portfolio.reservas.model.SincronizacaoCalendario.Envio;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.http.*;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;
import static org.assertj.core.api.Assertions.*;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.*;
import static org.springframework.test.web.client.response.MockRestResponseCreators.*;

class GoogleCalendarClientTest {
    private final RestClient.Builder builder = RestClient.builder();
    private final MockRestServiceServer servidor = MockRestServiceServer.bindTo(builder).build();
    private final GoogleOAuthClient oauth = new GoogleOAuthClient(
            new Credenciais(true, "agenda", "cliente", "segredo-ficticio", "refresh-ficticio"), builder.build());
    private final GoogleCalendarClient cliente = new GoogleCalendarClient(oauth, builder.build());
    private final UUID id = UUID.randomUUID();
    private final Instant inicio = Instant.parse("2030-12-02T17:00:00Z");
    private final String url = "https://www.googleapis.com/calendar/v3/calendars/agenda/events";

    private Envio envio(boolean remover) {
        return new Envio(id, UUID.randomUUID(), "agenda", "Laboratório", inicio, inicio.plusSeconds(3600), remover);
    }

    @Test
    void criaComIdEstavelEReutilizaTokenParaRemover() {
        servidor.expect(requestTo("https://oauth2.googleapis.com/token")).andExpect(method(HttpMethod.POST))
                .andRespond(withSuccess("{\"access_token\":\"teste\",\"expires_in\":3600}", MediaType.APPLICATION_JSON));
        servidor.expect(requestTo(url)).andExpect(method(HttpMethod.POST)).andExpect(header("Authorization", "Bearer teste"))
                .andExpect(jsonPath("$.id").value(id.toString().replace("-", "")))
                .andExpect(jsonPath("$.summary").value("Laboratório"))
                .andExpect(jsonPath("$.start.dateTime").value(inicio.toString()))
                .andExpect(jsonPath("$.end.dateTime").value(inicio.plusSeconds(3600).toString()))
                .andRespond(withStatus(HttpStatus.CONFLICT));
        servidor.expect(requestTo(url + "/" + id.toString().replace("-", ""))).andExpect(method(HttpMethod.DELETE))
                .andRespond(withStatus(HttpStatus.GONE));
        cliente.sincronizar(envio(false));
        cliente.sincronizar(envio(true));
        servidor.verify();
    }

    @Test
    void credencialRevogadaGeraErroSanitizado() {
        servidor.expect(requestTo("https://oauth2.googleapis.com/token")).andRespond(withBadRequest().body("invalid_grant"));
        assertThatThrownBy(() -> cliente.sincronizar(envio(false)))
                .isInstanceOfSatisfying(IntegracaoCalendarioException.class, e -> {
                    assertThat(e.temporaria()).isFalse();
                    assertThat(e.getMessage()).isEqualTo("HTTP_400");
                });
        servidor.verify();
    }
}
