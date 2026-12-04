package br.com.portfolio.reservas;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.not;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import br.com.portfolio.reservas.dto.NovaReserva;
import br.com.portfolio.reservas.dto.NovaSala;
import br.com.portfolio.reservas.model.Papel;
import br.com.portfolio.reservas.repository.UsuarioRepository;
import br.com.portfolio.reservas.security.UsuarioAutenticado;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

@SpringBootTest(properties = {"SALA_LIVRE_CONFIG_LOCAL=classpath:/calendar-test.properties", "calendar.enabled=false",
        "spring.datasource.url=${RESERVAS_TEST_DB_URL:jdbc:h2:mem:reservas-teste;DB_CLOSE_DELAY=-1}"})
@AutoConfigureMockMvc
class ReservasApiTest {
    @Autowired
    private MockMvc mvc;

    @Autowired
    private ObjectMapper json;

    @Autowired
    private UsuarioRepository usuarios;

    private UsuarioAutenticado administrador;

    @BeforeEach
    void prepararUsuario() {
        administrador = UsuarioTeste.criar(usuarios, "Marina", Papel.ADMIN);
    }

    private final OffsetDateTime inicio = OffsetDateTime.now(ZoneOffset.UTC).plusDays(1).truncatedTo(ChronoUnit.HOURS);
    private final OffsetDateTime fim = inicio.plusHours(1);

    @Test
    void permiteHorariosConsecutivosEReutilizaHorarioCancelado() throws Exception {
        String agenda = cadastrarSala();
        String id = json.readTree(reservar(agenda, inicio, fim).andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString()).get("id").asText();

        reservar(agenda, inicio.plusMinutes(15), fim.plusMinutes(15)).andExpect(status().isConflict())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.status").value(409));
        reservar(agenda, fim, fim.plusHours(1)).andExpect(status().isCreated());

        mvc.perform(delete(agenda + "/" + id).with(user(administrador)).with(csrf())).andExpect(status().isNoContent());
        mvc.perform(delete(agenda + "/" + id).with(user(administrador)).with(csrf())).andExpect(status().isNoContent());
        mvc.perform(get(agenda).with(user(administrador)).param("inicio", inicio.toString()).param("fim", fim.toString()))
                .andExpect(status().isOk()).andExpect(jsonPath("$").isEmpty());
        reservar(agenda, inicio, fim).andExpect(status().isCreated());
    }

