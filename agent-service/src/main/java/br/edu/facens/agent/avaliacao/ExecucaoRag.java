package br.edu.facens.agent.avaliacao;

import java.time.Instant;
import java.util.List;

// Evidencia exata de uma execucao do RAG: a pergunta, os trechos recuperados e a resposta gerada.
// E isso que o RAGAS avalia depois. Guardado por usuario: so o dono (ou o ADMIN) enxerga.
public record ExecucaoRag(
        String id,
        String emailDoUsuario,
        Long alunoId,
        String pergunta,
        List<String> contextos,
        String resposta,
        String origem,
        Instant criadaEm) {

    public ExecucaoRag {
        contextos = List.copyOf(contextos);
    }

    // So faz sentido avaliar o que teve documento recuperado e resposta: sem isso o RAGAS nao tem o que medir.
    public boolean avaliavel() {
        return !contextos.isEmpty() && resposta != null && !resposta.isBlank();
    }
}
