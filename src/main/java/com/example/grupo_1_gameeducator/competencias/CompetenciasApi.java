package com.example.grupo_1_gameeducator.competencias;

// AF (RF02/RNF01): porta de entrada do modulo Competencias.
// Quem chama nunca recebe excecao por causa do ML: se o servico Python estiver fora ou lento,
// a resposta volta marcada como INDISPONIVEL, e o restante do sistema segue funcionando.
public interface CompetenciasApi {

    // Os tres ultimos parametros sao os dados informados pelo colaborador; nulos assumem o padrao.
    Classificacao classificar(Long alunoId, Integer mesesExperiencia, Integer horasEstudoSemana,
                              Boolean conheceRest, Boolean conheceBd);
}
