package com.example.grupo_1_gameeducator.treinamento;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.lang.reflect.Modifier;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

// AF (RNF01/RNF04): garante que o fluxo essencial nao depende do treinamento e que so os adapters conhecem HTTP e JPA.
class FronteiraTreinamentoTest {

    private static final Path RAIZ = Path.of("src/main/java/com/example/grupo_1_gameeducator");

    @Test
    @DisplayName("Dominio, Conquistas e Matricula nao dependem do modulo de treinamento")
    void fluxoEssencialNaoDependeDoMl() throws IOException {
        List<Path> fluxoEssencial = new ArrayList<>();
        fluxoEssencial.addAll(arquivosJava(RAIZ.resolve("domain"), true));
        fluxoEssencial.addAll(arquivosJava(RAIZ.resolve("conquistas"), true));
        fluxoEssencial.add(RAIZ.resolve("service/MatriculaService.java"));

        assertEquals(List.of(), violacoes(fluxoEssencial, List.of("grupo_1_gameeducator.treinamento")));
    }

    @Test
    @DisplayName("O nucleo do modulo nao conhece HTTP nem JPA; so os adapters conhecem")
    void nucleoNaoConheceInfraestrutura() throws IOException {
        List<Path> nucleo = arquivosJava(RAIZ.resolve("treinamento"), false);

        assertEquals(List.of(), violacoes(nucleo, List.of(
                "import org.springframework.web.",
                "import org.springframework.http.",
                "import java.net.",
                "import org.springframework.amqp.",
                "import jakarta.persistence.",
                "import org.springframework.data.",
                "grupo_1_gameeducator.repository")));
    }

    @Test
    @DisplayName("A implementacao do caso de uso nao e visivel fora do modulo")
    void casoDeUsoNaoEPublico() {
        assertFalse(Modifier.isPublic(TreinamentoService.class.getModifiers()));
    }

    private static List<Path> arquivosJava(Path pasta, boolean incluirSubpastas) throws IOException {
        try (Stream<Path> arquivos = Files.walk(pasta, incluirSubpastas ? Integer.MAX_VALUE : 1)) {
            return arquivos.filter(p -> p.toString().endsWith(".java")).toList();
        }
    }

    private static List<String> violacoes(List<Path> arquivos, List<String> proibidos) throws IOException {
        List<String> achados = new ArrayList<>();
        for (Path arquivo : arquivos) {
            String conteudo = Files.readString(arquivo);
            for (String termo : proibidos) {
                if (conteudo.contains(termo)) {
                    achados.add(arquivo.getFileName() + " usa " + termo);
                }
            }
        }
        return achados;
    }
}
