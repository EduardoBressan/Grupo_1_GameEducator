package com.example.grupo_1_gameeducator.acesso.adapter.seguranca;

import com.example.grupo_1_gameeducator.acesso.CodificadorDeSenha;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Component;

// Adapter de saida: BCrypt do spring-security-crypto (so a biblioteca de hash, sem o Spring Security completo).
@Component
class CodificadorBcrypt implements CodificadorDeSenha {

    private final BCryptPasswordEncoder encoder = new BCryptPasswordEncoder();

    @Override
    public String codificar(String senha) {
        return encoder.encode(senha);
    }

    @Override
    public boolean confere(String senha, String hash) {
        return encoder.matches(senha, hash);
    }
}
