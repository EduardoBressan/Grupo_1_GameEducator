package com.example.grupo_1_gameeducator.acesso.adapter.jpa;

import com.example.grupo_1_gameeducator.acesso.ProvedorDeUsuarios;
import com.example.grupo_1_gameeducator.acesso.UsuarioConta;
import org.springframework.stereotype.Component;

import java.util.Optional;

// Adapter de saida: unico ponto do modulo que conhece o Spring Data (mesmo padrao de CatalogoDeCursosJpa).
@Component
class ProvedorDeUsuariosJpa implements ProvedorDeUsuarios {

    private final UsuarioJpaRepository repositorio;

    ProvedorDeUsuariosJpa(UsuarioJpaRepository repositorio) {
        this.repositorio = repositorio;
    }

    @Override
    public Optional<UsuarioConta> buscarPorEmail(String email) {
        return repositorio.findByEmail(email)
                .map(u -> new UsuarioConta(u.getEmail(), u.getSenhaHash(), u.getPapel(), u.getAlunoId()));
    }

    @Override
    public void salvar(UsuarioConta conta) {
        repositorio.save(new UsuarioEntity(conta.email(), conta.senhaHash(), conta.papel(), conta.alunoId()));
    }
}
