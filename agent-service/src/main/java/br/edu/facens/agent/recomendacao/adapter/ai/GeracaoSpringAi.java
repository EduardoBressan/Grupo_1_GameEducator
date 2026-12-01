package br.edu.facens.agent.recomendacao.adapter.ai;

import br.edu.facens.agent.recomendacao.AiGenerationPort;
import br.edu.facens.agent.recomendacao.GeracaoIndisponivelException;
import br.edu.facens.agent.recomendacao.PedidoDeGeracao;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

// RF03: gerador real, via Spring AI (ChatClient) chamando a OpenAI. So existe com LLM_MODE=openai.
// RNF05: o limite de tokens esta em spring.ai.openai.chat.options.max-tokens (application.yml).
// A chamada tem prazo proprio: se o provedor demorar, a recomendacao degrada para "so trechos".
@Component
@ConditionalOnProperty(name = "llm.mode", havingValue = "openai")
public class GeracaoSpringAi implements AiGenerationPort {

    private final ChatClient chat;
    private final long prazoMs;

    public GeracaoSpringAi(ChatClient.Builder construtor, @Value("${llm.timeout-ms:15000}") long prazoMs) {
        this.chat = construtor.build();
        this.prazoMs = prazoMs;
    }

    @Override
    public String gerar(PedidoDeGeracao pedido) {
        CompletableFuture<String> chamada = CompletableFuture.supplyAsync(() -> chat.prompt()
                .system(pedido.instrucaoDoSistema())
                .user(pedido.mensagemDoUsuario())
                .call()
                .content());
        try {
            String texto = chamada.get(prazoMs, TimeUnit.MILLISECONDS);
            if (texto == null || texto.isBlank()) {
                throw new GeracaoIndisponivelException("O LLM respondeu vazio.");
            }
            return texto.trim();
        } catch (TimeoutException e) {
            chamada.cancel(true);
            throw new GeracaoIndisponivelException("O LLM nao respondeu em " + prazoMs + " ms.", e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new GeracaoIndisponivelException("Chamada ao LLM interrompida.", e);
        } catch (ExecutionException e) {
            throw new GeracaoIndisponivelException("Falha ao chamar o LLM: " + e.getCause(), e);
        }
    }

    @Override
    public String modo() {
        return "openai";
    }
}
