package br.com.portfolio.reservas.config;

import java.io.IOException;

import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.DispatcherType;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.crypto.factory.PasswordEncoderFactories;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.csrf.CsrfException;

@Configuration
public class SecurityConfig {
    @Bean
    SecurityFilterChain seguranca(HttpSecurity http, ObjectMapper json) throws Exception {
        return http
                .authorizeHttpRequests(regras -> regras
                        .dispatcherTypeMatchers(DispatcherType.ERROR).permitAll()
                        .requestMatchers(HttpMethod.GET, "/api/salas/disponiveis", "/api/sessao/csrf",
                                "/login/confirmacao").permitAll()
                        .requestMatchers(HttpMethod.POST, "/api/salas", "/api/usuarios").hasRole("ADMIN")
                        .anyRequest().authenticated())
                .formLogin(login -> login
                        .usernameParameter("email")
                        .successHandler((pedido, resposta, usuario) ->
                                resposta.setStatus(HttpStatus.NO_CONTENT.value()))
                        .failureHandler((pedido, resposta, erro) ->
                                escreverProblema(resposta, json, HttpStatus.UNAUTHORIZED, "E-mail ou senha inválidos."))
                        .permitAll())
                .logout(logout -> logout.deleteCookies("JSESSIONID")
                        .logoutSuccessHandler((pedido, resposta, usuario) ->
                                resposta.setStatus(HttpStatus.NO_CONTENT.value())))
                .exceptionHandling(erros -> erros
                        .authenticationEntryPoint((pedido, resposta, erro) ->
                                escreverProblema(resposta, json, HttpStatus.UNAUTHORIZED, "Faça login para continuar."))
                        .accessDeniedHandler((pedido, resposta, erro) ->
                                escreverProblema(resposta, json, HttpStatus.FORBIDDEN,
                                        erro instanceof CsrfException
                                                ? "Token CSRF ausente ou inválido. Obtenha um novo token para esta sessão."
                                                : "Sua conta não tem permissão para executar esta operação.")))
                .build();
    }

    @Bean
    PasswordEncoder passwordEncoder() {
        return PasswordEncoderFactories.createDelegatingPasswordEncoder();
    }

    private static void escreverProblema(HttpServletResponse resposta, ObjectMapper json,
            HttpStatus status, String mensagem) throws IOException {
        resposta.setStatus(status.value());
        resposta.setContentType(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
        json.writeValue(resposta.getOutputStream(), ProblemDetail.forStatusAndDetail(status, mensagem));
    }
}
