package br.edu.facens.gateway;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.mock.http.server.reactive.MockServerHttpRequest;
import org.springframework.mock.web.server.MockServerWebExchange;
import reactor.core.publisher.Mono;

import java.nio.charset.StandardCharsets;
import java.util.Date;
import java.util.concurrent.atomic.AtomicReference;

// AF (RNF03): testa o filtro de JWT do Gateway sem subir o Spring (so o filtro e um exchange falso).
class JwtAuthFilterTest {

    private static final String SEGREDO = "um-segredo-de-teste-com-mais-de-32-caracteres-ok";

    private final JwtAuthFilter filtro = new JwtAuthFilter(SEGREDO);

    private String token(String segredo, long expiraEmMs) {
        return Jwts.builder()
                .subject("ana@empresa.com")
                .claim("papel", "COLABORADOR")
                .claim("alunoId", 7)
                .expiration(new Date(System.currentTimeMillis() + expiraEmMs))
                .signWith(Keys.hmacShaKeyFor(segredo.getBytes(StandardCharsets.UTF_8)))
                .compact();
    }

    private MockServerWebExchange exchange(String caminho, String authorization) {
        MockServerHttpRequest.BaseBuilder<?> pedido = MockServerHttpRequest.get(caminho);
        if (authorization != null) {
            pedido.header("Authorization", authorization);
            pedido.header("X-User-Papel", "ADMIN"); // tentativa de forjar identidade
        }
        return MockServerWebExchange.from(pedido);
    }

    @Test
    @DisplayName("Sem token em rota protegida -> 401 e o servico de destino nao e chamado")
    void semToken() {
        MockServerWebExchange exchange = exchange("/api/alunos/7", null);
        AtomicReference<Boolean> chamou = new AtomicReference<>(false);

        filtro.filter(exchange, e -> {
            chamou.set(true);
            return Mono.empty();
        }).block();

        assertEquals(HttpStatus.UNAUTHORIZED, exchange.getResponse().getStatusCode());
        assertFalse(chamou.get());
    }

    @Test
    @DisplayName("Token com outro segredo ou expirado -> 401")
    void tokenInvalido() {
        MockServerWebExchange outroSegredo = exchange("/api/alunos/7",
                "Bearer " + token("outro-segredo-totalmente-diferente-com-32-chars", 60_000));
        MockServerWebExchange expirado = exchange("/api/alunos/7", "Bearer " + token(SEGREDO, -60_000));

        filtro.filter(outroSegredo, e -> Mono.empty()).block();
        filtro.filter(expirado, e -> Mono.empty()).block();

        assertEquals(HttpStatus.UNAUTHORIZED, outroSegredo.getResponse().getStatusCode());
        assertEquals(HttpStatus.UNAUTHORIZED, expirado.getResponse().getStatusCode());
    }

    @Test
    @DisplayName("Token valido segue adiante e a identidade vai nos cabecalhos, sem aceitar a forjada")
    void tokenValido() {
        MockServerWebExchange exchange = exchange("/api/alunos/7", "Bearer " + token(SEGREDO, 60_000));
        AtomicReference<org.springframework.web.server.ServerWebExchange> recebido = new AtomicReference<>();

        filtro.filter(exchange, e -> {
            recebido.set(e);
            return Mono.empty();
        }).block();

        assertTrue(recebido.get() != null);
        var cabecalhos = recebido.get().getRequest().getHeaders();
        assertEquals("ana@empresa.com", cabecalhos.getFirst("X-User-Email"));
        assertEquals("COLABORADOR", cabecalhos.getFirst("X-User-Papel"));
        assertEquals("7", cabecalhos.getFirst("X-Aluno-Id"));
        assertEquals(1, cabecalhos.get("X-User-Papel").size());
    }

    @Test
    @DisplayName("Login, health e documentacao sao publicos")
    void rotasPublicas() {
        MockServerWebExchange login = exchange("/api/v1/auth/login", null);
        AtomicReference<Boolean> passou = new AtomicReference<>(false);

        filtro.filter(login, e -> {
            passou.set(true);
            return Mono.empty();
        }).block();

        assertTrue(passou.get());
        assertNull(login.getResponse().getStatusCode());
        assertTrue(JwtAuthFilter.publico("/actuator/health"));
        assertTrue(JwtAuthFilter.publico("/swagger-ui/index.html"));
        assertFalse(JwtAuthFilter.publico("/api/alunos"));
    }
}
