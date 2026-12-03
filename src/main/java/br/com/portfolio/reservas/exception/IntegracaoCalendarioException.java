package br.com.portfolio.reservas.exception;

public class IntegracaoCalendarioException extends RuntimeException {
    private final boolean temporaria;

    public IntegracaoCalendarioException(String categoria, boolean temporaria) {
        super(categoria);
        this.temporaria = temporaria;
    }

    public boolean temporaria() {
        return temporaria;
    }
}
