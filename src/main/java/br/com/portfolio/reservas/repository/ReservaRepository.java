package br.com.portfolio.reservas.repository;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

import br.com.portfolio.reservas.model.Reserva;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
public class ReservaRepository {
    private final JdbcTemplate jdbc;

    public ReservaRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public boolean temConflito(UUID salaId, OffsetDateTime inicio, OffsetDateTime fim) {
        Boolean ocupada = jdbc.queryForObject("""
                SELECT EXISTS (SELECT 1 FROM reservas
                    WHERE sala_id = ? AND cancelada = FALSE AND inicio < ? AND fim > ?)
                """, Boolean.class, salaId, fim, inicio);
        return Boolean.TRUE.equals(ocupada);
    }

    public void inserir(Reserva reserva) {
        jdbc.update("INSERT INTO reservas (id, sala_id, responsavel, inicio, fim) VALUES (?, ?, ?, ?, ?)",
                reserva.id(), reserva.salaId(), reserva.responsavel(), reserva.inicio(), reserva.fim());
    }

    public List<Reserva> listarAtivas(UUID salaId, OffsetDateTime inicio, OffsetDateTime fim) {
        return jdbc.query("""
                SELECT id, responsavel, inicio, fim FROM reservas
                WHERE sala_id = ? AND cancelada = FALSE AND inicio < ? AND fim > ?
                ORDER BY inicio, id
                """, (linha, numero) -> new Reserva(linha.getObject("id", UUID.class), salaId,
                linha.getString("responsavel"), linha.getObject("inicio", OffsetDateTime.class),
                linha.getObject("fim", OffsetDateTime.class)), salaId, fim, inicio);
    }

    public boolean cancelar(UUID salaId, UUID reservaId) {
        return jdbc.update("UPDATE reservas SET cancelada = TRUE WHERE sala_id = ? AND id = ?", salaId, reservaId) > 0;
    }
}
