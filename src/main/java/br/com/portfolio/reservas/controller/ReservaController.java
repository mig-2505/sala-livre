package br.com.portfolio.reservas.controller;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

import br.com.portfolio.reservas.dto.EncerramentoResposta;
import br.com.portfolio.reservas.dto.EncerrarReserva;
import br.com.portfolio.reservas.dto.NovaReserva;
import br.com.portfolio.reservas.dto.ReservaResposta;
import br.com.portfolio.reservas.model.ResultadoEncerramento;
import br.com.portfolio.reservas.service.ReservaService;
import jakarta.validation.Valid;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/salas/{salaId}/reservas")
public class ReservaController {
    private final ReservaService reservas;

    public ReservaController(ReservaService reservas) {
        this.reservas = reservas;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ReservaResposta criar(@PathVariable UUID salaId, @Valid @RequestBody NovaReserva dados) {
        return reservas.criar(salaId, dados.responsavel(), dados.inicio(), dados.fim());
    }

    @GetMapping
    public List<ReservaResposta> listar(@PathVariable UUID salaId,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) OffsetDateTime inicio,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) OffsetDateTime fim) {
        return reservas.listar(salaId, inicio, fim);
    }

    @DeleteMapping("/{reservaId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void cancelar(@PathVariable UUID salaId, @PathVariable UUID reservaId) {
        reservas.cancelar(salaId, reservaId);
    }

    @GetMapping("/{reservaId}/encerramento")
    public EncerramentoResposta consultarEncerramento(@PathVariable UUID salaId, @PathVariable UUID reservaId) {
        return reservas.consultarEncerramento(salaId, reservaId);
    }

    @PutMapping("/{reservaId}/encerramento")
    public EncerramentoResposta encerrar(@PathVariable UUID salaId, @PathVariable UUID reservaId,
            @Valid @RequestBody EncerrarReserva dados) {
        return reservas.encerrar(salaId, reservaId, ResultadoEncerramento.valueOf(dados.resultado()), dados.observacoes());
    }
}
