package br.com.portfolio.reservas.config;

import br.com.portfolio.reservas.dto.NovoUsuario;
import br.com.portfolio.reservas.exception.EmailEmUsoException;
import br.com.portfolio.reservas.model.Papel;
import br.com.portfolio.reservas.repository.UsuarioRepository;
import br.com.portfolio.reservas.service.UsuarioService;
import jakarta.validation.Validator;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
@ConditionalOnProperty(name = "sala-livre.admin.bootstrap", havingValue = "true")
public class AdministradorInicialConfig {
    @Bean
    ApplicationRunner cadastrarAdministradorInicial(UsuarioRepository usuarios, UsuarioService cadastro,
            Validator validador,
            @Value("${sala-livre.admin.nome}") String nome,
            @Value("${sala-livre.admin.email}") String email,
            @Value("${sala-livre.admin.senha}") String senha) {
        return args -> {
            if (usuarios.existsByPapel(Papel.ADMIN)) {
                return;
            }

            var dados = new NovoUsuario(nome, email, senha);
            if (!validador.validate(dados).isEmpty()) {
                throw new IllegalStateException("Configuração inválida para o administrador inicial.");
            }

            try {
                cadastro.cadastrar(dados, Papel.ADMIN);
            } catch (EmailEmUsoException erro) {
                if (!usuarios.existsByPapel(Papel.ADMIN)) {
                    throw erro;
                }
            }
        };
    }
}
