package com.example.grupo_1_gameeducator.acesso.adapter.jpa;

import com.example.grupo_1_gameeducator.acesso.Papel;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

// AF (RNF03): tabela de contas. Fica no adapter: o nucleo do modulo nao conhece JPA.
@Entity
@Table(name = "usuarios")
class UsuarioEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true)
    private String email;

    @Column(nullable = false)
    private String senhaHash;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private Papel papel;

    @Column
    private Long alunoId;

    // So o JPA usa.
    protected UsuarioEntity() {
    }

    UsuarioEntity(String email, String senhaHash, Papel papel, Long alunoId) {
        this.email = email;
        this.senhaHash = senhaHash;
        this.papel = papel;
        this.alunoId = alunoId;
    }

    String getEmail() {
        return email;
    }

    String getSenhaHash() {
        return senhaHash;
    }

    Papel getPapel() {
        return papel;
    }

    Long getAlunoId() {
        return alunoId;
    }
}
