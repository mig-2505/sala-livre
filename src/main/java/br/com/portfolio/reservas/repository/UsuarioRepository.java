package br.com.portfolio.reservas.repository;

import java.util.Optional;
import java.util.UUID;

import br.com.portfolio.reservas.model.Papel;
import br.com.portfolio.reservas.model.Usuario;
import org.springframework.data.jpa.repository.JpaRepository;

public interface UsuarioRepository extends JpaRepository<Usuario, UUID> {
    Optional<Usuario> findByEmail(String email);

    boolean existsByPapel(Papel papel);
}
