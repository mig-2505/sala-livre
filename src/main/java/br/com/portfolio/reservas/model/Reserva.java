package br.com.portfolio.reservas.model;

import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Objects;
import java.util.UUID;

import br.com.portfolio.reservas.exception.ConflitoReservaException;
import br.com.portfolio.reservas.exception.ObservacaoInvalidaException;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Entity
@Table(name = "reservas")
public class Reserva {
    private static final Duration PRAZO_ENCERRAMENTO = Duration.ofHours(24);

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "sala_id", nullable = false)
    private Sala sala;

    @Column(nullable = false, length = 120)
    private String responsavel;

    @Column(name = "usuario_id")
    private UUID usuarioId;

    @Column(nullable = false)
    private Instant inicio;

    @Column(nullable = false)
    private Instant fim;

    @Column(nullable = false)
    private boolean cancelada;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(name = "resultado_encerramento", length = 12)
    private ResultadoEncerramento resultadoEncerramento;

    @Column(name = "observacoes_encerramento", length = 1000)
    private String observacoesEncerramento;

    @Column(name = "encerrada_em")
    private Instant encerradaEm;

    protected Reserva() {}

    public Reserva(Sala sala, UUID usuarioId, String responsavel, Instant inicio, Instant fim) {
        this.sala = sala;
        this.usuarioId = Objects.requireNonNull(usuarioId);
        this.responsavel = responsavel;
        this.inicio = inicio;
        this.fim = fim;
    }

    public UUID getId() {
        return id;
    }

    public String getResponsavel() {
        return responsavel;
    }

    public UUID getUsuarioId() {
        return usuarioId;
    }

    public Instant getInicio() {
        return inicio;
    }

    public Instant getFim() {
        return fim;
    }

    public ResultadoEncerramento getResultadoEncerramento() {
        return resultadoEncerramento;
    }

    public String getObservacoesEncerramento() {
        return observacoesEncerramento;
    }

    public Instant getEncerradaEm() {
        return encerradaEm;
    }

    public Instant prazoEncerramento() {
        return fim.plus(PRAZO_ENCERRAMENTO);
    }

    public SituacaoEncerramento situacaoEncerramento(Instant agora) {
        if (cancelada) {
            return SituacaoEncerramento.CANCELADA;
        }
        if (encerradaEm != null) {
            return SituacaoEncerramento.ENCERRADA;
        }
        if (agora.isBefore(fim)) {
            return SituacaoEncerramento.AGUARDANDO_FIM;
        }
        if (agora.isBefore(prazoEncerramento())) {
            return SituacaoEncerramento.PENDENTE;
        }
        return SituacaoEncerramento.SEM_CONFIRMACAO;
    }

    public void encerrar(ResultadoEncerramento resultado, String observacoes, Instant agora) {
        String texto = observacoes == null ? "" : observacoes.strip();
        if (resultado == ResultadoEncerramento.PROBLEMA && texto.isBlank()) {
            throw new ObservacaoInvalidaException("Descreva o problema nas observações.");
        }
        if (resultado == ResultadoEncerramento.OK && !texto.isBlank()) {
            throw new ObservacaoInvalidaException("Envie apenas o resultado OK para encerrar sem ocorrência.");
        }
        String observacao = texto.isBlank() ? null : texto;

        switch (situacaoEncerramento(agora)) {
            case AGUARDANDO_FIM -> throw new ConflitoReservaException("A reserva ainda não terminou.");
            case SEM_CONFIRMACAO -> throw new ConflitoReservaException("O prazo de 24 horas para encerrar a reserva terminou.");
            case CANCELADA -> throw new ConflitoReservaException("Uma reserva cancelada não pode ser encerrada.");
            case ENCERRADA -> {
                if (resultadoEncerramento != resultado || !Objects.equals(observacoesEncerramento, observacao)) {
                    throw new ConflitoReservaException("Esta reserva já tem um encerramento registrado.");
                }
            }
            case PENDENTE -> {
                resultadoEncerramento = resultado;
                observacoesEncerramento = observacao;
                encerradaEm = agora.truncatedTo(ChronoUnit.MICROS);
            }
        }
    }

    public void cancelar(Instant agora) {
        var situacao = situacaoEncerramento(agora);
        if (situacao == SituacaoEncerramento.ENCERRADA || situacao == SituacaoEncerramento.SEM_CONFIRMACAO) {
            throw new ConflitoReservaException("Uma reserva encerrada não pode ser cancelada.");
        }
        cancelada = true;
    }
}
