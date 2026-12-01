package br.edu.facens.agent.recomendacao;

import java.util.Optional;

// RF03: porta de saida para o historico do colaborador (hoje, o Core). Vazio quando nao foi possivel obter:
// a recomendacao segue sem perfil (degradacao), nunca falha por isso.
public interface PerfilPort {

    Optional<PerfilDoColaborador> perfilDe(Long alunoId, String tokenDoUsuario);
}
