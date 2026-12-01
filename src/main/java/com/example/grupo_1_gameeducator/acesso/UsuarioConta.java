package com.example.grupo_1_gameeducator.acesso;

// AF (RNF03): conta de acesso. A senha nunca e guardada em texto, so o hash BCrypt.
public record UsuarioConta(String email, String senhaHash, Papel papel, Long alunoId) {
}
