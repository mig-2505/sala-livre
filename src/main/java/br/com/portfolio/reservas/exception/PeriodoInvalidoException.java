package br.com.portfolio.reservas.exception;

public class PeriodoInvalidoException extends RuntimeException {
    public PeriodoInvalidoException(String mensagem) {
        super(mensagem);
    }
}
