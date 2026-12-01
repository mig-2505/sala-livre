package br.com.portfolio.reservas.model;

import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.temporal.ChronoUnit;

import br.com.portfolio.reservas.exception.PeriodoInvalidoException;

public record Periodo(Instant inicio, Instant fim) {
    public Periodo {
        inicio = inicio.truncatedTo(ChronoUnit.MICROS);
        fim = fim.truncatedTo(ChronoUnit.MICROS);
        if (!inicio.isBefore(fim)) {
            throw new PeriodoInvalidoException("O fim deve ser posterior ao início.");
        }
    }

    public static Periodo de(OffsetDateTime inicio, OffsetDateTime fim) {
        return new Periodo(inicio.toInstant(), fim.toInstant());
    }

    public void exigirInicioFuturo() {
        if (!inicio.isAfter(Instant.now())) {
            throw new PeriodoInvalidoException("O início precisa estar no futuro.");
        }
    }
}
