package br.com.portfolio.reservas.scheduler;

import br.com.portfolio.reservas.service.SincronizacaoCalendarioService;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
@ConditionalOnProperty(name = "calendar.enabled", havingValue = "true")
public class SincronizacaoCalendarioJob {
    private final SincronizacaoCalendarioService sincronizacao;

    public SincronizacaoCalendarioJob(SincronizacaoCalendarioService sincronizacao) {
        this.sincronizacao = sincronizacao;
    }

    @Scheduled(fixedDelay = 5000, initialDelayString = "${calendar.atraso-inicial:5000}")
    public void executar() {
        sincronizacao.processarPendentes();
    }
}
