package br.edu.facens.agent.recomendacao;

import java.util.List;

// RF03: o que o assistente sabe do colaborador. Proposital: so titulos de cursos.
// Nome e e-mail NAO entram, para nao enviar dado pessoal ao provedor de LLM (RNF03, minimizacao).
public record PerfilDoColaborador(Long alunoId, List<String> cursosConcluidos, List<String> cursosEmAndamento) {
}
