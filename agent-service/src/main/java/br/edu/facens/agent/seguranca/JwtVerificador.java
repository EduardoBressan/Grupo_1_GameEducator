package br.edu.facens.agent.seguranca;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.util.Optional;

// AF (RNF03): valida o JWT emitido pelo Core (mesmo segredo HS256). Defesa em profundidade:
// mesmo atras do Gateway, o servico nao confia em cabecalhos, so no token assinado.
@Component
public class JwtVerificador {

    private final SecretKey chave;

    public JwtVerificador(@Value("${seguranca.jwt.secret}") String segredo) {
        this.chave = Keys.hmacShaKeyFor(segredo.getBytes(StandardCharsets.UTF_8));
    }

    public Optional<Sessao> verificar(String token) {
        if (token == null || token.isBlank()) {
            return Optional.empty();
        }
        try {
            Claims claims = Jwts.parser().verifyWith(chave).build().parseSignedClaims(token).getPayload();
            Object alunoId = claims.get("alunoId");
            Long id = alunoId instanceof Number numero ? numero.longValue() : null;
            return Optional.of(new Sessao(claims.getSubject(), String.valueOf(claims.get("papel")), id, token));
        } catch (JwtException | IllegalArgumentException e) {
            return Optional.empty();
        }
    }
}
