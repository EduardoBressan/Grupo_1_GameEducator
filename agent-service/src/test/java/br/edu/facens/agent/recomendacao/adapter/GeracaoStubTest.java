package br.edu.facens.agent.recomendacao.adapter;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import br.edu.facens.agent.recomendacao.PedidoDeGeracao;
import br.edu.facens.agent.recomendacao.Trecho;
import br.edu.facens.agent.recomendacao.adapter.ai.GeracaoStub;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;

// RNF05: o modo padrao nao gasta nada e deixa claro que nao houve LLM.
class GeracaoStubTest {

    private final GeracaoStub stub = new GeracaoStub();

    @Test
    @DisplayName("Monta a resposta a partir dos trechos, numerada e marcada como stub")
    void respostaMarcadaComoStub() {
        String texto = stub.gerar(new PedidoDeGeracao("sistema", "usuario", List.of(
                new Trecho("trilha-devops.md", "Trilha de DevOps", "Curso",
                        "O curso DevOps Essencial cobre CI/CD. Tem enfase em pipelines.", 0.4),
                new Trecho("politica-capacitacao.md", "Politica", "Horas",
                        "Cada colaborador tem direito a quatro horas semanais.", 0.2))));

        assertTrue(texto.startsWith("[modo stub, sem LLM]"), texto);
        assertTrue(texto.contains("[1] O curso DevOps Essencial cobre CI/CD."), texto);
        assertTrue(texto.contains("[2] Cada colaborador tem direito a quatro horas semanais."), texto);
        assertEquals("stub", stub.modo());
    }

    @Test
    @DisplayName("Trecho muito longo e cortado")
    void cortaTrechoLongo() {
        String longo = "palavra ".repeat(80);

        String texto = stub.gerar(new PedidoDeGeracao("s", "u", List.of(new Trecho("x.md", "X", "S", longo, 0.1))));

        assertTrue(texto.contains("..."), texto);
        assertTrue(texto.length() < 300, "tamanho " + texto.length());
    }

    @Test
    @DisplayName("Sem trechos, nao quebra")
    void semTrechos() {
        assertEquals("[modo stub, sem LLM] Com base nos documentos institucionais:\n",
                stub.gerar(new PedidoDeGeracao("s", "u", List.of())));
    }
}
