package br.edu.facens.agent.agente.adapter.ai;

import br.edu.facens.agent.agente.Ferramentas;
import br.edu.facens.agent.agente.PlanejadorPort;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnExpression;
import org.springframework.stereotype.Component;

import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

// RF04: o agente de verdade. O modelo decide quais ferramentas chamar (tool calling do Spring AI).
// So existe com LLM_MODE=openai, a menos que AGENTE_PLANEJADOR=deterministico force o planejador sem LLM
// (ex.: o provedor nao aceita tool calling; o resto do sistema continua usando o LLM).
@Component
@ConditionalOnExpression("'${llm.mode:stub}' == 'openai' and '${agente.planejador:llm}' != 'deterministico'")
public class PlanejadorSpringAi implements PlanejadorPort {

    private final ChatClient chat;
    private final long prazoMs;

    public PlanejadorSpringAi(ChatClient.Builder construtor, @Value("${llm.timeout-ms:20000}") long prazoMs) {
        this.chat = construtor.build();
        this.prazoMs = prazoMs;
    }

    @Override
    public String planejar(String instrucaoDoSistema, String pergunta, Ferramentas ferramentas) {
        CompletableFuture<String> chamada = CompletableFuture.supplyAsync(() -> chat.prompt()
                .system(instrucaoDoSistema)
                .user(pergunta)
                .tools(new FerramentasSpringAi(ferramentas))
                .call()
                .content());
        try {
            String texto = chamada.get(prazoMs, TimeUnit.MILLISECONDS);
            return texto == null || texto.isBlank() ? "Nao consegui formular uma resposta." : texto.trim();
        } catch (TimeoutException e) {
            chamada.cancel(true);
            throw new IllegalStateException("O modelo nao respondeu em " + prazoMs + " ms.", e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Chamada ao modelo interrompida.", e);
        } catch (Exception e) {
            throw new IllegalStateException("Falha ao chamar o modelo: " + e.getMessage(), e);
        }
    }

    @Override
    public String modo() {
        return "openai";
    }
}
