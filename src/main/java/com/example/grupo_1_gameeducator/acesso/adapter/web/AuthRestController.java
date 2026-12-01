package com.example.grupo_1_gameeducator.acesso.adapter.web;

import com.example.grupo_1_gameeducator.acesso.AcessoApi;
import com.example.grupo_1_gameeducator.acesso.Sessao;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

// AF (RNF03): login. Adapter de entrada do modulo de acesso.
@RestController
@RequestMapping("/api/v1/auth")
@Tag(name = "Acesso")
public class AuthRestController {

    private final AcessoApi acesso;

    public AuthRestController(AcessoApi acesso) {
        this.acesso = acesso;
    }

    public static class LoginRequest {
        public String email;
        public String senha;
    }

    @PostMapping("/login")
    @Operation(summary = "Entrar com e-mail e senha e receber o token JWT")
    public ResponseEntity<Map<String, Object>> entrar(@RequestBody LoginRequest pedido) {
        return acesso.entrar(pedido.email, pedido.senha)
                .map(token -> {
                    Sessao sessao = acesso.validar(token).orElseThrow();
                    Map<String, Object> corpo = new java.util.LinkedHashMap<>();
                    corpo.put("token", token);
                    corpo.put("email", sessao.email());
                    corpo.put("papel", sessao.papel().name());
                    corpo.put("alunoId", sessao.alunoId());
                    return ResponseEntity.ok(corpo);
                })
                .orElseGet(() -> ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                        .body(Map.of("erro", "E-mail ou senha invalidos.")));
    }

    @GetMapping("/eu")
    @Operation(summary = "Dados da sessao atual")
    public ResponseEntity<Map<String, Object>> eu(
            @RequestAttribute(name = JwtFiltro.ATRIBUTO_SESSAO, required = false) Sessao sessao) {
        if (sessao == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(Map.of("erro", "Sem sessao."));
        }
        Map<String, Object> corpo = new java.util.LinkedHashMap<>();
        corpo.put("email", sessao.email());
        corpo.put("papel", sessao.papel().name());
        corpo.put("alunoId", sessao.alunoId());
        return ResponseEntity.ok(corpo);
    }
}
