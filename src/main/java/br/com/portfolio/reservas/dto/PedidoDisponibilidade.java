package br.com.portfolio.reservas.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record PedidoDisponibilidade(@NotBlank @Size(max = 500) String mensagem) {}
