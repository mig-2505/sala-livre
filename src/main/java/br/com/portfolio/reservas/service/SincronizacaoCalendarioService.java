package br.com.portfolio.reservas.service;

import br.com.portfolio.reservas.config.GoogleCalendarConfig.Credenciais;
import br.com.portfolio.reservas.exception.IntegracaoCalendarioException;
import br.com.portfolio.reservas.integration.calendar.GoogleCalendarClient;
import br.com.portfolio.reservas.model.Reserva;
import br.com.portfolio.reservas.model.SincronizacaoCalendario;
import br.com.portfolio.reservas.repository.SincronizacaoCalendarioRepository;
import java.time.Instant;
import java.util.UUID;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

@Service
public class SincronizacaoCalendarioService {
    private final SincronizacaoCalendarioRepository fila;
    private final TransactionTemplate transacao;
    private final GoogleCalendarClient google;
    private final Credenciais config;

    public SincronizacaoCalendarioService(SincronizacaoCalendarioRepository fila, TransactionTemplate transacao,
                                          GoogleCalendarClient google, Credenciais config) {
        this.fila = fila;
        this.transacao = transacao;
        this.google = google;
        this.config = config;
    }

    public void registrarCriacao(Reserva reserva, String sala) {
        if (config.enabled()) fila.save(new SincronizacaoCalendario(reserva, sala, config.id()));
    }

    public void registrarCancelamento(UUID id) {
        fila.bloquear(id).ifPresent(SincronizacaoCalendario::solicitarRemocao);
    }

    public void processarPendentes() {
        for (UUID id : fila.pendentes(Instant.now(), PageRequest.of(0, 25))) {
            var envio = transacao.execute(tx -> fila.bloquear(id).orElseThrow().iniciar(Instant.now()));
            if (envio == null) continue;
            try {
                google.sincronizar(envio);
                transacao.executeWithoutResult(tx -> fila.bloquear(id).orElseThrow().concluir(envio, null, false));
            } catch (IntegracaoCalendarioException e) {
                transacao.executeWithoutResult(tx -> fila.bloquear(id).orElseThrow().concluir(envio, e.getMessage(), e.temporaria()));
            }
        }
    }
}
