package br.edu.facens.agent.avaliacao.adapter.web;

import br.edu.facens.agent.avaliacao.ExecucaoRag;
import br.edu.facens.agent.avaliacao.ResultadoDaAvaliacao;

import java.time.Instant;
import java.util.List;
import java.util.Map;

// DTOs da borda web. Mapeamento manual, como no resto do projeto: o dominio nao vira JSON por acidente.
public final class AvaliacaoDTOs {

    private AvaliacaoDTOs() {
    }

    public static class AvaliacaoRequest {
        public String execucaoId;
        public String referencia;
    }

    public record ExecucaoResponse(
            String id,
            Long alunoId,
            String pergunta,
            List<String> contextos,
            String resposta,
            String origem,
            Instant criadaEm,
            boolean avaliavel) {

        public static ExecucaoResponse de(ExecucaoRag execucao) {
            return new ExecucaoResponse(execucao.id(), execucao.alunoId(), execucao.pergunta(),
                    execucao.contextos(), execucao.resposta(), execucao.origem(), execucao.criadaEm(),
                    execucao.avaliavel());
        }
    }

    public record ResultadoResponse(
            String avaliacaoId,
            String execucaoId,
            String status,
            List<String> metricasPedidas,
            Map<String, Double> notas,
            boolean referenciaInformada,
            String motivo,
            String erro) {

        public static ResultadoResponse de(ResultadoDaAvaliacao resultado) {
            return new ResultadoResponse(resultado.id(), resultado.execucaoId(), resultado.status().name(),
                    resultado.metricasPedidas(), resultado.notas(), resultado.referenciaInformada(),
                    resultado.motivo(), resultado.erro());
        }
    }
}
