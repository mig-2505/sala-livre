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
import br.com.portfolio.reservas.security.UsuarioAutenticado;
import org.springframework.security.access.AccessDeniedException;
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
    public ReservaResposta criar(UUID salaId, UsuarioAutenticado usuario, OffsetDateTime inicio, OffsetDateTime fim) {
        var periodo = Periodo.de(inicio, fim);
        Sala sala = bloquearSala(salaId);
        periodo.exigirInicioFuturo();

        if (reservas.existsBySalaIdAndCanceladaFalseAndInicioLessThanAndFimGreaterThan(
                salaId, periodo.fim(), periodo.inicio())) {
            throw new ConflitoReservaException("A sala já tem uma reserva nesse período.");
        }

        var reserva = reservas.save(new Reserva(sala, usuario.id(), usuario.nome(), periodo.inicio(), periodo.fim()));
        calendario.registrarCriacao(reserva, sala.getNome());
        return resposta(salaId, reserva);
    }

    @Transactional(readOnly = true)
    public List<ReservaResposta> listar(UUID salaId, OffsetDateTime inicio, OffsetDateTime fim, UsuarioAutenticado usuario) {
        var periodo = Periodo.de(inicio, fim);
        if (!salas.existsById(salaId)) {
            throw new RecursoNaoEncontradoException("Sala não encontrada.");
        }

        return reservas.listarAtivas(salaId, periodo.inicio(), periodo.fim(), usuario.id(), usuario.administrador()).stream()
                .map(reserva -> resposta(salaId, reserva)).toList();
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public void cancelar(UUID salaId, UUID reservaId, UsuarioAutenticado usuario) {
        bloquearSala(salaId);
        buscarReservaAcessivel(salaId, reservaId, usuario).cancelar(Instant.now());
        calendario.registrarCancelamento(reservaId);
    }

    @Transactional(readOnly = true)
    public EncerramentoResposta consultarEncerramento(UUID salaId, UUID reservaId, UsuarioAutenticado usuario) {
        var sala = salas.findById(salaId)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Sala não encontrada."));
        return respostaEncerramento(sala, buscarReservaAcessivel(salaId, reservaId, usuario), Instant.now());
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public EncerramentoResposta encerrar(UUID salaId, UUID reservaId, ResultadoEncerramento resultado,
            String observacoes, UsuarioAutenticado usuario) {
        var sala = bloquearSala(salaId);
        var reserva = buscarReservaAcessivel(salaId, reservaId, usuario);
        var agora = Instant.now();
        reserva.encerrar(resultado, observacoes, agora);
        return respostaEncerramento(sala, reserva, agora);
    }

    private Reserva buscarReservaAcessivel(UUID salaId, UUID reservaId, UsuarioAutenticado usuario) {
        var reserva = reservas.findByIdAndSalaId(reservaId, salaId)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Reserva não encontrada nessa sala."));
        // Reservas anteriores ao login são visíveis apenas à administração.
        if (!usuario.administrador() && !usuario.id().equals(reserva.getUsuarioId())) {
            throw new AccessDeniedException("Acesso negado.");
        }
        return reserva;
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
