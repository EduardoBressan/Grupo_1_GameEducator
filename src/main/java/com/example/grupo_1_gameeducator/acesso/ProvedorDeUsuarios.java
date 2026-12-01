package com.example.grupo_1_gameeducator.acesso;

import java.util.Optional;

// Porta de saida: de onde vem as contas. O adapter de producao usa JPA.
public interface ProvedorDeUsuarios {

    Optional<UsuarioConta> buscarPorEmail(String email);

    void salvar(UsuarioConta conta);
}
