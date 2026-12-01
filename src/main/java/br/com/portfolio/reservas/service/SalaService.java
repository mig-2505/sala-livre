package br.com.portfolio.reservas.service;

import java.time.OffsetDateTime;
import java.util.List;

import br.com.portfolio.reservas.dto.SalaResposta;
import br.com.portfolio.reservas.model.Periodo;
import br.com.portfolio.reservas.model.Sala;
import br.com.portfolio.reservas.repository.SalaRepository;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;

@Service
public class SalaService {
    private final SalaRepository salas;

    public SalaService(SalaRepository salas) {
        this.salas = salas;
    }

    public SalaResposta cadastrar(String nome, int capacidade) {
        return resposta(salas.save(new Sala(nome.strip(), capacidade)));
    }

    public List<SalaResposta> listar() {
        return salas.findAll(Sort.by("nome", "id")).stream().map(SalaService::resposta).toList();
    }

    public List<SalaResposta> buscarDisponiveis(OffsetDateTime inicio, OffsetDateTime fim, int capacidadeMinima) {
        var periodo = Periodo.de(inicio, fim);
        periodo.exigirInicioFuturo();
        return salas.buscarDisponiveis(periodo.inicio(), periodo.fim(), capacidadeMinima).stream()
                .map(SalaService::resposta).toList();
    }

    private static SalaResposta resposta(Sala sala) {
        return new SalaResposta(sala.getId(), sala.getNome(), sala.getCapacidade());
    }
}
