package br.com.portfolio.reservas.model;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Instant;
import java.time.temporal.ChronoUnit;

import br.com.portfolio.reservas.exception.ConflitoReservaException;
import org.junit.jupiter.api.Test;

class ReservaTest {
    private final Instant fim = Instant.parse("2026-12-02T18:00:00Z");
    private final Reserva reserva = new Reserva(new Sala("Laboratório", 12), java.util.UUID.randomUUID(), "Marina", fim.minus(1, ChronoUnit.HOURS), fim);

    @Test
    void permiteEncerrarExatamenteNoFimDaReserva() {
        assertThat(reserva.situacaoEncerramento(fim.minusNanos(1))).isEqualTo(SituacaoEncerramento.AGUARDANDO_FIM);
        assertThat(reserva.situacaoEncerramento(fim)).isEqualTo(SituacaoEncerramento.PENDENTE);
        reserva.encerrar(ResultadoEncerramento.OK, null, fim);
        assertThat(reserva.situacaoEncerramento(fim.plus(25, ChronoUnit.HOURS))).isEqualTo(SituacaoEncerramento.ENCERRADA);
    }

    @Test
    void encerraSemConfirmacaoExatamenteVinteEQuatroHorasDepois() {
        Instant prazo = fim.plus(24, ChronoUnit.HOURS);
        assertThat(reserva.situacaoEncerramento(prazo.minusNanos(1))).isEqualTo(SituacaoEncerramento.PENDENTE);
        assertThat(reserva.situacaoEncerramento(prazo)).isEqualTo(SituacaoEncerramento.SEM_CONFIRMACAO);
        assertThatThrownBy(() -> reserva.encerrar(ResultadoEncerramento.OK, null, prazo))
                .isInstanceOf(ConflitoReservaException.class);
    }
}
