# Pacote D — RF04 (agentes com autorizacao do usuario) + RNF03 (protecao de dados e acesso dos agentes)

## A regra central: o agente propoe, o usuario autoriza
```
usuario -> POST /api/v1/agente/conversas
agente  -> usa ferramentas de LEITURA (livres) e, para qualquer alteracao, cria uma PropostaDeAcao
           (status AGUARDANDO_AUTORIZACAO) e responde "acao pendente de autorizacao"
usuario -> POST /api/v1/agente/propostas/{id}/aprovar   (ou /recusar)
agente  -> SO ENTAO chama o Core, com o TOKEN DO USUARIO; o Core reavalia a permissao
```
Nenhuma ferramenta do agente altera dado. As duas acoes possiveis (`MATRICULAR_EM_CURSO`,
`SOLICITAR_TREINAMENTO_DO_MODELO`) existem apenas como proposta.

## Como o RNF03 e atendido
| Risco | Protecao |
|---|---|
| alguem usa a API sem identidade | Gateway valida o JWT na borda; Core e agent-service validam de novo (defesa em profundidade) |
| o modelo "pede" dados de outro colaborador | as ferramentas **nao tem parametro de identidade**: aluno e papel vem do token (`FerramentasDaSessao`) |
| o agente executa mais do que o usuario poderia | a execucao usa o token do usuario; o Core reavalia (403 do Core vira mensagem clara) |
| colaborador escalar privilegio | papel conferido ao propor **e** ao executar (treinamento so ADMIN) |
| aprovar a acao de outra pessoa | so o dono decide a propria proposta; para os outros a resposta e 404 (nem revela que existe) |
| clique duplo executar duas vezes | uma proposta so pode ser decidida uma vez (409 na segunda) |
| aprovacao velha ser usada depois | proposta expira em 10 minutos |
| o log virar uma base de dados pessoais | e-mail mascarado (`a**@empresa.com`) e **o conteudo da pergunta nao e registrado**, so o tamanho |
| prompt injection | instrucoes so no prompt de sistema; a pergunta entra como dado delimitado e os delimitadores sao removidos |

## Dois modos, o mesmo fluxo de autorizacao
- `LLM_MODE=stub` (padrao): `PlanejadorDeterministico` escolhe a ferramenta por palavras-chave. Sem chave, sem
  custo, sem rede — e com **exatamente** o mesmo caminho de proposta e aprovacao.
- `LLM_MODE=openai`: `PlanejadorSpringAi` usa *tool calling* do Spring AI (`@Tool`). As anotacoes ficam so no
  adapter (`FerramentasSpringAi`), que apenas delega para as ferramentas do dominio.

## Como demonstrar (video)
1. Aba "Assistente (agente)": pedir "quero me matricular no curso 2" → aparece o cartao de autorizacao;
   mostrar que a matricula **nao existe ainda**; clicar em Autorizar; mostrar a matricula criada.
2. Recusar uma proposta e mostrar que nada acontece.
3. Como admin, abrir "Auditoria do agente": e-mails mascarados, acoes negadas marcadas com `permitido=NAO`.
4. `powershell -ExecutionPolicy Bypass -File scripts\teste-rnf03.ps1` (ou `bash scripts/teste-rnf03.sh`):
   roda os 9 passos, incluindo o Bruno tentando aprovar a proposta da Ana.

## Testes
- `AgenteServiceTest` (14 casos): propor nao executa; aprovar executa com o token do usuario; recusar;
  dupla aprovacao; proposta de outro; expiracao; treinamento so admin; falha do Core; planejador fora do ar;
  auditoria mascarada e so para admin; validacao da pergunta.
- `MascaraTest`, `PlanejadorDeterministicoTest` (7 casos, inclui tentativa de injecao),
  `RepositorioEAuditoriaTest`, `CoreHttpTest` (servidor falso: token enviado, corpo, 403, fora do ar),
  `FronteiraAgenteTest` (nucleo sem Spring AI/HTTP; ferramentas sem identidade; `@Tool` so no adapter).

## Limitacoes (declarar no video)
- Propostas e auditoria ficam **em memoria**: reiniciar o agent-service perde as pendentes (valem 10 min e nao
  executaram nada) e esvazia a tela de auditoria. O log da aplicacao (`docker compose logs agent-service`) persiste.
- O Core nao confere se o `alunoId` enviado em `POST /api/matriculas` e o do token; quem garante isso hoje e o
  agente (que o preenche a partir do token). Fechar essa brecha no Core e trabalho futuro.
- Sem limite de uso por usuario (rate limiting) no agente: ficaria no Gateway e exige Redis.
- O agente nao apaga nem corrige dados; so matricula e solicita treinamento.
