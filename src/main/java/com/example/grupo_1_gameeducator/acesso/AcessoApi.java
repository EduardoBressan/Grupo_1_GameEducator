package com.example.grupo_1_gameeducator.acesso;

import java.util.Optional;

// AF (RNF03): porta de entrada publica do modulo de acesso (mesmo padrao de ConquistasApi).
public interface AcessoApi {

    // Devolve o token quando e-mail e senha conferem; vazio caso contrario.
    Optional<String> entrar(String email, String senha);

    Optional<Sessao> validar(String token);

    // Cadastro idempotente de conta (usado pela carga de dados de exemplo).
    void registrar(String email, String senha, Papel papel, Long alunoId);

    // Regra de autorizacao por metodo e caminho. ADMIN acessa tudo; COLABORADOR so o que e dele.
    boolean autorizado(Sessao sessao, String metodo, String caminho);

    // Dados da propria sessao, para o front saber quem esta logado.
    Optional<Sessao> sessaoDoEmail(String email);
}
