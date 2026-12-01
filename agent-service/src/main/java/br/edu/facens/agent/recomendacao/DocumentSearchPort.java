package br.edu.facens.agent.recomendacao;

import java.util.List;

// RF03/RNF04: porta de saida para a RECUPERACAO. Hoje o adapter chama o ia-service (FastAPI, TF-IDF);
// trocar por embeddings ou vector store nao mexe no caso de uso.
public interface DocumentSearchPort {

    // Lanca BuscaIndisponivelException se o servico de busca nao responder a tempo.
    List<Trecho> buscar(String consulta, int quantidade);
}
