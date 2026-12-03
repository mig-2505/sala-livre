package br.com.portfolio.reservas.service;

import java.time.Duration;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

import br.com.portfolio.reservas.dto.SugestoesDisponibilidade;
import br.com.portfolio.reservas.dto.SugestoesDisponibilidade.Opcao;
import br.com.portfolio.reservas.dto.SugestoesDisponibilidade.Status;
import br.com.portfolio.reservas.integration.openai.CriteriosDisponibilidade.Tipo;
import br.com.portfolio.reservas.integration.openai.OpenAiClient;
import org.springframework.stereotype.Service;

@Service
public class AssistenteDisponibilidadeService {
    private static final ZoneId FUSO = ZoneId.of("America/Sao_Paulo");
    private static final DateTimeFormatter DATA = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final DateTimeFormatter HORA = DateTimeFormatter.ofPattern("HH:mm");
    private static final int LIMITE_OPCOES = 3;

    private final OpenAiClient openAi;
    private final SalaService salas;

    public AssistenteDisponibilidadeService(OpenAiClient openAi, SalaService salas) {
        this.openAi = openAi;
        this.salas = salas;
    }

    public SugestoesDisponibilidade buscar(String mensagem) {
        var agora = ZonedDateTime.now(FUSO);
        var criterios = openAi.interpretar(mensagem, agora);

        if (criterios.tipo() == Tipo.FORA_DO_ESCOPO) {
            return new SugestoesDisponibilidade(Status.FORA_DO_ESCOPO,
                    "Posso consultar horários livres. Informe a data, o horário e quantas pessoas precisam de lugar.",
                    List.of());
        }
        if (criterios.capacidadeMinima() == null || criterios.capacidadeMinima() <= 0) {
            return pedir("Para quantas pessoas você precisa da sala?");
        }
        if (criterios.data() == null) {
            return pedir("Para qual dia você precisa da sala?");
        }
        if (criterios.horaInicio() == null || criterios.horaFim() == null) {
            return pedir("Qual é o horário de início e fim ou qual é o período desejado?");
        }
        if (criterios.tipo() == Tipo.INCOMPLETO) {
            return pedir("Qual duração ou intervalo exato você deseja para a reserva?");
        }

        var inicio = criterios.data().atTime(criterios.horaInicio()).atZone(FUSO).toOffsetDateTime();
        var fim = criterios.data().atTime(criterios.horaFim()).atZone(FUSO).toOffsetDateTime();
        if (!inicio.isBefore(fim)) {
            return pedir("Informe um intervalo no mesmo dia com início anterior ao fim.");
        }

        List<Opcao> opcoes;
        if (criterios.tipo() == Tipo.JANELA) {
            var minutos = criterios.duracaoMinutos();
            if (minutos == null || minutos <= 0 || minutos > Duration.between(inicio, fim).toMinutes()) {
                return pedir("Informe uma duração que caiba no período solicitado.");
            }
            if (!fim.isAfter(agora.toOffsetDateTime())) {
                return pedir("Informe um período que ainda esteja no futuro.");
            }
            opcoes = buscarNaJanela(inicio, fim, minutos, criterios.capacidadeMinima());
        } else {
            if (!inicio.isAfter(ZonedDateTime.now(FUSO).toOffsetDateTime())) {
                return pedir("Informe um horário de início que ainda esteja no futuro.");
            }
            opcoes = buscarNoHorario(inicio, fim, criterios.capacidadeMinima(), LIMITE_OPCOES);
        }

        if (opcoes.isEmpty()) {
            return new SugestoesDisponibilidade(Status.SEM_DISPONIBILIDADE,
                    "Nenhuma sala livre com a capacidade pedida no período informado.", opcoes);
        }
        var primeira = opcoes.getFirst();
        var frase = "%s tem %d lugares e está livre em %s, das %s às %s.".formatted(
                primeira.nome(), primeira.capacidade(), DATA.format(primeira.inicio()),
                HORA.format(primeira.inicio()), HORA.format(primeira.fim()));
        if (opcoes.size() > 1) {
            frase = "Encontrei %d opções. Uma delas: %s".formatted(opcoes.size(), frase);
        }
        return new SugestoesDisponibilidade(Status.ENCONTRADAS, frase, opcoes);
    }

    private List<Opcao> buscarNaJanela(OffsetDateTime inicio, OffsetDateTime fim, int minutos, int capacidade) {
        var opcoes = new ArrayList<Opcao>();
        // Testa horários a cada 15 minutos a partir do início da janela.
        for (var horario = inicio; !horario.plusMinutes(minutos).isAfter(fim) && opcoes.size() < LIMITE_OPCOES;
                horario = horario.plusMinutes(15)) {
            if (horario.isAfter(ZonedDateTime.now(FUSO).toOffsetDateTime())) {
                opcoes.addAll(buscarNoHorario(horario, horario.plusMinutes(minutos), capacidade,
                        LIMITE_OPCOES - opcoes.size()));
            }
        }
        return List.copyOf(opcoes);
    }

    private List<Opcao> buscarNoHorario(OffsetDateTime inicio, OffsetDateTime fim, int capacidade, int limite) {
        return salas.buscarDisponiveis(inicio, fim, capacidade).stream().limit(limite)
                .map(sala -> new Opcao(sala.id(), sala.nome(), sala.capacidade(), inicio, fim))
                .toList();
    }

    private static SugestoesDisponibilidade pedir(String mensagem) {
        return new SugestoesDisponibilidade(Status.PRECISA_ESCLARECIMENTO, mensagem, List.of());
    }
}
