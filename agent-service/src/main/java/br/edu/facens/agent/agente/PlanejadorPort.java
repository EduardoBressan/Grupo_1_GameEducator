package br.edu.facens.agent.agente;

// RF04: porta de saida para o "cerebro" do agente: decide quais ferramentas chamar e escreve a resposta.
// Dois adapters: um com LLM (chamada de ferramentas) e um deterministico, sem LLM e sem custo.
public interface PlanejadorPort {

    String planejar(String instrucaoDoSistema, String pergunta, Ferramentas ferramentas);

    String modo();
}
