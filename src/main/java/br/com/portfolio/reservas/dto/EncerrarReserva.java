package br.com.portfolio.reservas.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record EncerrarReserva(
        @NotNull @Pattern(regexp = "OK|PROBLEMA", message = "Informe OK ou PROBLEMA.") String resultado,
        @Size(max = 1000) String observacoes) {}
