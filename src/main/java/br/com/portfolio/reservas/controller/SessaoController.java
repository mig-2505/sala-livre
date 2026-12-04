package br.com.portfolio.reservas.controller;

import java.util.Map;

import br.com.portfolio.reservas.security.UsuarioAutenticado;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class SessaoController {
    @GetMapping("/api/sessao/csrf")
    public ResponseEntity<CsrfResposta> csrf(CsrfToken csrf) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
                .body(new CsrfResposta(csrf.getHeaderName(), csrf.getToken()));
    }

    @GetMapping("/login/confirmacao")
    public ResponseEntity<Map<String, String>> confirmar(@AuthenticationPrincipal UsuarioAutenticado usuario) {
        if (usuario == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).cacheControl(CacheControl.noStore())
                    .body(Map.of("mensagem", "Login não feito."));
        }

        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
                .body(Map.of("nome", usuario.nome(), "email", usuario.getUsername()));
    }

    public record CsrfResposta(String headerName, String token) {}
}
