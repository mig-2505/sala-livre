package br.com.portfolio.reservas.exception;

public class ConflitoReservaException extends RuntimeException {
    public ConflitoReservaException(String mensagem) {
        super(mensagem);
    }
}
