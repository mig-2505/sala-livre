package br.com.portfolio.reservas.exception;

public class SenhaInvalidaException extends RuntimeException {
    public SenhaInvalidaException() {
        super("A senha deve ter pelo menos 12 caracteres e ocupar no máximo 72 bytes em UTF-8.");
    }
}
