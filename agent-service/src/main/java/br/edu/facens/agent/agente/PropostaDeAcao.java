package br.edu.facens.agent.agente;

import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;

// RF04: uma acao que o agente QUER executar e que so acontece depois do "sim" do usuario.
// O agente nunca executa direto: ele cria a proposta, o usuario aprova, e so entao o Core e chamado.
public class PropostaDeAcao {

    public static final Duration VALIDADE = Duration.ofMinutes(10);

    private final String id;
    private final String emailDoUsuario;
    private final Long alunoId;
    private final TipoDeAcao tipo;
    private final Map<String, Object> parametros;
    private final String descricao;
    private final Instant criadaEm;

    private StatusDaProposta status = StatusDaProposta.AGUARDANDO_AUTORIZACAO;
    private String resultado;

    public PropostaDeAcao(String emailDoUsuario, Long alunoId, TipoDeAcao tipo,
                          Map<String, Object> parametros, String descricao, Instant criadaEm) {
        this.id = UUID.randomUUID().toString();
        this.emailDoUsuario = emailDoUsuario;
        this.alunoId = alunoId;
        this.tipo = tipo;
        this.parametros = Map.copyOf(parametros);
        this.descricao = descricao;
        this.criadaEm = criadaEm;
    }

    public boolean expirada(Instant agora) {
        return criadaEm.plus(VALIDADE).isBefore(agora);
    }

    // Uma proposta so pode ser decidida uma vez: evita dupla execucao por clique repetido.
    public void marcar(StatusDaProposta novo, String resultado) {
        if (status.terminal()) {
            throw new PropostaJaDecididaException(id, status);
        }
        this.status = novo;
        this.resultado = resultado;
    }

    public String getId() {
        return id;
    }

    public String getEmailDoUsuario() {
        return emailDoUsuario;
    }

    public Long getAlunoId() {
        return alunoId;
    }

    public TipoDeAcao getTipo() {
        return tipo;
    }

    public Map<String, Object> getParametros() {
        return parametros;
    }

    public String getDescricao() {
        return descricao;
    }

    public Instant getCriadaEm() {
        return criadaEm;
    }

    public StatusDaProposta getStatus() {
        return status;
    }

    public String getResultado() {
        return resultado;
    }
}
