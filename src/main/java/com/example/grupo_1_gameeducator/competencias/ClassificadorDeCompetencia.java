package com.example.grupo_1_gameeducator.competencias;

// AF (RF02): porta de saida para o modelo de ML. Hoje quem implementa e o adapter HTTP para o ia-service (FastAPI).
// Se o modelo nao responder, o adapter lanca ClassificadorIndisponivelException.
public interface ClassificadorDeCompetencia {

    ResultadoMl classificar(PerfilDeCompetencia perfil);
}
