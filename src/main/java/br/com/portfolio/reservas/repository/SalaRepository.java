package br.com.portfolio.reservas.repository;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import br.com.portfolio.reservas.model.Sala;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

public interface SalaRepository extends JpaRepository<Sala, UUID> {
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select sala from Sala sala where sala.id = :id")
    Optional<Sala> buscarParaAlterarAgenda(UUID id);

    @Query("""
            select sala from Sala sala
            where sala.capacidade >= :capacidadeMinima
                and not exists (
                    select 1 from Reserva reserva
                    where reserva.sala = sala and reserva.cancelada = false
                        and reserva.inicio < :fim and reserva.fim > :inicio
                )
            order by sala.capacidade, sala.nome, sala.id
            """)
    List<Sala> buscarDisponiveis(Instant inicio, Instant fim, int capacidadeMinima);
}
