package br.edu.facens.agent.avaliacao;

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

// RNF04: o nucleo do modulo de avaliacao fala com PORTAS. Nao conhece HTTP, FastAPI nem o RAGAS:
// trocar o avaliador (outro framework de metricas) e trocar um adapter.
class FronteiraAvaliacaoTest {

    private static final Path MODULO = Path.of("src/main/java/br/edu/facens/agent/avaliacao");

    private static final List<String> PROIBIDOS_NO_NUCLEO = List.of(
            "import org.springframework.ai.",
            "import org.springframework.web.",
            "import org.springframework.http.",
            "import java.net.http.",
            "RestClient",
            "ragas",
            "openai",
            "OpenAi");

    @Test
    @DisplayName("O nucleo nao conhece HTTP, o RAGAS nem o provedor de LLM")
    void nucleoFalaSoComPortas() throws IOException {
        List<String> achados = new ArrayList<>();
        for (Path arquivo : arquivosJava(MODULO, false)) {
            String conteudo = Files.readString(arquivo);
            for (String termo : PROIBIDOS_NO_NUCLEO) {
                if (conteudo.contains(termo)) {
                    achados.add(arquivo.getFileName() + " usa " + termo);
                }
            }
        }
        assertEquals(List.of(), achados);
    }

    @Test
    @DisplayName("A implementacao do caso de uso nao e visivel fora do modulo")
    void casoDeUsoNaoEPublico() {
        assertFalse(Modifier.isPublic(AvaliacaoService.class.getModifiers()));
    }

    @Test
    @DisplayName("O contrato HTTP com o avaliador e o mesmo da V5.3.2 (experiments/run e experiments/{id})")
    void mantemOContratoDaDisciplina() throws IOException {
        String adapter = Files.readString(MODULO.resolve("adapter/http/AvaliadorRagHttp.java"));

        assertTrue(adapter.contains("/experiments/run"));
        assertTrue(adapter.contains("/experiments/{id}"));
        assertTrue(adapter.contains("implements AvaliadorRagPort"));
    }

    @Test
    @DisplayName("RNF03: o caso de uso nao registra em log a pergunta nem a resposta do colaborador")
    void naoRegistraConteudoSensivelNoLog() throws IOException {
        String servico = Files.readString(MODULO.resolve("AvaliacaoService.java"));

        for (String chamada : List.of("LOG.info", "LOG.warn", "LOG.error", "LOG.debug")) {
            int posicao = servico.indexOf(chamada);
            while (posicao >= 0) {
                String trecho = servico.substring(posicao, servico.indexOf(";", posicao));
                assertFalse(trecho.contains("pergunta()"), trecho);
                assertFalse(trecho.contains("resposta()"), trecho);
                assertFalse(trecho.contains("contextos()"), trecho);
                posicao = servico.indexOf(chamada, posicao + 1);
            }
        }
    }

    @Test
    @DisplayName("O registro das execucoes fica em memoria, sem banco (limitacao declarada)")
    void registroEmMemoria() throws IOException {
        String registro = Files.readString(MODULO.resolve("adapter/http/RegistroDeExecucoesEmMemoria.java"));

        assertTrue(registro.contains("ConcurrentHashMap"));
        assertFalse(registro.contains("jakarta.persistence"));
        assertFalse(registro.contains("JdbcTemplate"));
    }

    private static List<Path> arquivosJava(Path pasta, boolean incluirSubpastas) throws IOException {
        try (Stream<Path> arquivos = Files.walk(pasta, incluirSubpastas ? Integer.MAX_VALUE : 1)) {
            return arquivos.filter(p -> p.toString().endsWith(".java")).toList();
        }
    }
}
