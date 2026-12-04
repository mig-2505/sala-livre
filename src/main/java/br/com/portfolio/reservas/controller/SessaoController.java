package br.com.portfolio.reservas.controller;

import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/sessao")
public class SessaoController {
    @GetMapping("/csrf")
    public ResponseEntity<CsrfResposta> csrf(CsrfToken csrf) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
                .body(new CsrfResposta(csrf.getHeaderName(), csrf.getToken()));
    }

    public record CsrfResposta(String headerName, String token) {}
}
