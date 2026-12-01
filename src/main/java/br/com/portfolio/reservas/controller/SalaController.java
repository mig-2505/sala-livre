package br.com.portfolio.reservas.controller;

import java.util.List;

import br.com.portfolio.reservas.dto.FiltroDisponibilidade;
import br.com.portfolio.reservas.dto.NovaSala;
import br.com.portfolio.reservas.dto.SalaResposta;
import br.com.portfolio.reservas.service.SalaService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/salas")
public class SalaController {
    private final SalaService salas;

    public SalaController(SalaService salas) {
        this.salas = salas;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public SalaResposta cadastrar(@Valid @RequestBody NovaSala dados) {
        return salas.cadastrar(dados.nome(), dados.capacidade());
    }

    @GetMapping
    public List<SalaResposta> listar() {
        return salas.listar();
    }

    @GetMapping("/disponiveis")
    public List<SalaResposta> buscarDisponiveis(@Valid @ModelAttribute FiltroDisponibilidade filtro) {
        return salas.buscarDisponiveis(filtro.inicio(), filtro.fim(), filtro.capacidadeMinima());
    }
}
