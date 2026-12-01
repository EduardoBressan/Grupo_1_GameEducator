package br.edu.facens.agent.recomendacao;

import java.util.List;

// RF03: tudo que um gerador de texto precisa. O prompt e montado no dominio; os adapters so o entregam.
// 'contexto' acompanha os prompts para que um gerador sem LLM (stub) possa trabalhar com os mesmos trechos.
public record PedidoDeGeracao(String instrucaoDoSistema, String mensagemDoUsuario, List<Trecho> contexto) {
}
