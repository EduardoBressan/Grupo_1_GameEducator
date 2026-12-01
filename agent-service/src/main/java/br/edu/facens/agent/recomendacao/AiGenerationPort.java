package br.edu.facens.agent.recomendacao;

// RF03/RNF04: porta de saida para a GERACAO de texto.
// Trocar de provedor (ou de modelo) e trocar o adapter; o caso de uso nao muda. De proposito, nada aqui
// (nem nos comentarios) nomeia um provedor: quem nomeia e o adapter, e o teste de fronteira garante isso.
public interface AiGenerationPort {

    // Lanca GeracaoIndisponivelException se o provedor falhar ou estourar o tempo.
    String gerar(PedidoDeGeracao pedido);

    // Identifica o gerador em uso (ex.: sem LLM ou via provedor externo). Vai na resposta para ninguem
    // confundir texto de teste com texto gerado por LLM.
    String modo();
}
