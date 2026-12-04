package br.com.portfolio.reservas.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record NovoUsuario(
        @NotBlank @Size(max = 120) String nome,
        @NotBlank @Email @Size(max = 254) String email,
        @NotBlank @Size(min = 12, max = 72) String senha) {

    // Evita que o uso acidental do toString() exponha a senha.
    @Override
    public String toString() {
        return "NovoUsuario";
    }
}
