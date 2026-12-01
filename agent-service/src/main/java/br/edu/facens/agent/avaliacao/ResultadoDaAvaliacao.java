package br.edu.facens.agent.avaliacao;

import java.util.List;
import java.util.Map;

// Resultado devolvido pelo avaliador. notas vem vazio enquanto executa e quando falha:
// metrica sem nota numerica nunca vira zero (nao se inventa resultado).
public record ResultadoDaAvaliacao(
        String id,
        String execucaoId,
        Status status,
        List<String> metricasPedidas,
        Map<String, Double> notas,
        boolean referenciaInformada,
        String motivo,
        String erro) {

    public enum Status {
        EXECUTANDO,
        CONCLUIDA,
        FALHOU,
        DESCONHECIDO;

        public static Status de(String texto) {
            if (texto == null) {
                return DESCONHECIDO;
            }
            return switch (texto.trim().toLowerCase(java.util.Locale.ROOT)) {
                case "executando" -> EXECUTANDO;
                case "concluida" -> CONCLUIDA;
                case "falhou" -> FALHOU;
                default -> DESCONHECIDO;
            };
        }
    }

    public ResultadoDaAvaliacao {
        metricasPedidas = metricasPedidas == null ? List.of() : List.copyOf(metricasPedidas);
        notas = notas == null ? Map.of() : Map.copyOf(notas);
    }

    // SEM_CHAVE: a OPENAI_API_KEY nao esta configurada. O front usa isso para orientar em vez de so dizer "falhou".
    public boolean faltaChave() {
        return "SEM_CHAVE".equals(motivo);
    }
}
