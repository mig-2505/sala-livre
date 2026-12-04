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

CREATE TABLE IF NOT EXISTS sincronizacoes_calendario (
    reserva_id UUID PRIMARY KEY REFERENCES reservas(id),
    calendario VARCHAR(1024) NOT NULL,
    sala VARCHAR(120) NOT NULL,
    inicio TIMESTAMP(6) WITH TIME ZONE NOT NULL,
    fim TIMESTAMP(6) WITH TIME ZONE NOT NULL,
    remover BOOLEAN NOT NULL,
    tentativas INTEGER NOT NULL,
    proxima_tentativa TIMESTAMP(6) WITH TIME ZONE,
    execucao UUID,
    resultado VARCHAR(64) NOT NULL
);
CREATE INDEX IF NOT EXISTS idx_calendario_pendentes ON sincronizacoes_calendario(proxima_tentativa);

CREATE TABLE IF NOT EXISTS usuarios (
    id UUID PRIMARY KEY,
    nome VARCHAR(120) NOT NULL,
    email VARCHAR(254) NOT NULL UNIQUE,
    senha_hash VARCHAR(255) NOT NULL,
    papel VARCHAR(12) NOT NULL CHECK (papel IN ('USUARIO', 'ADMIN'))
);

-- Reservas anteriores continuam válidas e têm acesso administrativo.
ALTER TABLE reservas ADD COLUMN IF NOT EXISTS usuario_id UUID REFERENCES usuarios(id);
CREATE INDEX IF NOT EXISTS idx_reservas_usuario ON reservas (usuario_id);
