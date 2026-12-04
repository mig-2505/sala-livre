package br.com.portfolio.reservas.dto;

import java.util.UUID;

import br.com.portfolio.reservas.model.Papel;

public record UsuarioResposta(UUID id, String nome, String email, Papel papel) {}
