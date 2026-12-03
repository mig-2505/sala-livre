package br.com.portfolio.reservas.model;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "sincronizacoes_calendario")
public class SincronizacaoCalendario {
    @Id
    private UUID reservaId;
    private String calendario;
    private String sala;
    private Instant inicio;
    private Instant fim;
    private boolean remover;
    private int tentativas;
    private Instant proximaTentativa;
    private UUID execucao;
    private String resultado;

    protected SincronizacaoCalendario() {}

    public SincronizacaoCalendario(Reserva reserva, String sala, String calendario) {
        this.reservaId = reserva.getId();
        this.sala = sala;
        this.calendario = calendario;
        inicio = reserva.getInicio();
        fim = reserva.getFim();
        agendar();
    }

    private void agendar() {
        resultado = "PENDENTE";
        proximaTentativa = Instant.now();
    }

    public void solicitarRemocao() {
        if (!remover) {
            remover = true;
            tentativas = 0;
            if (execucao == null) agendar();
        }
    }

    public record Envio(UUID reservaId, UUID execucao, String calendario, String sala,
                        Instant inicio, Instant fim, boolean remover) {}

    public Envio iniciar(Instant agora) {
        if (proximaTentativa == null || proximaTentativa.isAfter(agora)) return null;
        execucao = UUID.randomUUID();
        resultado = "EM_PROCESSAMENTO";
        proximaTentativa = agora.plusSeconds(120);
        tentativas++;
        return new Envio(reservaId, execucao, calendario, sala, inicio, fim, remover);
    }

    public void concluir(Envio envio, String falha, boolean repetir) {
        if (!envio.execucao().equals(execucao)) return;
        execucao = null;
        if (remover != envio.remover()) {
            agendar();
            return;
        }
        resultado = falha == null ? "CONCLUIDA" : falha;
        proximaTentativa = repetir ? Instant.now().plusSeconds(5L << Math.min(tentativas, 9)) : null;
    }
}
