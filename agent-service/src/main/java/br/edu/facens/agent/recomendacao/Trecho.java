package br.edu.facens.agent.recomendacao;

// RF03: pedaco de documento institucional devolvido pela busca; tambem e a FONTE citada na resposta.
public record Trecho(String documento, String titulo, String secao, String texto, double score) {
}
