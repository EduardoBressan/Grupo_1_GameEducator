package com.example.grupo_1_gameeducator.acesso;

// AF (RNF03): quem esta fazendo a requisicao. alunoId e nulo para o ADMIN.
public record Sessao(String email, Papel papel, Long alunoId) {

    public boolean ehAdmin() {
        return papel == Papel.ADMIN;
    }
}
