package br.edu.facens.agent.recomendacao.adapter.ai;

import br.edu.facens.agent.recomendacao.AiGenerationPort;
import br.edu.facens.agent.recomendacao.PedidoDeGeracao;
import br.edu.facens.agent.recomendacao.Trecho;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.util.stream.Collectors;
import java.util.stream.IntStream;

// RF03/RNF05: gerador deterministico, SEM LLM e sem custo. E o padrao (LLM_MODE=stub): o docker compose
// funciona sem chave. A resposta diz claramente que e stub; nunca finge ser texto de LLM.
@Component
@ConditionalOnProperty(name = "llm.mode", havingValue = "stub", matchIfMissing = true)
public class GeracaoStub implements AiGenerationPort {

    @Override
    public String gerar(PedidoDeGeracao pedido) {
        String itens = IntStream.range(0, pedido.contexto().size())
                .mapToObj(i -> "[" + (i + 1) + "] " + primeiraFrase(pedido.contexto().get(i)))
                .collect(Collectors.joining("\n"));
        return "[modo stub, sem LLM] Com base nos documentos institucionais:\n" + itens;
    }

    @Override
    public String modo() {
        return "stub";
    }

    private static String primeiraFrase(Trecho trecho) {
        String texto = trecho.texto().replaceAll("\\s+", " ").trim();
        int fim = texto.indexOf(". ");
        String frase = fim > 0 ? texto.substring(0, fim + 1) : texto;
        return frase.length() > 200 ? frase.substring(0, 200) + "..." : frase;
    }
}
