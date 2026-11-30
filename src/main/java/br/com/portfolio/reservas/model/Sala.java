package br.com.portfolio.reservas.model;

import java.util.UUID;

public record Sala(UUID id, String nome, int capacidade) {}
