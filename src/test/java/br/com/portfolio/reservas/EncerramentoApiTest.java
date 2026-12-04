package br.com.portfolio.reservas;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Instant;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import java.util.UUID;

import br.com.portfolio.reservas.dto.EncerrarReserva;
import br.com.portfolio.reservas.dto.NovaReserva;
import br.com.portfolio.reservas.model.Papel;
import br.com.portfolio.reservas.model.Reserva;
import br.com.portfolio.reservas.model.Sala;
import br.com.portfolio.reservas.repository.ReservaRepository;
import br.com.portfolio.reservas.repository.SalaRepository;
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
class EncerramentoApiTest {
    @Autowired
    private MockMvc mvc;

    @Autowired
    private ObjectMapper json;

    @Autowired
    private SalaRepository salas;

    @Autowired
    private ReservaRepository reservas;

    @Autowired
    private UsuarioRepository usuarios;

    private UsuarioAutenticado marina;

    @BeforeEach
    void prepararUsuario() {
        marina = UsuarioTeste.criar(usuarios, "Marina", Papel.USUARIO);
    }

    private final Instant agora = Instant.now().truncatedTo(ChronoUnit.SECONDS);

    @Test
    void encerraComOkEReenviaSemAlterarORegistro() throws Exception {
        var agendamento = criarReserva(agora.minus(1, ChronoUnit.HOURS));
        mvc.perform(get(agendamento.encerramento()).with(user(marina))).andExpect(status().isOk())
                .andExpect(jsonPath("$.situacao").value("PENDENTE"))
                .andExpect(jsonPath("$.responsavel").value("Marina"))
                .andExpect(jsonPath("$.sala").value("Laboratório"));

        var resposta = encerrar(agendamento, "OK", null).andExpect(status().isOk())
                .andExpect(jsonPath("$.situacao").value("ENCERRADA"))
                .andExpect(jsonPath("$.resultado").value("OK"))
                .andExpect(jsonPath("$.observacoes").isEmpty())
                .andReturn().getResponse();
        String horario = json.readTree(resposta.getContentAsByteArray()).get("encerradaEm").asText();
        encerrar(agendamento, "OK", null).andExpect(status().isOk())
                .andExpect(jsonPath("$.encerradaEm").value(horario));
        encerrar(agendamento, "PROBLEMA", "Bancada danificada.").andExpect(status().isConflict());
        mvc.perform(delete(agendamento.rota()).with(user(marina)).with(csrf())).andExpect(status().isConflict());
    }

    @Test
    void validaResultadoEObservacoesEConsultaOProblemaGravado() throws Exception {
        var agendamento = criarReserva(agora.minus(1, ChronoUnit.HOURS));
        encerrar(agendamento, "PROBLEMA", "  ").andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("Descreva o problema nas observações."));
        encerrar(agendamento, "OK", "Texto inesperado").andExpect(status().isBadRequest());
        encerrar(agendamento, "INVALIDO", null).andExpect(status().isBadRequest());
        encerrar(agendamento, "PROBLEMA", "a".repeat(1001)).andExpect(status().isBadRequest());

        encerrar(agendamento, "PROBLEMA", "  Faltava um multímetro na bancada 3.  ")
                .andExpect(status().isOk()).andExpect(jsonPath("$.situacao").value("ENCERRADA"));
        mvc.perform(get(agendamento.encerramento()).with(user(marina))).andExpect(status().isOk())
                .andExpect(jsonPath("$.resultado").value("PROBLEMA"))
                .andExpect(jsonPath("$.observacoes").value("Faltava um multímetro na bancada 3."));
    }

    @Test
    void encerraSemConfirmacaoAposOPrazoERejeitaRespostaAtrasada() throws Exception {
        Instant fim = agora.minus(25, ChronoUnit.HOURS);
        var agendamento = criarReserva(fim);
        mvc.perform(get(agendamento.encerramento()).with(user(marina))).andExpect(status().isOk())
                .andExpect(jsonPath("$.situacao").value("SEM_CONFIRMACAO"))
                .andExpect(jsonPath("$.prazoEncerramento").value(fim.plus(24, ChronoUnit.HOURS).toString()))
                .andExpect(jsonPath("$.resultado").isEmpty());
        encerrar(agendamento, "OK", null).andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value("O prazo de 24 horas para encerrar a reserva terminou."));
    }

    @Test
    void impedeEncerramentoAntesDoFimOuDepoisDeCancelar() throws Exception {
        var agendamento = criarReserva(agora.plus(1, ChronoUnit.HOURS));
        mvc.perform(get(agendamento.encerramento()).with(user(marina))).andExpect(status().isOk())
                .andExpect(jsonPath("$.situacao").value("AGUARDANDO_FIM"));
        encerrar(agendamento, "OK", null).andExpect(status().isConflict());
        mvc.perform(delete(agendamento.rota()).with(user(marina)).with(csrf())).andExpect(status().isNoContent());
        mvc.perform(get(agendamento.encerramento()).with(user(marina))).andExpect(status().isOk())
                .andExpect(jsonPath("$.situacao").value("CANCELADA"));
        encerrar(agendamento, "OK", null).andExpect(status().isConflict());
        mvc.perform(get("/api/salas/" + UUID.randomUUID() + "/reservas/" + UUID.randomUUID() + "/encerramento").with(user(marina)))
                .andExpect(status().isNotFound());
    }

    @Test
    void permiteNovaReservaEnquantoOEncerramentoAnteriorEstaPendente() throws Exception {
        var agendamento = criarReserva(agora.minus(1, ChronoUnit.HOURS));
        var inicioProximo = agora.plus(1, ChronoUnit.HOURS).atOffset(ZoneOffset.UTC);
        var dados = new NovaReserva(inicioProximo, inicioProximo.plusHours(1));
        mvc.perform(post(agendamento.agenda()).with(user(marina)).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsBytes(dados)))
                .andExpect(status().isCreated());
        mvc.perform(get(agendamento.encerramento()).with(user(marina))).andExpect(status().isOk())
                .andExpect(jsonPath("$.situacao").value("PENDENTE"));
    }

    private ResultActions encerrar(Agendamento agendamento, String resultado, String observacoes) throws Exception {
        return mvc.perform(put(agendamento.encerramento()).with(user(marina)).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsBytes(new EncerrarReserva(resultado, observacoes))));
    }

    private Agendamento criarReserva(Instant fim) {
        var sala = salas.save(new Sala("Laboratório", 12));
        var reserva = reservas.save(new Reserva(sala, marina.id(), marina.nome(), fim.minus(1, ChronoUnit.HOURS), fim));
        return new Agendamento("/api/salas/" + sala.getId() + "/reservas", reserva.getId());
    }

    private record Agendamento(String agenda, UUID id) {
        String rota() {
            return agenda + "/" + id;
        }

        String encerramento() {
            return rota() + "/encerramento";
        }
    }
}
