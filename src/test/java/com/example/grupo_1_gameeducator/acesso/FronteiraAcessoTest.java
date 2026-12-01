package com.example.grupo_1_gameeducator.acesso;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.lang.reflect.Modifier;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

// AF (RNF03/ADR-AF-01): teste de arquitetura do modulo de acesso, no mesmo padrao do FronteiraHexagonalTest.
// O nucleo (portas e caso de uso) nao pode conhecer JPA, JWT, BCrypt nem HTTP: so os adapters conhecem.
class FronteiraAcessoTest {

    private static final Path MODULO = Path.of("src/main/java/com/example/grupo_1_gameeducator/acesso");

    private static final List<String> PROIBIDOS_NO_NUCLEO = List.of(
            "import jakarta.persistence.",
            "import org.springframework.data.",
            "import org.springframework.web.",
            "import org.springframework.security.",
            "import io.jsonwebtoken.",
            "import jakarta.servlet.");

    @Test
    @DisplayName("O nucleo do modulo Acesso nao importa JPA, Spring Data, web, BCrypt nem JWT")
    void nucleoNaoImportaInfraestrutura() throws IOException {
        List<String> violacoes = new ArrayList<>();
        try (Stream<Path> arquivos = Files.list(MODULO)) {
            for (Path arquivo : arquivos.filter(p -> p.toString().endsWith(".java")).toList()) {
                String fonte = Files.readString(arquivo);
                PROIBIDOS_NO_NUCLEO.stream()
                        .filter(fonte::contains)
                        .forEach(imp -> violacoes.add(arquivo.getFileName() + " -> " + imp));
            }
        }
        assertEquals(List.of(), violacoes);
    }

    @Test
    @DisplayName("As portas sao interfaces publicas e o caso de uso nao e visivel fora do modulo")
    void portasPublicasECasoDeUsoEscondido() {
        for (Class<?> porta : List.of(AcessoApi.class, ProvedorDeUsuarios.class, EmissorDeToken.class,
                CodificadorDeSenha.class)) {
            assertTrue(porta.isInterface());
            assertTrue(Modifier.isPublic(porta.getModifiers()));
        }
        assertFalse(Modifier.isPublic(AcessoService.class.getModifiers()));
    }
}
