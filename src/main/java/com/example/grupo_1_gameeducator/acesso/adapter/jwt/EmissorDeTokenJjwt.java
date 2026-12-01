package com.example.grupo_1_gameeducator.acesso.adapter.jwt;

import com.example.grupo_1_gameeducator.acesso.EmissorDeToken;
import com.example.grupo_1_gameeducator.acesso.Papel;
import com.example.grupo_1_gameeducator.acesso.Sessao;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.util.Date;
import java.util.Optional;

// Adapter de saida: JWT assinado com HS256. O mesmo segredo e usado pelo Gateway e pelo agent-service.
@Component
public class EmissorDeTokenJjwt implements EmissorDeToken {

    private final SecretKey chave;
    private final long expiracaoMinutos;

    public EmissorDeTokenJjwt(
            @Value("${seguranca.jwt.secret:troque-este-segredo-de-pelo-menos-32-caracteres-aaaa}") String segredo,
            @Value("${seguranca.jwt.expiracao-minutos:120}") long expiracaoMinutos) {
        this.chave = Keys.hmacShaKeyFor(segredo.getBytes(StandardCharsets.UTF_8));
        this.expiracaoMinutos = expiracaoMinutos;
    }

    @Override
    public String emitir(Sessao sessao) {
        long agora = System.currentTimeMillis();
        return Jwts.builder()
                .subject(sessao.email())
                .claim("papel", sessao.papel().name())
                .claim("alunoId", sessao.alunoId())
                .issuedAt(new Date(agora))
                .expiration(new Date(agora + expiracaoMinutos * 60_000L))
                .signWith(chave)
                .compact();
    }

    @Override
    public Optional<Sessao> ler(String token) {
        try {
            Claims claims = Jwts.parser().verifyWith(chave).build().parseSignedClaims(token).getPayload();
            Object alunoId = claims.get("alunoId");
            Long id = alunoId instanceof Number numero ? numero.longValue() : null;
            Papel papel = Papel.valueOf(claims.get("papel", String.class));
            return Optional.of(new Sessao(claims.getSubject(), papel, id));
        } catch (JwtException | IllegalArgumentException e) {
            return Optional.empty();
        }
    }
}
