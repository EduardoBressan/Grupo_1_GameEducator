package com.example.grupo_1_gameeducator.acesso;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.example.grupo_1_gameeducator.acesso.adapter.jwt.EmissorDeTokenJjwt;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

// AF (RNF03): o adapter JWT assina e le o token; segredo diferente ou token adulterado nao passam.
class EmissorDeTokenJjwtTest {

    private static final String SEGREDO = "um-segredo-de-teste-com-mais-de-32-caracteres-ok";

    @Test
    @DisplayName("Token emitido pode ser lido de volta com os mesmos dados")
    void ciclo() {
        EmissorDeTokenJjwt emissor = new EmissorDeTokenJjwt(SEGREDO, 5);

        String token = emissor.emitir(new Sessao("ana@empresa.com", Papel.COLABORADOR, 7L));
        Sessao lida = emissor.ler(token).orElseThrow();

        assertEquals("ana@empresa.com", lida.email());
        assertEquals(Papel.COLABORADOR, lida.papel());
        assertEquals(7L, lida.alunoId());
    }

    @Test
    @DisplayName("Admin nao tem alunoId")
    void adminSemAluno() {
        EmissorDeTokenJjwt emissor = new EmissorDeTokenJjwt(SEGREDO, 5);

        Sessao lida = emissor.ler(emissor.emitir(new Sessao("admin@empresa.com", Papel.ADMIN, null))).orElseThrow();

        assertNull(lida.alunoId());
        assertTrue(lida.ehAdmin());
    }

    @Test
    @DisplayName("Token assinado com outro segredo, adulterado ou expirado e recusado")
    void recusados() {
        EmissorDeTokenJjwt emissor = new EmissorDeTokenJjwt(SEGREDO, 5);
        EmissorDeTokenJjwt outro = new EmissorDeTokenJjwt("outro-segredo-totalmente-diferente-com-32-chars", 5);
        EmissorDeTokenJjwt expirado = new EmissorDeTokenJjwt(SEGREDO, -1);
        Sessao sessao = new Sessao("ana@empresa.com", Papel.COLABORADOR, 7L);

        assertTrue(emissor.ler(outro.emitir(sessao)).isEmpty());
        assertTrue(emissor.ler(emissor.emitir(sessao) + "x").isEmpty());
        assertTrue(emissor.ler(expirado.emitir(sessao)).isEmpty());
        assertTrue(emissor.ler("nao-e-um-jwt").isEmpty());
    }
}
