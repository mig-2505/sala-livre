package br.com.portfolio.reservas;

import br.com.portfolio.reservas.exception.*;
import br.com.portfolio.reservas.integration.calendar.GoogleCalendarClient;
import br.com.portfolio.reservas.model.Papel;
import br.com.portfolio.reservas.model.SincronizacaoCalendario.Envio;
import br.com.portfolio.reservas.repository.UsuarioRepository;
import br.com.portfolio.reservas.security.UsuarioAutenticado;
import br.com.portfolio.reservas.service.*;
import java.time.OffsetDateTime;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

@SpringBootTest(properties = {"calendar.enabled=true", "calendar.id=agenda", "calendar.client-id=teste",
        "SALA_LIVRE_CONFIG_LOCAL=classpath:/calendar-test.properties",
        "calendar.client-secret=ficticio", "calendar.refresh-token=ficticio", "calendar.atraso-inicial=3600000",
        "spring.datasource.url=${RESERVAS_TEST_DB_URL:jdbc:h2:mem:calendario}"})
class SincronizacaoCalendarioTest {
    @Autowired SalaService salas;
    @Autowired ReservaService reservas;
    @Autowired SincronizacaoCalendarioService fila;
    @Autowired JdbcTemplate banco;
    @Autowired UsuarioRepository usuarios;
    @MockitoBean GoogleCalendarClient google;

    private UsuarioAutenticado ana;

    @BeforeEach
    void prepararUsuario() {
        ana = UsuarioTeste.criar(usuarios, "Ana", Papel.USUARIO);
    }

    private String situacao(UUID id) {
        return banco.queryForObject("select resultado from sincronizacoes_calendario where reserva_id=?", String.class, id);
    }

    @Test
    void cancelamentoDuranteEnvioEhProcessadoNaSequencia() {
        var sala = salas.cadastrar("Laboratório", 8).id();
        var inicio = OffsetDateTime.now().plusDays(1);
        var id = reservas.criar(sala, ana, inicio, inicio.plusHours(1)).id();
        assertThatThrownBy(() -> reservas.criar(sala, UsuarioTeste.criar(usuarios, "Maria", Papel.USUARIO), inicio, inicio.plusHours(1)))
                .isInstanceOf(ConflitoReservaException.class);
        doAnswer(chamada -> {
            Envio envio = chamada.getArgument(0);
            if (!envio.remover()) reservas.cancelar(sala, id, ana);
            return null;
        }).when(google).sincronizar(argThat(e -> e.reservaId().equals(id)));
        fila.processarPendentes();
        assertThat(situacao(id)).isEqualTo("PENDENTE");
        fila.processarPendentes();
        assertThat(situacao(id)).isEqualTo("CONCLUIDA");
        verify(google).sincronizar(argThat(e -> e.reservaId().equals(id) && e.remover()));
    }

    @Test
    void cancelarAntesDoEnvioProcessaSomenteRemocao() {
        var sala = salas.cadastrar("Auditório", 32).id();
        var inicio = OffsetDateTime.now().plusDays(3);
        var id = reservas.criar(sala, ana, inicio, inicio.plusHours(1)).id();
        reservas.cancelar(sala, id, ana);
        fila.processarPendentes();
        verify(google, never()).sincronizar(argThat(e -> e.reservaId().equals(id) && !e.remover()));
        verify(google).sincronizar(argThat(e -> e.reservaId().equals(id) && e.remover()));
        assertThat(situacao(id)).isEqualTo("CONCLUIDA");
    }

    @Test
    void falhaTemporariaPreservaReservaEPermiteRepetir() {
        var sala = salas.cadastrar("Sala", 4).id();
        var inicio = OffsetDateTime.now().plusDays(2);
        var id = reservas.criar(sala, ana, inicio, inicio.plusHours(1)).id();
        doThrow(new IntegracaoCalendarioException("HTTP_503", true)).doNothing()
                .when(google).sincronizar(argThat(e -> e.reservaId().equals(id)));
        fila.processarPendentes();
        assertThat(situacao(id)).isEqualTo("HTTP_503");
        assertThat(reservas.listar(sala, inicio, inicio.plusHours(1), ana)).hasSize(1);
        banco.update("update sincronizacoes_calendario set proxima_tentativa=current_timestamp where reserva_id=?", id);
        fila.processarPendentes();
        assertThat(situacao(id)).isEqualTo("CONCLUIDA");
    }
}
