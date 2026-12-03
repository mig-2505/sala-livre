package br.com.portfolio.reservas.dto;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

public record SugestoesDisponibilidade(Status status, String mensagem, List<Opcao> opcoes) {
    public enum Status {
        ENCONTRADAS, SEM_DISPONIBILIDADE, PRECISA_ESCLARECIMENTO, FORA_DO_ESCOPO
    }

    public record Opcao(UUID salaId, String nome, int capacidade, OffsetDateTime inicio, OffsetDateTime fim) {}
}
