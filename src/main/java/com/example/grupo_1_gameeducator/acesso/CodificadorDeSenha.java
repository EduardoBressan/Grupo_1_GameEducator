package com.example.grupo_1_gameeducator.acesso;

// Porta de saida: hash e conferencia de senha. O adapter de producao usa BCrypt.
public interface CodificadorDeSenha {

    String codificar(String senha);

    boolean confere(String senha, String hash);
}
