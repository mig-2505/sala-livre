package br.com.portfolio.reservas;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import br.com.portfolio.reservas.dto.NovaReserva;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

@SpringBootTest(properties = "spring.datasource.url=jdbc:h2:mem:reservas-teste;DB_CLOSE_DELAY=-1")
@AutoConfigureMockMvc
class ReservasApiTest {
    @Autowired
    private MockMvc mvc;

    @Autowired
    private ObjectMapper json;

    private final OffsetDateTime inicio = OffsetDateTime.now(ZoneOffset.UTC).plusDays(1).truncatedTo(ChronoUnit.HOURS);
    private final OffsetDateTime fim = inicio.plusHours(1);

    @Test
    void permiteHorariosConsecutivosEReutilizaHorarioCancelado() throws Exception {
        String agenda = cadastrarSala();
        String id = json.readTree(reservar(agenda, inicio, fim).andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString()).get("id").asText();

        reservar(agenda, inicio.plusMinutes(15), fim.plusMinutes(15)).andExpect(status().isConflict());
        reservar(agenda, fim, fim.plusHours(1)).andExpect(status().isCreated());

        mvc.perform(delete(agenda + "/" + id)).andExpect(status().isNoContent());
        mvc.perform(delete(agenda + "/" + id)).andExpect(status().isNoContent());
        mvc.perform(get(agenda).param("inicio", inicio.toString()).param("fim", fim.toString()))
                .andExpect(status().isOk()).andExpect(jsonPath("$").isEmpty());
        reservar(agenda, inicio, fim).andExpect(status().isCreated());
    }

    @Test
    void rejeitaPeriodoInvertidoOuNoPassado() throws Exception {
        String agenda = cadastrarSala();
        reservar(agenda, fim, inicio).andExpect(status().isBadRequest());
        reservar(agenda, inicio.minusDays(2), fim.minusDays(2)).andExpect(status().isBadRequest());
    }

    @Test
    void confirmaSoUmaDasSolicitacoesSimultaneas() throws Exception {
        String agenda = cadastrarSala();
        var prontas = new CountDownLatch(2);
        var iniciar = new CountDownLatch(1);
        try (var executor = Executors.newFixedThreadPool(2)) {
            var primeira = executor.submit(() -> reservarSimultaneamente(agenda, prontas, iniciar));
            var segunda = executor.submit(() -> reservarSimultaneamente(agenda, prontas, iniciar));
            assertThat(prontas.await(5, TimeUnit.SECONDS)).isTrue();
            iniciar.countDown();
            assertThat(new int[]{primeira.get(10, TimeUnit.SECONDS), segunda.get(10, TimeUnit.SECONDS)})
                    .containsExactlyInAnyOrder(201, 409);
        }
        mvc.perform(get(agenda).param("inicio", inicio.toString()).param("fim", fim.toString()))
                .andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(1));
    }

    private int reservarSimultaneamente(String agenda, CountDownLatch prontas, CountDownLatch iniciar) throws Exception {
        prontas.countDown();
        if (!iniciar.await(5, TimeUnit.SECONDS)) {
            throw new IllegalStateException("As solicitações não foram iniciadas a tempo.");
        }
        return reservar(agenda, inicio, fim).andReturn().getResponse().getStatus();
    }

    private String cadastrarSala() throws Exception {
        var resposta = mvc.perform(post("/api/salas").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nome\":\"Laboratório 01\",\"capacidade\":20}"))
                .andExpect(status().isCreated()).andReturn().getResponse();
        return "/api/salas/" + json.readTree(resposta.getContentAsString()).get("id").asText() + "/reservas";
    }

    private ResultActions reservar(String agenda, OffsetDateTime inicio, OffsetDateTime fim) throws Exception {
        var dados = new NovaReserva("Marina", inicio, fim);
        return mvc.perform(post(agenda).contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsBytes(dados)));
    }
}
