package com.example.grupo_1_gameeducator.acesso;

import java.util.Optional;

// Porta de saida: gera e le o token de sessao. O adapter de producao usa JWT (HS256).
public interface EmissorDeToken {

    String emitir(Sessao sessao);

    Optional<Sessao> ler(String token);
}
