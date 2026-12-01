package br.com.portfolio.reservas.dto;

import java.time.Instant;
import java.util.UUID;

import br.com.portfolio.reservas.model.ResultadoEncerramento;
import br.com.portfolio.reservas.model.SituacaoEncerramento;

public record EncerramentoResposta(UUID reservaId, UUID salaId, String sala, String responsavel,
                                   SituacaoEncerramento situacao, ResultadoEncerramento resultado,
                                   String observacoes, Instant prazoEncerramento, Instant encerradaEm) {}
