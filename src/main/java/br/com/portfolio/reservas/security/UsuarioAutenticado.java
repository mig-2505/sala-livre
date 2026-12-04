package br.com.portfolio.reservas.security;

import java.util.UUID;

import br.com.portfolio.reservas.model.Papel;
import br.com.portfolio.reservas.model.Usuario;
import org.springframework.security.core.authority.AuthorityUtils;
import org.springframework.security.core.userdetails.User;

public class UsuarioAutenticado extends User {
    private final UUID id;
    private final String nome;
    private final Papel papel;

    public UsuarioAutenticado(Usuario usuario) {
        super(usuario.getEmail(), usuario.getSenhaHash(),
                AuthorityUtils.createAuthorityList("ROLE_" + usuario.getPapel().name()));
        id = usuario.getId();
        nome = usuario.getNome();
        papel = usuario.getPapel();
    }

    public UUID id() {
        return id;
    }

    public String nome() {
        return nome;
    }

    public boolean administrador() {
        return papel == Papel.ADMIN;
    }
}
