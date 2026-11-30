package br.com.portfolio.reservas.service;

import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.UUID;

import br.com.portfolio.reservas.dto.ReservaResposta;
import br.com.portfolio.reservas.exception.ConflitoReservaException;
import br.com.portfolio.reservas.exception.PeriodoInvalidoException;
import br.com.portfolio.reservas.exception.RecursoNaoEncontradoException;
import br.com.portfolio.reservas.model.Reserva;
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

    public ReservaService(ReservaRepository reservas, SalaRepository salas) {
        this.reservas = reservas;
        this.salas = salas;
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public ReservaResposta criar(UUID salaId, String responsavel, OffsetDateTime inicio, OffsetDateTime fim) {
        Instant inicioReserva = inicio.toInstant().truncatedTo(ChronoUnit.MICROS);
        Instant fimReserva = fim.toInstant().truncatedTo(ChronoUnit.MICROS);
        validarPeriodo(inicioReserva, fimReserva);
        Sala sala = bloquearSala(salaId);
        if (!inicioReserva.isAfter(Instant.now())) {
            throw new PeriodoInvalidoException("O início precisa estar no futuro.");
        }

        if (reservas.existsBySalaIdAndCanceladaFalseAndInicioLessThanAndFimGreaterThan(salaId, fimReserva, inicioReserva)) {
            throw new ConflitoReservaException("A sala já tem uma reserva nesse período.");
        }

        var reserva = reservas.save(new Reserva(sala, responsavel.strip(), inicioReserva, fimReserva));
        return resposta(salaId, reserva);
    }

    @Transactional(readOnly = true)
    public List<ReservaResposta> listar(UUID salaId, OffsetDateTime inicio, OffsetDateTime fim) {
        Instant inicioConsulta = inicio.toInstant().truncatedTo(ChronoUnit.MICROS);
        Instant fimConsulta = fim.toInstant().truncatedTo(ChronoUnit.MICROS);
        validarPeriodo(inicioConsulta, fimConsulta);
        if (!salas.existsById(salaId)) {
            throw new RecursoNaoEncontradoException("Sala não encontrada.");
        }

        return reservas.listarAtivas(salaId, inicioConsulta, fimConsulta).stream()
                .map(reserva -> resposta(salaId, reserva)).toList();
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public void cancelar(UUID salaId, UUID reservaId) {
        bloquearSala(salaId);
        var reserva = reservas.findByIdAndSalaId(reservaId, salaId)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Reserva não encontrada nessa sala."));
        reserva.cancelar();
    }

    private Sala bloquearSala(UUID salaId) {
        // Mantém a verificação de horário e a alteração da agenda na mesma ordem para cada sala.
        return salas.buscarParaAlterarAgenda(salaId)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Sala não encontrada."));
    }

    private void validarPeriodo(Instant inicio, Instant fim) {
        if (!inicio.isBefore(fim)) {
            throw new PeriodoInvalidoException("O fim deve ser posterior ao início.");
        }
    }

    private static ReservaResposta resposta(UUID salaId, Reserva reserva) {
        return new ReservaResposta(reserva.getId(), salaId, reserva.getResponsavel(), reserva.getInicio(), reserva.getFim());
    }
}
