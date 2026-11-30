package br.com.portfolio.reservas.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

public record NovaSala(@NotBlank @Size(max = 120) String nome, @NotNull @Positive Integer capacidade) {}
