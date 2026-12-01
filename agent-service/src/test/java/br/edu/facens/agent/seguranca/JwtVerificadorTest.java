package br.edu.facens.agent.seguranca;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.util.Date;

// AF (RNF03): o agent-service so confia em token assinado com o segredo compartilhado.
class JwtVerificadorTest {

    private static final String SEGREDO = "um-segredo-de-teste-com-mais-de-32-caracteres-ok";

    private final JwtVerificador verificador = new JwtVerificador(SEGREDO);

    private String token(String segredo, String papel, Integer alunoId, long expiraEmMs) {
        var builder = Jwts.builder()
                .subject("ana@empresa.com")
                .claim("papel", papel)
                .expiration(new Date(System.currentTimeMillis() + expiraEmMs));
        if (alunoId != null) {
            builder.claim("alunoId", alunoId);
        }
        return builder.signWith(Keys.hmacShaKeyFor(segredo.getBytes(StandardCharsets.UTF_8))).compact();
    }

    @Test
    @DisplayName("Token valido vira Sessao com papel, aluno e o proprio token")
    void tokenValido() {
        String token = token(SEGREDO, "COLABORADOR", 7, 60_000);

        Sessao sessao = verificador.verificar(token).orElseThrow();

        assertEquals("ana@empresa.com", sessao.email());
        assertEquals("COLABORADOR", sessao.papel());
        assertEquals(7L, sessao.alunoId());
        assertEquals(token, sessao.token());
    }

    @Test
    @DisplayName("Token com outro segredo, expirado, vazio ou nulo e recusado")
    void tokenRecusado() {
        assertTrue(verificador.verificar(token("outro-segredo-totalmente-diferente-com-32-chars", "ADMIN", null, 60_000)).isEmpty());
        assertTrue(verificador.verificar(token(SEGREDO, "ADMIN", null, -60_000)).isEmpty());
        assertTrue(verificador.verificar("").isEmpty());
        assertTrue(verificador.verificar(null).isEmpty());
        assertTrue(verificador.verificar("lixo").isEmpty());
    }

    @Test
    @DisplayName("Colaborador so ve o proprio aluno; admin ve qualquer um")
    void escopoDaSessao() {
        Sessao ana = verificador.verificar(token(SEGREDO, "COLABORADOR", 7, 60_000)).orElseThrow();
        Sessao admin = verificador.verificar(token(SEGREDO, "ADMIN", null, 60_000)).orElseThrow();

        assertTrue(ana.podeVerAluno(7L));
        assertFalse(ana.podeVerAluno(8L));
        assertTrue(admin.podeVerAluno(8L));
        assertNull(admin.alunoId());
    }
}
