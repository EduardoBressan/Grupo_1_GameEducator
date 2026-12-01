package br.edu.facens.agent.recomendacao;

import java.time.Instant;
import java.util.List;

// RF03: resposta da recomendacao, sempre dizendo de onde veio (mesmo padrao de Recomendacoes/Classificacao).
public record Recomendacao(
        Long alunoId,
        Origem origem,
        String texto,
        List<Trecho> fontes,
        boolean perfilConsiderado,
        String modoLlm,
        boolean emCache,
        Instant geradaEm) {

    public enum Origem {
        RAG_LLM,          // documentos recuperados + texto gerado
        RAG_SEM_LLM,      // gerador indisponivel: devolve so os trechos recuperados
        SEM_RESULTADOS,   // nenhum documento relevante: nao inventa resposta
        INDISPONIVEL      // busca de documentos fora do ar
    }

    public Recomendacao comoCache() {
        return new Recomendacao(alunoId, origem, texto, fontes, perfilConsiderado, modoLlm, true, geradaEm);
    }
}
