package br.com.portfolio.reservas.service;

import java.time.Instant;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

import br.com.portfolio.reservas.dto.EncerramentoResposta;
import br.com.portfolio.reservas.dto.ReservaResposta;
import br.com.portfolio.reservas.exception.ConflitoReservaException;
import br.com.portfolio.reservas.exception.RecursoNaoEncontradoException;
import br.com.portfolio.reservas.model.Periodo;
import br.com.portfolio.reservas.model.Reserva;
import br.com.portfolio.reservas.model.ResultadoEncerramento;
import br.com.portfolio.reservas.model.Sala;
import br.com.portfolio.reservas.repository.ReservaRepository;
import br.com.portfolio.reservas.repository.SalaRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ReservaService {
    private final ReservaRepository reservas;
    private final SalaRepository salas;

    private final SincronizacaoCalendarioService calendario;

    public ReservaService(ReservaRepository reservas, SalaRepository salas, SincronizacaoCalendarioService calendario) {
        this.calendario = calendario;
        this.reservas = reservas;
        this.salas = salas;
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public ReservaResposta criar(UUID salaId, String responsavel, OffsetDateTime inicio, OffsetDateTime fim) {
        var periodo = Periodo.de(inicio, fim);
        Sala sala = bloquearSala(salaId);
        periodo.exigirInicioFuturo();

        if (reservas.existsBySalaIdAndCanceladaFalseAndInicioLessThanAndFimGreaterThan(
                salaId, periodo.fim(), periodo.inicio())) {
            throw new ConflitoReservaException("A sala já tem uma reserva nesse período.");
        }

        var reserva = reservas.save(new Reserva(sala, responsavel.strip(), periodo.inicio(), periodo.fim()));
        calendario.registrarCriacao(reserva, sala.getNome());
        return resposta(salaId, reserva);
    }

    @Transactional(readOnly = true)
    public List<ReservaResposta> listar(UUID salaId, OffsetDateTime inicio, OffsetDateTime fim) {
        var periodo = Periodo.de(inicio, fim);
        if (!salas.existsById(salaId)) {
            throw new RecursoNaoEncontradoException("Sala não encontrada.");
        }

        return reservas.listarAtivas(salaId, periodo.inicio(), periodo.fim()).stream()
                .map(reserva -> resposta(salaId, reserva)).toList();
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public void cancelar(UUID salaId, UUID reservaId) {
        bloquearSala(salaId);
        buscarReserva(salaId, reservaId).cancelar(Instant.now());
        calendario.registrarCancelamento(reservaId);
    }

    @Transactional(readOnly = true)
    public EncerramentoResposta consultarEncerramento(UUID salaId, UUID reservaId) {
        var sala = salas.findById(salaId)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Sala não encontrada."));
        return respostaEncerramento(sala, buscarReserva(salaId, reservaId), Instant.now());
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public EncerramentoResposta encerrar(UUID salaId, UUID reservaId, ResultadoEncerramento resultado, String observacoes) {
        var sala = bloquearSala(salaId);
        var reserva = buscarReserva(salaId, reservaId);
        var agora = Instant.now();
        reserva.encerrar(resultado, observacoes, agora);
        return respostaEncerramento(sala, reserva, agora);
    }

    private Reserva buscarReserva(UUID salaId, UUID reservaId) {
        return reservas.findByIdAndSalaId(reservaId, salaId)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Reserva não encontrada nessa sala."));
    }

    private Sala bloquearSala(UUID salaId) {
        // Mantém a verificação de horário e a alteração da agenda na mesma ordem para cada sala.
        return salas.buscarParaAlterarAgenda(salaId)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Sala não encontrada."));
    }

    private static ReservaResposta resposta(UUID salaId, Reserva reserva) {
        return new ReservaResposta(reserva.getId(), salaId, reserva.getResponsavel(), reserva.getInicio(), reserva.getFim());
    }

    private static EncerramentoResposta respostaEncerramento(Sala sala, Reserva reserva, Instant agora) {
        return new EncerramentoResposta(reserva.getId(), sala.getId(), sala.getNome(), reserva.getResponsavel(),
                reserva.situacaoEncerramento(agora), reserva.getResultadoEncerramento(), reserva.getObservacoesEncerramento(),
                reserva.prazoEncerramento(), reserva.getEncerradaEm());
    }
}
