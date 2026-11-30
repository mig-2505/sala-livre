package br.com.portfolio.reservas.service;

import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.UUID;

import br.com.portfolio.reservas.model.Reserva;
import br.com.portfolio.reservas.repository.ReservaRepository;
import br.com.portfolio.reservas.repository.SalaRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class ReservaService {
    private final ReservaRepository reservas;
    private final SalaRepository salas;

    public ReservaService(ReservaRepository reservas, SalaRepository salas) {
        this.reservas = reservas;
        this.salas = salas;
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public Reserva criar(UUID salaId, String responsavel, OffsetDateTime inicio, OffsetDateTime fim) {
        inicio = inicio.truncatedTo(ChronoUnit.MICROS);
        fim = fim.truncatedTo(ChronoUnit.MICROS);
        validarPeriodo(inicio, fim);
        bloquearSala(salaId);
        if (!inicio.toInstant().isAfter(Instant.now())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "O início precisa estar no futuro.");
        }

        if (reservas.temConflito(salaId, inicio, fim)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "A sala já tem uma reserva nesse período.");
        }

        var reserva = new Reserva(UUID.randomUUID(), salaId, responsavel.strip(), inicio, fim);
        reservas.inserir(reserva);
        return reserva;
    }

    public List<Reserva> listar(UUID salaId, OffsetDateTime inicio, OffsetDateTime fim) {
        inicio = inicio.truncatedTo(ChronoUnit.MICROS);
        fim = fim.truncatedTo(ChronoUnit.MICROS);
        validarPeriodo(inicio, fim);
        if (!salas.existe(salaId)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Sala não encontrada.");
        }
        return reservas.listarAtivas(salaId, inicio, fim);
    }

    @Transactional
    public void cancelar(UUID salaId, UUID reservaId) {
        bloquearSala(salaId);
        if (!reservas.cancelar(salaId, reservaId)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Reserva não encontrada nessa sala.");
        }
    }

    private void bloquearSala(UUID salaId) {
        // Mantém a verificação de horário e a alteração da agenda na mesma ordem para cada sala.
        if (!salas.bloquearPorId(salaId)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Sala não encontrada.");
        }
    }

    private void validarPeriodo(OffsetDateTime inicio, OffsetDateTime fim) {
        if (!inicio.isBefore(fim)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "O fim deve ser posterior ao início.");
        }
    }
}
