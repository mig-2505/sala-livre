package br.com.portfolio.reservas.dto;

import java.time.OffsetDateTime;

import jakarta.validation.constraints.NotNull;

public record NovaReserva(@NotNull OffsetDateTime inicio, @NotNull OffsetDateTime fim) {}
