package br.com.portfolio.reservas.controller;

import br.com.portfolio.reservas.dto.PedidoDisponibilidade;
import br.com.portfolio.reservas.dto.SugestoesDisponibilidade;
import br.com.portfolio.reservas.service.AssistenteDisponibilidadeService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/assistente")
public class AssistenteDisponibilidadeController {
    private final AssistenteDisponibilidadeService assistente;

    public AssistenteDisponibilidadeController(AssistenteDisponibilidadeService assistente) {
        this.assistente = assistente;
    }

    @PostMapping("/disponibilidade")
    public SugestoesDisponibilidade buscar(@Valid @RequestBody PedidoDisponibilidade pedido) {
        return assistente.buscar(pedido.mensagem().strip());
    }
}
