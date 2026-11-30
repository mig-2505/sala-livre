package br.com.portfolio.reservas.repository;

import java.util.List;
import java.util.UUID;

import br.com.portfolio.reservas.model.Sala;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
public class SalaRepository {
    private final JdbcTemplate jdbc;

    public SalaRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public void inserir(Sala sala) {
        jdbc.update("INSERT INTO salas (id, nome, capacidade) VALUES (?, ?, ?)",
                sala.id(), sala.nome(), sala.capacidade());
    }

    public List<Sala> listar() {
        return jdbc.query("SELECT id, nome, capacidade FROM salas ORDER BY nome, id", (linha, numero) ->
                new Sala(linha.getObject("id", UUID.class), linha.getString("nome"), linha.getInt("capacidade")));
    }

    public boolean existe(UUID id) {
        return !jdbc.queryForList("SELECT id FROM salas WHERE id = ?", UUID.class, id).isEmpty();
    }

    public boolean bloquearPorId(UUID id) {
        return !jdbc.queryForList("SELECT id FROM salas WHERE id = ? FOR UPDATE", UUID.class, id).isEmpty();
    }
}
