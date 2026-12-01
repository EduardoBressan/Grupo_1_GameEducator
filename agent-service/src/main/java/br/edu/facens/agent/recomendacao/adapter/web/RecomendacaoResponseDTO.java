package br.edu.facens.agent.recomendacao.adapter.web;

import br.edu.facens.agent.recomendacao.Recomendacao;
import br.edu.facens.agent.recomendacao.Trecho;

import java.time.Instant;
import java.util.List;

public record RecomendacaoResponseDTO(
        Long alunoId,
        String origem,
        String texto,
        List<FonteDTO> fontes,
        boolean perfilConsiderado,
        String modoLlm,
        boolean emCache,
        Instant geradaEm) {

    public record FonteDTO(String documento, String titulo, String secao, String trecho, double score) {
    }

    // Mapeamento manual, no padrao do projeto.
    static RecomendacaoResponseDTO de(Recomendacao r) {
        List<FonteDTO> fontes = r.fontes().stream().map(RecomendacaoResponseDTO::fonte).toList();
        return new RecomendacaoResponseDTO(r.alunoId(), r.origem().name(), r.texto(), fontes,
                r.perfilConsiderado(), r.modoLlm(), r.emCache(), r.geradaEm());
    }

    private static FonteDTO fonte(Trecho t) {
        return new FonteDTO(t.documento(), t.titulo(), t.secao(), t.texto(), t.score());
    }
}
