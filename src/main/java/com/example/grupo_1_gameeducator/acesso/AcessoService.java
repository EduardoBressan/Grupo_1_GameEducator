package com.example.grupo_1_gameeducator.acesso;

import org.springframework.stereotype.Service;

import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

// AF (RNF03): caso de uso de acesso, package-private como ConquistasService.
// Depende so das portas; nao sabe que o hash e BCrypt nem que o token e JWT.
@Service
class AcessoService implements AcessoApi {

    // Caminhos em que o colaborador so pode ver o proprio aluno: o primeiro grupo e o id.
    private static final Pattern CAMINHO_DO_ALUNO = Pattern.compile(
            "^/api/(?:alunos/(\\d+)(?:/.*)?|matriculas/aluno/(\\d+)|v1/colaboradores/(\\d+)(?:/.*)?)$");

    private final ProvedorDeUsuarios usuarios;
    private final EmissorDeToken emissor;
    private final CodificadorDeSenha codificador;

    AcessoService(ProvedorDeUsuarios usuarios, EmissorDeToken emissor, CodificadorDeSenha codificador) {
        this.usuarios = usuarios;
        this.emissor = emissor;
        this.codificador = codificador;
    }

    @Override
    public Optional<String> entrar(String email, String senha) {
        if (email == null || senha == null) {
            return Optional.empty();
        }
        return usuarios.buscarPorEmail(email)
                .filter(conta -> codificador.confere(senha, conta.senhaHash()))
                .map(conta -> emissor.emitir(new Sessao(conta.email(), conta.papel(), conta.alunoId())));
    }

    @Override
    public Optional<Sessao> validar(String token) {
        if (token == null || token.isBlank()) {
            return Optional.empty();
        }
        return emissor.ler(token);
    }

    @Override
    public void registrar(String email, String senha, Papel papel, Long alunoId) {
        if (usuarios.buscarPorEmail(email).isPresent()) {
            return;
        }
        usuarios.salvar(new UsuarioConta(email, codificador.codificar(senha), papel, alunoId));
    }

    @Override
    public Optional<Sessao> sessaoDoEmail(String email) {
        return usuarios.buscarPorEmail(email).map(c -> new Sessao(c.email(), c.papel(), c.alunoId()));
    }

    @Override
    public boolean autorizado(Sessao sessao, String metodo, String caminho) {
        if (sessao == null) {
            return false;
        }
        if (sessao.ehAdmin()) {
            return true;
        }
        // A partir daqui e COLABORADOR.
        Matcher dono = CAMINHO_DO_ALUNO.matcher(caminho);
        if (dono.matches()) {
            String id = dono.group(1) != null ? dono.group(1) : dono.group(2) != null ? dono.group(2) : dono.group(3);
            return sessao.alunoId() != null && sessao.alunoId().toString().equals(id);
        }
        if (caminho.equals("/api/alunos") || caminho.startsWith("/api/alunos?")) {
            return false; // lista e cadastro de todos os alunos so para ADMIN
        }
        if (caminho.startsWith("/api/cursos")) {
            return "GET".equalsIgnoreCase(metodo); // colaborador consulta cursos, nao cadastra
        }
        if (caminho.startsWith("/api/v1/treinamentos")) {
            return false; // treinar o modelo de ML e acao administrativa (RF05)
        }
        if (caminho.matches("^/api/matriculas/\\d+/concluir$")) {
            return false; // concluir matricula com nota e acao administrativa
        }
        // Demais rotas autenticadas (matricular-se, classificacao propria, agente): liberadas ao colaborador.
        return true;
    }
}
