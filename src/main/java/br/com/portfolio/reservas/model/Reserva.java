package br.com.portfolio.reservas.model;

import java.time.OffsetDateTime;
import java.util.UUID;

public record Reserva(UUID id, UUID salaId, String responsavel, OffsetDateTime inicio, OffsetDateTime fim) {}
