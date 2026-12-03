package br.com.portfolio.reservas.integration.openai;

import java.time.ZonedDateTime;

import br.com.portfolio.reservas.config.OpenAiProperties;
import br.com.portfolio.reservas.exception.AssistenteIndisponivelException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.*;
import static org.springframework.test.web.client.response.MockRestResponseCreators.*;

class OpenAiClientTest {
    private static final String URL = "https://api.openai.com/v1/responses";
    private static final String MODELO = "gpt-5.4-mini-2026-03-17";
    private static final ZonedDateTime AGORA = ZonedDateTime.parse("2030-02-04T09:00:00-03:00[America/Sao_Paulo]");

    private final ObjectMapper json = new ObjectMapper().findAndRegisterModules();
    private MockRestServiceServer servidor;
    private OpenAiClient client;

    @BeforeEach
    void preparar() {
        var http = RestClient.builder();
        servidor = MockRestServiceServer.bindTo(http).build();
        var builder = mock(RestClient.Builder.class);
        when(builder.requestFactory(any())).thenReturn(builder);
        when(builder.build()).thenReturn(http.build());
        client = new OpenAiClient(new OpenAiProperties(true, "chave-ficticia", MODELO), json, builder);
    }

    @Test
    void enviaEsquemaELeRespostaEstruturada() throws Exception {
        var mensagem = "Qual sala está livre amanhã das 14h às 15h para oito pessoas?";
        var resposta = json.createObjectNode();
        resposta.put("status", "completed");
        var output = resposta.putArray("output");
        output.addObject().put("type", "reasoning");
        output.addObject().put("type", "message").putArray("content").addObject()
                .put("type", "output_text").put("text", """
                        {"tipo":"INTERVALO_EXATO","data":"2030-02-05","horaInicio":"14:00",
                        "horaFim":"15:00","duracaoMinutos":null,"capacidadeMinima":8}
                        """);
        servidor.expect(requestTo(URL)).andExpect(method(HttpMethod.POST))
                .andExpect(header("Authorization", "Bearer chave-ficticia"))
                .andExpect(jsonPath("$.model").value(MODELO))
                .andExpect(jsonPath("$.store").value(false))
                .andExpect(jsonPath("$.instructions").value(containsString("2030-02-04T09:00:00-03:00")))
                .andExpect(jsonPath("$.instructions").value(containsString("America/Sao_Paulo")))
                .andExpect(jsonPath("$.text.format.strict").value(true))
                .andExpect(jsonPath("$.text.format.schema.required").value(
                        containsInAnyOrder("tipo", "data", "horaInicio", "horaFim", "duracaoMinutos", "capacidadeMinima")))
                .andExpect(jsonPath("$.text.format.schema.properties.capacidadeMinima.type").value(
                        containsInAnyOrder("integer", "null")))
                .andExpect(jsonPath("$.input").value(mensagem))
                .andRespond(withSuccess(json.writeValueAsString(resposta), MediaType.APPLICATION_JSON));

        var criterios = client.interpretar(mensagem, AGORA);
        assertThat(criterios.data().toString()).isEqualTo("2030-02-05");
        assertThat(criterios.horaInicio().toString()).isEqualTo("14:00");
        assertThat(criterios.capacidadeMinima()).isEqualTo(8);
        servidor.verify();
    }

    @Test
    void trataRecusaSemEcoarTextoDoProvedor() {
        servidor.expect(requestTo(URL)).andRespond(withSuccess("""
                {"status":"completed","output":[{"type":"message","content":[{"type":"refusal","refusal":"texto remoto"}]}]}
                """, MediaType.APPLICATION_JSON));
        assertThat(client.interpretar("Remova a reserva", AGORA).tipo())
                .isEqualTo(CriteriosDisponibilidade.Tipo.FORA_DO_ESCOPO);
        servidor.verify();
    }

    @Test
    void falhaDoProvedorTemMensagemSegura() {
        servidor.expect(requestTo(URL)).andRespond(withStatus(HttpStatus.TOO_MANY_REQUESTS).body("detalhe remoto"));
        assertThatThrownBy(() -> client.interpretar("Qual sala está livre?", AGORA))
                .isInstanceOf(AssistenteIndisponivelException.class)
                .hasMessageNotContaining("detalhe remoto");
        servidor.verify();
    }

    @Test
    void trataRespostaIncompleta() {
        servidor.expect(requestTo(URL)).andRespond(withSuccess("""
                {"status":"incomplete","output":[]}
                """, MediaType.APPLICATION_JSON));
        assertThatThrownBy(() -> client.interpretar("Qual sala está livre?", AGORA))
                .isInstanceOf(AssistenteIndisponivelException.class);
        servidor.verify();
    }
}
