package br.edu.facens.agent.agente;

import java.util.List;

// RF04: porta de saida de LEITURA no Core (ferramentas de consulta do agente).
// Leitura nao exige aprovacao, mas exige o token do usuario: o Core decide o que ele pode ver (RNF03).
public interface ConsultasNoCorePort {

    List<CursoDoCatalogo> cursos(String tokenDoUsuario);

    List<MatriculaDoAluno> matriculas(Long alunoId, String tokenDoUsuario);

    record CursoDoCatalogo(Long id, String titulo, String area) {
    }

    record MatriculaDoAluno(Long id, String cursoTitulo, String status, Double mediaFinal) {
    }
}
