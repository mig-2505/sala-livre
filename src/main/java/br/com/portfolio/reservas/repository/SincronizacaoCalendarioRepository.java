package br.com.portfolio.reservas.repository;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import br.com.portfolio.reservas.model.SincronizacaoCalendario;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.*;

public interface SincronizacaoCalendarioRepository extends JpaRepository<SincronizacaoCalendario, UUID> {
    @Query("select s.reservaId from SincronizacaoCalendario s where s.proximaTentativa <= :agora order by s.proximaTentativa")
    List<UUID> pendentes(Instant agora, Pageable limite);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select s from SincronizacaoCalendario s where s.reservaId = :id")
    Optional<SincronizacaoCalendario> bloquear(UUID id);
}
