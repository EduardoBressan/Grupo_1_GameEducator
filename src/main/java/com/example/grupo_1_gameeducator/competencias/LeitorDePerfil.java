package com.example.grupo_1_gameeducator.competencias;

import java.util.Optional;

// AF (RF02): porta de saida para ler o historico do colaborador. O modulo nao conhece JPA.
public interface LeitorDePerfil {

    // Vazio quando o colaborador nao existe.
    Optional<PerfilDeCompetencia> perfilDe(Long alunoId);
}
