package br.com.portfolio.reservas.repository;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import br.com.portfolio.reservas.model.Reserva;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface ReservaRepository extends JpaRepository<Reserva, UUID> {
    boolean existsBySalaIdAndCanceladaFalseAndInicioLessThanAndFimGreaterThan(UUID salaId, Instant fim, Instant inicio);

    @Query("""
            select reserva from Reserva reserva
            where reserva.sala.id = :salaId and reserva.cancelada = false
                and reserva.inicio < :fim and reserva.fim > :inicio
                and (:administrador = true or reserva.usuarioId = :usuarioId)
            order by reserva.inicio, reserva.id
            """)
    List<Reserva> listarAtivas(UUID salaId, Instant inicio, Instant fim, UUID usuarioId, boolean administrador);

    Optional<Reserva> findByIdAndSalaId(UUID id, UUID salaId);
}
