package br.com.portfolio.reservas.controller;

import br.com.portfolio.reservas.dto.NovoUsuario;
import br.com.portfolio.reservas.dto.UsuarioResposta;
import br.com.portfolio.reservas.model.Papel;
import br.com.portfolio.reservas.service.UsuarioService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/usuarios")
public class UsuarioController {
    private final UsuarioService usuarios;

    public UsuarioController(UsuarioService usuarios) {
        this.usuarios = usuarios;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public UsuarioResposta cadastrar(@Valid @RequestBody NovoUsuario dados) {
        return usuarios.cadastrar(dados, Papel.USUARIO);
    }
}
