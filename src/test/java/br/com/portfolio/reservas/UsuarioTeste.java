package br.com.portfolio.reservas;

import java.util.UUID;

import br.com.portfolio.reservas.model.Papel;
import br.com.portfolio.reservas.model.Usuario;
import br.com.portfolio.reservas.repository.UsuarioRepository;
import br.com.portfolio.reservas.security.UsuarioAutenticado;
import org.springframework.security.crypto.factory.PasswordEncoderFactories;

final class UsuarioTeste {
    static final String SENHA = "senha-teste-123!";
    private static final String HASH = PasswordEncoderFactories.createDelegatingPasswordEncoder().encode(SENHA);

    private UsuarioTeste() {}

    static UsuarioAutenticado criar(UsuarioRepository usuarios, String nome, Papel papel) {
        return new UsuarioAutenticado(usuarios.save(new Usuario(nome, UUID.randomUUID() + "@example.test", HASH, papel)));
    }
}
