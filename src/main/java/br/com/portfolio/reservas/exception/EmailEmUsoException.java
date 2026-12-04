package br.com.portfolio.reservas.exception;

public class EmailEmUsoException extends RuntimeException {
    public EmailEmUsoException() {
        super("Já existe uma conta cadastrada com este e-mail.");
    }
}
