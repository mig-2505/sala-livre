CREATE TABLE IF NOT EXISTS salas (
    id UUID PRIMARY KEY,
    nome VARCHAR(120) NOT NULL,
    capacidade INTEGER NOT NULL CHECK (capacidade > 0)
);

CREATE TABLE IF NOT EXISTS reservas (
    id UUID PRIMARY KEY,
    sala_id UUID NOT NULL REFERENCES salas(id),
    responsavel VARCHAR(120) NOT NULL,
    inicio TIMESTAMP(6) WITH TIME ZONE NOT NULL,
    fim TIMESTAMP(6) WITH TIME ZONE NOT NULL,
    cancelada BOOLEAN NOT NULL DEFAULT FALSE,
    CHECK (inicio < fim)
);

CREATE INDEX IF NOT EXISTS idx_reservas_sala_periodo
    ON reservas (sala_id, cancelada, inicio, fim);

ALTER TABLE reservas ADD COLUMN IF NOT EXISTS resultado_encerramento VARCHAR(12);
ALTER TABLE reservas ADD COLUMN IF NOT EXISTS observacoes_encerramento VARCHAR(1000);
ALTER TABLE reservas ADD COLUMN IF NOT EXISTS encerrada_em TIMESTAMP(6) WITH TIME ZONE;
