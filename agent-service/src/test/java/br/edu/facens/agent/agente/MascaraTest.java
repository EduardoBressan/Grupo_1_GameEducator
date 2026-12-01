package br.edu.facens.agent.agente;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

// RNF03: o log de auditoria nao pode virar uma lista de e-mails.
class MascaraTest {

    @Test
    @DisplayName("Mantem o dominio e esconde o usuario do e-mail")
    void mascaraEmail() {
        assertEquals("a**@empresa.com", Mascara.email("ana@empresa.com"));
        assertEquals("a********@empresa.com", Mascara.email("ana.souza@empresa.com"));
        assertEquals("a*@x.com", Mascara.email("ab@x.com"));
        assertEquals("a*@x.com", Mascara.email("a@x.com"));
    }

    @Test
    @DisplayName("Entrada vazia, nula ou sem arroba nao quebra nem vaza o valor inteiro")
    void casosDeBorda() {
        assertEquals("(sem e-mail)", Mascara.email(null));
        assertEquals("(sem e-mail)", Mascara.email("  "));
        assertEquals("a*******", Mascara.email("anonimo1"));
    }

    @Test
    @DisplayName("Do texto do usuario so o tamanho vai para o log, nunca o conteudo")
    void mascaraTexto() {
        String registro = Mascara.tamanhoDeTexto("Quero me matricular no curso de DevOps porque preciso automatizar");

        assertFalse(registro.contains("DevOps"), registro);
        assertFalse(registro.contains("matricular"), registro);
        assertTrue(registro.contains("65 caracteres"), registro);
        assertEquals("texto vazio", Mascara.tamanhoDeTexto(null));
        assertEquals("texto vazio", Mascara.tamanhoDeTexto("   "));
        assertEquals("texto de 5 caracteres (conteudo nao registrado)", Mascara.tamanhoDeTexto("  curto  "));
    }
}
