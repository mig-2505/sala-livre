package br.com.portfolio.reservas.dto;

import java.time.Instant;
import java.util.UUID;

public record ReservaResposta(UUID id, UUID salaId, String responsavel, Instant inicio, Instant fim) {}
