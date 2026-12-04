package br.com.portfolio.reservas;

import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;

import br.com.portfolio.reservas.exception.AssistenteIndisponivelException;
import br.com.portfolio.reservas.integration.openai.CriteriosDisponibilidade;
import br.com.portfolio.reservas.integration.openai.CriteriosDisponibilidade.Tipo;
import br.com.portfolio.reservas.integration.openai.OpenAiClient;
import br.com.portfolio.reservas.model.Papel;
import br.com.portfolio.reservas.repository.UsuarioRepository;
import br.com.portfolio.reservas.service.ReservaService;
import br.com.portfolio.reservas.service.SalaService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import org.springframework.security.test.context.support.WithMockUser;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(properties = {"SALA_LIVRE_CONFIG_LOCAL=classpath:/calendar-test.properties", "calendar.enabled=false",
        "spring.datasource.url=${RESERVAS_TEST_DB_URL:jdbc:h2:mem:assistente}"})
@AutoConfigureMockMvc
@WithMockUser(roles = "USUARIO")
class AssistenteDisponibilidadeApiTest {
    private static final String CAMINHO = "/api/assistente/disponibilidade";
    private static final ZoneId FUSO = ZoneId.of("America/Sao_Paulo");
    private static final LocalTime INICIO = LocalTime.of(14, 0);
    private static final LocalTime FIM = LocalTime.of(15, 0);
    private final LocalDate dia = LocalDate.now(FUSO).plusDays(1);

    @Autowired MockMvc mvc;
    @Autowired SalaService salas;
    @Autowired ReservaService reservas;
    @Autowired UsuarioRepository usuarios;
    @MockitoBean OpenAiClient openAi;

    @Test
    void consultaHorariosExatosNoBanco() throws Exception {
        var ocupada = salas.cadastrar("Laboratório ocupado", 12);
        var livre = salas.cadastrar("Laboratório livre", 20);
        salas.cadastrar("Sala pequena", 6);
        var horario = dia.atTime(INICIO).atZone(FUSO).toOffsetDateTime();
        reservas.criar(ocupada.id(), UsuarioTeste.criar(usuarios, "Pessoa de teste", Papel.USUARIO), horario, horario.plusHours(1));
        var mensagem = "Qual laboratório está livre amanhã das 14h às 15h para oito pessoas?";
        when(openAi.interpretar(eq(mensagem), any()))
                .thenReturn(new CriteriosDisponibilidade(Tipo.INTERVALO_EXATO, dia, INICIO, FIM, null, 8));

        mvc.perform(post(CAMINHO).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"mensagem\":\"" + mensagem + "\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ENCONTRADAS"))
                .andExpect(jsonPath("$.opcoes[0].salaId").value(livre.id().toString()))
                .andExpect(jsonPath("$.opcoes[0].capacidade").value(20))
                .andExpect(jsonPath("$.mensagem").isNotEmpty());
    }

    @Test
    void buscaEmJanelaComDuracaoERespeitaReservaExistente() throws Exception {
        var sala = salas.cadastrar("Auditório", 100);
        var horario = dia.atTime(INICIO).atZone(FUSO).toOffsetDateTime();
        reservas.criar(sala.id(), UsuarioTeste.criar(usuarios, "Pessoa de teste", Papel.USUARIO), horario, horario.plusHours(1));
        when(openAi.interpretar(any(), any())).thenReturn(
                new CriteriosDisponibilidade(Tipo.JANELA, dia, INICIO, LocalTime.of(16, 0), 60, 100));

        mvc.perform(post(CAMINHO).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"mensagem\":\"Preciso de uma hora entre 14h e 16h para cem pessoas amanhã\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.opcoes.length()").value(1))
                .andExpect(jsonPath("$.opcoes[0].salaId").value(sala.id().toString()))
                .andExpect(jsonPath("$.opcoes[0].inicio").value(dia + "T15:00:00-03:00"))
                .andExpect(jsonPath("$.opcoes[0].fim").value(dia + "T16:00:00-03:00"));
    }

    @Test
    void pedeCapacidadeQuandoFaltaInformacao() throws Exception {
        when(openAi.interpretar(any(), any())).thenReturn(
                new CriteriosDisponibilidade(Tipo.INCOMPLETO, dia, INICIO, FIM, null, null));
        mvc.perform(post(CAMINHO).with(csrf()).contentType(MediaType.APPLICATION_JSON).content("{\"mensagem\":\"Quero uma sala\"}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.status").value("PRECISA_ESCLARECIMENTO"))
                .andExpect(jsonPath("$.mensagem").value("Para quantas pessoas você precisa da sala?"))
                .andExpect(jsonPath("$.opcoes").isEmpty());
    }

    @Test
    void informaQuandoNenhumaSalaAtende() throws Exception {
        when(openAi.interpretar(any(), any())).thenReturn(
                new CriteriosDisponibilidade(Tipo.INTERVALO_EXATO, dia, INICIO, FIM, null, 1_000_000));
        mvc.perform(post(CAMINHO).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"mensagem\":\"Quero uma sala para um milhão de pessoas\"}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.status").value("SEM_DISPONIBILIDADE"))
                .andExpect(jsonPath("$.opcoes").isEmpty());
    }

    @Test
    void rejeitaMensagemVaziaSemChamarOpenAi() throws Exception {
        mvc.perform(post(CAMINHO).with(csrf()).contentType(MediaType.APPLICATION_JSON).content("{\"mensagem\":\" \"}"))
                .andExpect(status().isBadRequest());
        verifyNoInteractions(openAi);
    }

    @Test
    void rotaNormalContinuaAtivaComAssistenteIndisponivel() throws Exception {
        when(openAi.interpretar(any(), any())).thenThrow(new AssistenteIndisponivelException());
        mvc.perform(post(CAMINHO).with(csrf()).contentType(MediaType.APPLICATION_JSON).content("{\"mensagem\":\"Quero uma sala\"}"))
                .andExpect(status().isServiceUnavailable());
        mvc.perform(get("/api/salas/disponiveis")
                        .param("inicio", dia + "T14:00:00-03:00")
                        .param("fim", dia + "T15:00:00-03:00")
                        .param("capacidadeMinima", "8"))
                .andExpect(status().isOk());
    }
}
