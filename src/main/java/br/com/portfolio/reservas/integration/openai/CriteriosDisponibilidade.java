package br.com.portfolio.reservas.integration.openai;

import java.time.LocalDate;
import java.time.LocalTime;

public record CriteriosDisponibilidade(Tipo tipo, LocalDate data, LocalTime horaInicio, LocalTime horaFim,
                                       Integer duracaoMinutos, Integer capacidadeMinima) {
    public enum Tipo {
        INTERVALO_EXATO, JANELA, INCOMPLETO, FORA_DO_ESCOPO
    }
}
