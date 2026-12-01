package br.edu.facens.agent.recomendacao.adapter.web;

public class RecomendacaoRequestDTO {

    public Long alunoId;      // opcional para COLABORADOR (usa o proprio); obrigatorio para ADMIN
    public String objetivo;   // texto livre, ex.: "quero aprender DevOps"
}
