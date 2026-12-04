package br.com.portfolio.reservas.service;

import java.nio.charset.StandardCharsets;

import br.com.portfolio.reservas.dto.NovoUsuario;
import br.com.portfolio.reservas.dto.UsuarioResposta;
import br.com.portfolio.reservas.exception.EmailEmUsoException;
import br.com.portfolio.reservas.exception.SenhaInvalidaException;
import br.com.portfolio.reservas.model.Papel;
import br.com.portfolio.reservas.model.Usuario;
import br.com.portfolio.reservas.repository.UsuarioRepository;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class UsuarioService {
    private final UsuarioRepository usuarios;
    private final PasswordEncoder encoder;

    public UsuarioService(UsuarioRepository usuarios, PasswordEncoder encoder) {
        this.usuarios = usuarios;
        this.encoder = encoder;
    }

    @Transactional
    public UsuarioResposta cadastrar(NovoUsuario dados, Papel papel) {
        // O BCrypt aceita até 72 bytes, o que pode ser menos de 72 caracteres.
        if (dados.senha().getBytes(StandardCharsets.UTF_8).length > 72) {
            throw new SenhaInvalidaException();
        }

        var usuario = new Usuario(dados.nome(), dados.email(), encoder.encode(dados.senha()), papel);
        try {
            usuarios.saveAndFlush(usuario);
        } catch (DataIntegrityViolationException erro) {
            throw new EmailEmUsoException();
        }

        return new UsuarioResposta(usuario.getId(), usuario.getNome(), usuario.getEmail(), usuario.getPapel());
    }
}
