package br.edu.facens.agent.agente;

public enum StatusDaProposta {
    AGUARDANDO_AUTORIZACAO,
    APROVADA_E_EXECUTADA,
    APROVADA_COM_FALHA,
    RECUSADA,
    EXPIRADA;

    public boolean terminal() {
        return this != AGUARDANDO_AUTORIZACAO;
    }
}
