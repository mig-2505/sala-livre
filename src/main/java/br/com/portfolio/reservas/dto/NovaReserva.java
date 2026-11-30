package br.com.portfolio.reservas.dto;

import java.time.OffsetDateTime;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record NovaReserva(@NotBlank @Size(max = 120) String responsavel,
                          @NotNull OffsetDateTime inicio, @NotNull OffsetDateTime fim) {}
