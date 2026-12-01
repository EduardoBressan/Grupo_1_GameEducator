package com.example.grupo_1_gameeducator.acesso;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

// AF (RNF03): caso de uso de acesso testado so com fakes das portas, sem Spring, banco, BCrypt ou JWT reais
// (mesmo padrao do ConquistasServiceTest com o adapter em memoria).
class AcessoServiceTest {

    private final Map<String, UsuarioConta> contas = new HashMap<>();
    private AcessoService servico;

    @BeforeEach
    void preparar() {
        ProvedorDeUsuarios usuarios = new ProvedorDeUsuarios() {
            public Optional<UsuarioConta> buscarPorEmail(String email) {
                return Optional.ofNullable(contas.get(email));
            }

            public void salvar(UsuarioConta conta) {
                contas.put(conta.email(), conta);
            }
        };
        EmissorDeToken emissor = new EmissorDeToken() {
            public String emitir(Sessao s) {
                return "tk|" + s.email() + "|" + s.papel() + "|" + s.alunoId();
            }

            public Optional<Sessao> ler(String token) {
                if (!token.startsWith("tk|")) {
                    return Optional.empty();
                }
                String[] p = token.split("\\|");
                Long alunoId = "null".equals(p[3]) ? null : Long.valueOf(p[3]);
                return Optional.of(new Sessao(p[1], Papel.valueOf(p[2]), alunoId));
            }
        };
        CodificadorDeSenha codificador = new CodificadorDeSenha() {
            public String codificar(String senha) {
                return "hash(" + senha + ")";
            }

            public boolean confere(String senha, String hash) {
                return hash.equals("hash(" + senha + ")");
            }
        };
        servico = new AcessoService(usuarios, emissor, codificador);
        servico.registrar("ana@empresa.com", "ana123", Papel.COLABORADOR, 7L);
        servico.registrar("admin@empresa.com", "admin123", Papel.ADMIN, null);
    }

    @Test
    @DisplayName("Login com senha correta devolve token; senha errada ou e-mail inexistente nao")
    void login() {
        assertTrue(servico.entrar("ana@empresa.com", "ana123").isPresent());
        assertTrue(servico.entrar("ana@empresa.com", "errada").isEmpty());
        assertTrue(servico.entrar("ninguem@empresa.com", "x").isEmpty());
        assertTrue(servico.entrar(null, null).isEmpty());
    }

    @Test
    @DisplayName("A senha e guardada so como hash")
    void senhaNaoFicaEmTextoPuro() {
        assertEquals("hash(ana123)", contas.get("ana@empresa.com").senhaHash());
    }

    @Test
    @DisplayName("Registrar duas vezes o mesmo e-mail nao duplica nem troca a senha")
    void registrarEIdempotente() {
        servico.registrar("ana@empresa.com", "outra", Papel.ADMIN, null);
        assertEquals(Papel.COLABORADOR, contas.get("ana@empresa.com").papel());
        assertEquals("hash(ana123)", contas.get("ana@empresa.com").senhaHash());
    }

    @Test
    @DisplayName("Token invalido ou vazio nao gera sessao")
    void tokenInvalido() {
        assertTrue(servico.validar("lixo").isEmpty());
        assertTrue(servico.validar("").isEmpty());
        assertTrue(servico.validar(null).isEmpty());
    }

    @Test
    @DisplayName("Colaborador acessa so os proprios dados; outro aluno -> negado")
    void colaboradorSoVeOProprio() {
        Sessao ana = new Sessao("ana@empresa.com", Papel.COLABORADOR, 7L);

        assertTrue(servico.autorizado(ana, "GET", "/api/alunos/7"));
        assertTrue(servico.autorizado(ana, "GET", "/api/alunos/7/recomendacoes"));
        assertTrue(servico.autorizado(ana, "GET", "/api/matriculas/aluno/7"));
        assertTrue(servico.autorizado(ana, "POST", "/api/v1/colaboradores/7/classificacao"));

        assertFalse(servico.autorizado(ana, "GET", "/api/alunos/8"));
        assertFalse(servico.autorizado(ana, "GET", "/api/alunos/8/recomendacoes"));
        assertFalse(servico.autorizado(ana, "GET", "/api/matriculas/aluno/8"));
        assertFalse(servico.autorizado(ana, "POST", "/api/v1/colaboradores/8/classificacao"));
    }

    @Test
    @DisplayName("Colaborador nao lista todos os alunos, nao cadastra curso e nao conclui matricula")
    void colaboradorNaoFazAcoesAdministrativas() {
        Sessao ana = new Sessao("ana@empresa.com", Papel.COLABORADOR, 7L);

        assertFalse(servico.autorizado(ana, "GET", "/api/alunos"));
        assertFalse(servico.autorizado(ana, "POST", "/api/alunos"));
        assertTrue(servico.autorizado(ana, "GET", "/api/cursos"));
        assertFalse(servico.autorizado(ana, "POST", "/api/cursos"));
        assertFalse(servico.autorizado(ana, "PUT", "/api/matriculas/3/concluir"));
    }

    @Test
    @DisplayName("Treinar o modelo de ML (RF05) e acao de ADMIN; classificar a si mesmo e permitido")
    void treinamentoEApenasDoAdmin() {
        Sessao ana = new Sessao("ana@empresa.com", Papel.COLABORADOR, 7L);
        Sessao admin = new Sessao("admin@empresa.com", Papel.ADMIN, null);

        assertFalse(servico.autorizado(ana, "POST", "/api/v1/treinamentos"));
        assertFalse(servico.autorizado(ana, "GET", "/api/v1/treinamentos"));
        assertFalse(servico.autorizado(ana, "GET", "/api/v1/treinamentos/abc"));
        assertTrue(servico.autorizado(admin, "POST", "/api/v1/treinamentos"));
        assertTrue(servico.autorizado(ana, "POST", "/api/v1/colaboradores/7/classificacao"));
        assertFalse(servico.autorizado(ana, "POST", "/api/v1/colaboradores/8/classificacao"));
    }

    @Test
    @DisplayName("Admin acessa tudo e sessao nula nao acessa nada")
    void adminEAnonimo() {
        Sessao admin = new Sessao("admin@empresa.com", Papel.ADMIN, null);

        assertTrue(servico.autorizado(admin, "GET", "/api/alunos"));
        assertTrue(servico.autorizado(admin, "PUT", "/api/matriculas/3/concluir"));
        assertFalse(servico.autorizado(null, "GET", "/api/cursos"));
    }
}
