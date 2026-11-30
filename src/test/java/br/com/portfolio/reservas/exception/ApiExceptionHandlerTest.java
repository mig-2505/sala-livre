package br.com.portfolio.reservas.exception;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import br.com.portfolio.reservas.controller.SalaController;
import br.com.portfolio.reservas.service.SalaService;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

class ApiExceptionHandlerTest {
    private final SalaService salas = mock(SalaService.class);
    private final MockMvc mvc = MockMvcBuilders.standaloneSetup(new SalaController(salas))
            .setControllerAdvice(new ApiExceptionHandler()).build();

    @Test
    void retorna503QuandoBancoEstaIndisponivel() throws Exception {
        when(salas.listar()).thenThrow(new DataAccessResourceFailureException("Falha de conexão simulada"));

        mvc.perform(get("/api/salas")).andExpect(status().isServiceUnavailable())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.detail").value(
                        "Não foi possível acessar a agenda neste momento. Tente novamente em instantes."));
    }

    @Test
    void retorna500ComMensagemGenericaQuandoFalhaEInesperada() throws Exception {
        when(salas.listar()).thenThrow(new IllegalStateException("Detalhe técnico da falha simulada"));

        mvc.perform(get("/api/salas")).andExpect(status().isInternalServerError())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.detail").value("Ocorreu um erro interno ao processar a requisição."));
    }
}