    @Test
    void rejeitaPeriodoInvertidoOuNoPassado() throws Exception {
        String agenda = cadastrarSala();
        reservar(agenda, fim, inicio).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("O fim deve ser posterior ao início."));
        reservar(agenda, inicio.minusDays(2), fim.minusDays(2)).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("O início precisa estar no futuro."));
    }

    @Test
    void informaCamposInvalidosERejeitaJsonMalformado() throws Exception {
        mvc.perform(post("/api/salas").with(user(administrador)).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nome\":\"\",\"capacidade\":0}"))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.erros[?(@.campo == 'nome')]").isNotEmpty())
                .andExpect(jsonPath("$.erros[?(@.campo == 'capacidade')]").isNotEmpty());

        mvc.perform(post("/api/salas").with(user(administrador)).with(csrf()).contentType(MediaType.APPLICATION_JSON).content("{"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("Envie um corpo JSON válido com os campos esperados."));
        mvc.perform(post("/api/salas").with(user(administrador)).with(csrf()).contentType(MediaType.TEXT_PLAIN).content("Sala 01"))
                .andExpect(status().isUnsupportedMediaType());
    }

    @Test
    void informaParametrosInvalidosEMetodoNaoPermitido() throws Exception {
        mvc.perform(get("/api/salas/identificador-invalido/reservas").with(user(administrador))
                        .param("inicio", inicio.toString()).param("fim", fim.toString()))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("O parâmetro 'salaId' tem formato inválido."));
        String agenda = cadastrarSala();
        mvc.perform(get(agenda).with(user(administrador)).param("inicio", "amanhã").param("fim", fim.toString()))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("O parâmetro 'inicio' tem formato inválido."));
        mvc.perform(get(agenda).with(user(administrador)).param("inicio", inicio.toString())).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("Informe o parâmetro 'fim'."));
        mvc.perform(put("/api/salas").with(user(administrador)).with(csrf())).andExpect(status().isMethodNotAllowed());
    }

    @Test
    void informaSalaInexistenteEImpedeCancelarReservaDeOutraSala() throws Exception {
        String agendaInexistente = "/api/salas/" + UUID.randomUUID() + "/reservas";
        reservar(agendaInexistente, inicio, fim).andExpect(status().isNotFound())
                .andExpect(jsonPath("$.detail").value("Sala não encontrada."));
        String agenda = cadastrarSala();
        String id = json.readTree(reservar(agenda, inicio, fim).andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString()).get("id").asText();
        String outraAgenda = cadastrarSala();
        mvc.perform(delete(outraAgenda + "/" + id).with(user(administrador)).with(csrf())).andExpect(status().isNotFound())
                .andExpect(jsonPath("$.detail").value("Reserva não encontrada nessa sala."));
        mvc.perform(get(agenda).with(user(administrador)).param("inicio", inicio.toString()).param("fim", fim.toString()))
                .andExpect(status().isOk()).andExpect(jsonPath("$[0].id").value(id));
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
        mvc.perform(get(agenda).with(user(administrador)).param("inicio", inicio.toString()).param("fim", fim.toString()))
                .andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(1));
    }

    @Test
    void buscaSalasPorCapacidadeEIntervaloELiberaSalaDepoisDoCancelamento() throws Exception {
        String pequena = cadastrarSalaId("Sala pequena", 7);
        String ocupada = cadastrarSalaId("Sala exata", 8);
        String maior = cadastrarSalaId("Sala maior", 12);
        String agendaOcupada = "/api/salas/" + ocupada + "/reservas";
        String agendaMaior = "/api/salas/" + maior + "/reservas";
        String reservaOcupada = json.readTree(reservar(agendaOcupada, inicio.minusMinutes(30), inicio.plusMinutes(15))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString()).get("id").asText();
        reservar(agendaMaior, inicio.minusHours(1), inicio).andExpect(status().isCreated());
        reservar(agendaMaior, fim, fim.plusHours(1)).andExpect(status().isCreated());

        buscarSalasDisponiveis(inicio.withOffsetSameInstant(ZoneOffset.ofHours(-3)), fim, 8)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].id", not(hasItem(pequena))))
                .andExpect(jsonPath("$[*].id", not(hasItem(ocupada))))
                .andExpect(jsonPath("$[*].id", hasItem(maior)));

        mvc.perform(delete(agendaOcupada + "/" + reservaOcupada).with(user(administrador)).with(csrf())).andExpect(status().isNoContent());
        var resposta = buscarSalasDisponiveis(inicio, fim, 8).andExpect(status().isOk()).andReturn().getResponse();
        assertThat(json.readTree(resposta.getContentAsString()).findValuesAsText("id"))
                .containsSubsequence(ocupada, maior).doesNotContain(pequena);

        buscarSalasDisponiveis(inicio, fim, Integer.MAX_VALUE)
                .andExpect(status().isOk()).andExpect(jsonPath("$").isEmpty());
    }

    @Test
    void rejeitaFiltrosInvalidosNaBuscaDeSalas() throws Exception {
        buscarSalasDisponiveis(inicio, fim, 0).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.erros[?(@.campo == 'capacidadeMinima')]").isNotEmpty());
        buscarSalasDisponiveis(fim, inicio, 8).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("O fim deve ser posterior ao início."));
        buscarSalasDisponiveis(inicio.minusDays(2), fim.minusDays(2), 8).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("O início precisa estar no futuro."));
        mvc.perform(get("/api/salas/disponiveis").param("inicio", "amanhã").param("fim", fim.toString())
                        .param("capacidadeMinima", "8"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.erros[?(@.campo == 'inicio')].mensagem", hasItem("Formato inválido.")));
        mvc.perform(get("/api/salas/disponiveis").param("inicio", inicio.toString()).param("capacidadeMinima", "8"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.erros[?(@.campo == 'fim')]").isNotEmpty());
    }

    private ResultActions buscarSalasDisponiveis(OffsetDateTime inicio, OffsetDateTime fim, int capacidadeMinima)
            throws Exception {
        return mvc.perform(get("/api/salas/disponiveis").param("inicio", inicio.toString())
                .param("fim", fim.toString()).param("capacidadeMinima", Integer.toString(capacidadeMinima)));
    }

    private int reservarSimultaneamente(String agenda, CountDownLatch prontas, CountDownLatch iniciar) throws Exception {
        prontas.countDown();
        if (!iniciar.await(5, TimeUnit.SECONDS)) {
            throw new IllegalStateException("As solicitações não foram iniciadas a tempo.");
        }
        return reservar(agenda, inicio, fim).andReturn().getResponse().getStatus();
    }

    private String cadastrarSala() throws Exception {
        return "/api/salas/" + cadastrarSalaId("Laboratório 01", 20) + "/reservas";
    }

    private String cadastrarSalaId(String nome, int capacidade) throws Exception {
        var resposta = mvc.perform(post("/api/salas").with(user(administrador)).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsBytes(new NovaSala(nome, capacidade))))
                .andExpect(status().isCreated()).andReturn().getResponse();
        return json.readTree(resposta.getContentAsString()).get("id").asText();
    }

    private ResultActions reservar(String agenda, OffsetDateTime inicio, OffsetDateTime fim) throws Exception {
        var dados = new NovaReserva(inicio, fim);
        return mvc.perform(post(agenda).with(user(administrador)).with(csrf()).contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsBytes(dados)));
    }
}
