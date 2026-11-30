package br.com.portfolio.reservas.service;

import java.util.List;
import java.util.UUID;

import br.com.portfolio.reservas.model.Sala;
import br.com.portfolio.reservas.repository.SalaRepository;
import org.springframework.stereotype.Service;

@Service
public class SalaService {
    private final SalaRepository salas;

    public SalaService(SalaRepository salas) {
        this.salas = salas;
    }

    public Sala cadastrar(String nome, int capacidade) {
        var sala = new Sala(UUID.randomUUID(), nome.strip(), capacidade);
        salas.inserir(sala);
        return sala;
    }

    public List<Sala> listar() {
        return salas.listar();
    }
}
