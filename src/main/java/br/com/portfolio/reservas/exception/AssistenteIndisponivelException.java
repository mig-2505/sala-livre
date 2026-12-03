package br.com.portfolio.reservas.exception;

public class AssistenteIndisponivelException extends RuntimeException {
    public AssistenteIndisponivelException() {
        super("O assistente está indisponível. Use GET /api/salas/disponiveis para buscar por data e horário.");
    }
}
