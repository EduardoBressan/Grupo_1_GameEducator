package br.edu.facens.gateway;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.core.Ordered;
import org.springframework.core.io.buffer.DataBuffer;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.server.reactive.ServerHttpRequest;
import org.springframework.http.server.reactive.ServerHttpResponse;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.util.List;

// AF (RNF03): o Gateway e a unica porta de entrada. Valida o JWT na borda, antes de qualquer servico.
// Rotas publicas: login, health e documentacao. O resto exige "Authorization: Bearer <token>".
// Depois de validar, repassa a identidade nos cabecalhos X-User-* (descartando os que o cliente tentou enviar).
@Component
public class JwtAuthFilter implements GlobalFilter, Ordered {

    static final List<String> PUBLICOS = List.of(
            "/api/v1/auth/login", "/actuator", "/swagger-ui", "/v3/api-docs");

    private final SecretKey chave;

    public JwtAuthFilter(@Value("${seguranca.jwt.secret}") String segredo) {
        this.chave = Keys.hmacShaKeyFor(segredo.getBytes(StandardCharsets.UTF_8));
    }

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {
        ServerHttpRequest request = exchange.getRequest();
        String caminho = request.getURI().getPath();

        if (HttpMethod.OPTIONS.equals(request.getMethod()) || publico(caminho)) {
            return chain.filter(exchange);
        }

        String cabecalho = request.getHeaders().getFirst(HttpHeaders.AUTHORIZATION);
        if (cabecalho == null || !cabecalho.regionMatches(true, 0, "Bearer ", 0, 7)) {
            return negar(exchange, "Token ausente.");
        }

        Claims claims;
        try {
            claims = Jwts.parser().verifyWith(chave).build()
                    .parseSignedClaims(cabecalho.substring(7).trim()).getPayload();
        } catch (JwtException | IllegalArgumentException e) {
            return negar(exchange, "Token invalido ou expirado.");
        }

        Object alunoId = claims.get("alunoId");
        ServerHttpRequest comIdentidade = request.mutate().headers(h -> {
            h.remove("X-User-Email");
            h.remove("X-User-Papel");
            h.remove("X-Aluno-Id");
            h.add("X-User-Email", claims.getSubject());
            h.add("X-User-Papel", String.valueOf(claims.get("papel")));
            if (alunoId != null) {
                h.add("X-Aluno-Id", String.valueOf(alunoId));
            }
        }).build();
        return chain.filter(exchange.mutate().request(comIdentidade).build());
    }

    static boolean publico(String caminho) {
        return PUBLICOS.stream().anyMatch(caminho::startsWith);
    }

    private Mono<Void> negar(ServerWebExchange exchange, String mensagem) {
        ServerHttpResponse resposta = exchange.getResponse();
        resposta.setStatusCode(HttpStatus.UNAUTHORIZED);
        resposta.getHeaders().setContentType(MediaType.APPLICATION_JSON);
        DataBuffer corpo = resposta.bufferFactory()
                .wrap(("{\"erro\":\"" + mensagem + "\"}").getBytes(StandardCharsets.UTF_8));
        return resposta.writeWith(Mono.just(corpo));
    }

    @Override
    public int getOrder() {
        return Ordered.HIGHEST_PRECEDENCE + 10;
    }
}
