# GameEducator — Educação Continuada Gamificada

Projeto da AC1 de DevOps e QA. Aplicação Spring Boot para gestão de alunos, cursos e matrículas, com a regra de negócio de **cursos adicionais por desempenho** construída via TDD (RED/GREEN/BLUE) no pacote `domain`.

## Grupo 1

| Integrante | E-mail / GitHub |
|---|---|
| Luiza Bottesi | luizabottesi3@gmail.com |
| Eduardo Bressan Paixão | eduardopaixao160@gmail.com |
| João | joaoguifl350@gmail.com |
| Felipe Rondello A. Lopes | ferondellodev@gmail.com |

---

# Avaliação Final (AF) — DevOps e QA

> Esta seção é a entrega da **AF**. O conteúdo da AC1 (TDD/BDD) e do exercício B1 (Architecture Lab) continua mais abaixo, sem alterações.

## Como rodar (um comando)

```powershell
copy .env.example .env     # Linux/macOS: cp .env.example .env
docker compose up --build
```

| O que | Onde |
|---|---|
| Front-end (todas as telas) | http://localhost:3000 |
| API + Swagger (pelo Gateway) | http://localhost:8080/swagger-ui.html |
| Painel das filas (RabbitMQ) | http://localhost:15672 — `guest` / `guest` |

Usuários de exemplo (criados automaticamente):

| E-mail | Senha | Papel |
|---|---|---|
| `admin@empresa.com` | `admin123` | ADMIN |
| `ana@empresa.com` | `ana123` | COLABORADOR (tem histórico) |
| `bruno@empresa.com` | `bruno123` | COLABORADOR |
| `carla@empresa.com` | `carla123` | COLABORADOR |

**Sem chave de API o sistema sobe e funciona por completo**, em modo `stub`: o fluxo de RAG e de agentes é o mesmo, com texto determinístico em vez de LLM. Para usar LLM de verdade, preencha `OPENAI_API_KEY` e troque `LLM_MODE=openai` no `.env` e rode `docker compose up -d`. Serve a chave da OpenAI ou do **Gemini** (camada gratuita do Google AI Studio): o Gemini é acessado pelo endpoint compatível com a API da OpenAI, então basta preencher também `OPENAI_BASE_URL`, `OPENAI_COMPLETIONS_PATH` e os modelos, como mostra o fim do `.env.example`. O `.env` **não é versionado** (está no `.gitignore`).

## Problema

A empresa precisa capacitar colaboradores em escala. Hoje o RH não sabe em que nível cada pessoa está, monta trilhas no "achismo", e cada pedido de orientação depende de alguém do RH responder. A AF estende o GameEducator com: classificação de nível por aprendizado de máquina, recomendação de trilha fundamentada nos documentos oficiais da empresa (RAG) e um assistente que executa ações **somente** com autorização explícita de quem pediu. Como todas essas respostas são geradas por IA, a AF também mede **a qualidade delas**, com RAGAS, em vez de confiar que "pareceu bom".

### Requisitos funcionais

| ID | Requisito | Onde ficou |
|---|---|---|
| RF01 | Cadastro de colaboradores e cursos | Core (vem da AC1), agora protegido por login e papéis |
| RF02 | Classificar o nível de competência do colaborador por ML | `ia-service` (scikit-learn) + módulo `competencias` no Core |
| RF03 | Recomendar trilha com base nos documentos institucionais (RAG) | `ia-service` (busca) + `agent-service` (geração com Spring AI) |
| RF04 | Assistente com agentes que agem **com autorização do usuário** | `agent-service`, módulo `agente` |
| RF05 | Acompanhar os pedidos de treinamento do modelo | Core, módulo `treinamento` + `ml-worker` |
| RF06 | Avaliar a qualidade das respostas do RAG (RAGAS) | `avaliacao-service` (FastAPI + RAGAS) + `agent-service`, módulo `avaliacao` |

### Requisitos não funcionais

| ID | Requisito | Como foi atendido | Como provar |
|---|---|---|---|
| RNF01 | 300 usuários simultâneos com p95 ≤ 2 s | timeout de 1,5 s na chamada ao ML, inferência em memória, 2 workers no `ia-service`, resposta degradada em vez de espera | `docker compose --profile loadtest run --rm k6` |
| RNF02 | Aceitar pedidos de treinamento mesmo com o ML fora do ar | grava antes de publicar, fila durável, reenvio automático, DLQ | `scripts/teste-rnf02.ps1` |
| RNF03 | Proteção de dados e controle de acesso dos agentes | JWT no Gateway e nos serviços, regra de dono, proposta + autorização, auditoria mascarada | `scripts/teste-rnf03.ps1` |
| RNF04 | Componentes de IA evoluem de forma independente | serviços separados, portas e adapters trocáveis, Core sem nenhuma dependência de IA | `scripts/teste-rnf04.ps1` |
| RNF05 | Custo baixo de operação | modo `stub` sem LLM, `max-tokens` limitado, cache de 5 min, ML local (TF-IDF e regressão logística), limite de memória por container; a avaliação RAGAS é **sob demanda**, nunca automática | `docker stats` + `.env` |

### Divisão por integrante (2 requisitos cada)

| Integrante | Requisitos | Branch |
|---|---|---|
| **Luiza Bottesi** *(tech lead)* | Fundação (compose, Gateway, login/JWT, front, esqueletos) + **RF05 e RNF02** + **RF06** | `feature/af-fundacao`, `feature/af-b-treinamento-async`, `feature/af-f-ragas` |
| **Eduardo Bressan Paixão** | **RF02 e RNF01** | `feature/af-a-ml-classificacao` |
| **Felipe Rondello A. Lopes** | **RF03 e RNF04** | `feature/af-c-rag-evolucao` |
| **João Guilherme Borges** | **RF04 e RNF03** | `feature/af-d-agente-seguranca` |

> RF01 vem da AC1 (não é inédito) e RNF05 é transversal: os dois foram tratados como requisitos de todo o grupo, por isso cada integrante assina 2 requisitos inéditos.
>
> O **RF06 (RAGAS)** é o requisito de qualidade pedido pela professora. Ele mede o RAG do RF03, mas vive em um serviço próprio e é apresentado pela tech lead, para não desequilibrar a divisão de 2 requisitos por integrante.

## C4

Os quatro diagramas também estão em [`docs/arquitetura/af/`](docs/arquitetura/af/) como arquivos `.mmd`.

### Nível 1 — Contexto

```mermaid
%% AF - C4 Nivel 1: Contexto
flowchart TB
    colaborador(["Colaborador<br/><i>pessoa</i><br/>faz cursos e pede recomendacoes"])
    admin(["Administrador de RH<br/><i>pessoa</i><br/>gerencia cursos, conclui matriculas<br/>e dispara o treinamento do modelo"])

    subgraph plataforma["GameEducator - plataforma de educacao continuada corporativa"]
        sistema["GameEducator<br/><i>sistema de software</i><br/>cadastro, gamificacao, classificacao de<br/>competencia por ML, recomendacao com RAG,<br/>assistente com agentes e avaliacao da<br/>qualidade das respostas (RAGAS)"]
    end

    llm["Provedor de LLM<br/><i>sistema externo</i><br/>gera texto para recomendacoes e conversas,<br/>e faz o papel de juiz nas metricas do RAGAS"]

    colaborador -->|"usa pelo navegador (HTTPS)"| sistema
    admin -->|"usa pelo navegador (HTTPS)"| sistema
    sistema -->|"envia prompt e recebe texto<br/>(HTTPS, opcional: so com LLM_MODE=openai)"| llm

    classDef pessoa fill:#0d9488,stroke:#0f766e,color:#fff
    classDef interno fill:#2563eb,stroke:#1e40af,color:#fff
    classDef externo fill:#64748b,stroke:#475569,color:#fff
    class colaborador,admin pessoa
    class sistema interno
    class llm externo
```

### Nível 2 — Container

```mermaid
%% AF - C4 Nivel 2: Container
flowchart TB
    colaborador(["Colaborador / Administrador<br/><i>pessoa</i>"])

    subgraph sistema["GameEducator (docker compose)"]
        front["Front-end<br/><i>container: nginx + Vue 3</i><br/>telas de cadastro, classificacao, treinamento,<br/>recomendacao, assistente e qualidade do RAG<br/>porta 3000"]
        gateway["API Gateway<br/><i>container: Spring Cloud Gateway</i><br/>unica entrada, valida JWT,<br/>roteia e propaga correlation-id<br/>porta 8080"]
        core["Core<br/><i>container: Spring Boot 3.5 / Java 21</i><br/>monolito modular hexagonal:<br/>cadastro, conquistas, acesso,<br/>competencias, treinamento<br/>porta 8081"]
        agente["agent-service<br/><i>container: Spring Boot + Spring AI</i><br/>IA generativa: recomendacao com RAG<br/>e agentes com aprovacao<br/>porta 8083"]
        ia["ia-service<br/><i>container: Python + FastAPI</i><br/>classificacao por ML (scikit-learn)<br/>e busca nos documentos (RAG)<br/>porta 8000"]
        avaliacao["avaliacao-service<br/><i>container: Python + FastAPI + RAGAS</i><br/>mede a qualidade das respostas do RAG:<br/>fidelidade, relevancia, precisao e recall<br/>porta 8000 (rede interna)"]
        worker["ml-worker<br/><i>container: Python + pika</i><br/>treina o modelo fora da requisicao<br/>(mesma imagem do ia-service)"]
        fila[("RabbitMQ<br/><i>container: broker 3.13</i><br/>ml.training.requests + DLQ<br/>ml.training.results")]
        banco[("PostgreSQL 16<br/><i>container: banco</i><br/>alunos, cursos, matriculas,<br/>usuarios, solicitacoes de treinamento")]
        modelos[("Volume ml_models<br/><i>armazenamento</i><br/>modelo treinado (.joblib)")]
        experimentos[("Volume avaliacao_dados<br/><i>armazenamento</i><br/>resultado das avaliacoes (JSON)")]
    end

    llm["Provedor de LLM<br/><i>sistema externo</i>"]

    colaborador -->|"HTTPS"| front
    front -->|"JSON/HTTP (proxy nginx)"| gateway
    gateway -->|"JSON/HTTP<br/>/api/**"| core
    gateway -->|"JSON/HTTP<br/>/api/v1/recomendacoes, /api/v1/agente, /api/v1/avaliacoes"| agente
    core -->|"JPA/JDBC"| banco
    core -->|"JSON/HTTP, timeout 1,5 s<br/>POST /classificar"| ia
    core -->|"AMQP: publica pedido<br/>consome resultado"| fila
    worker -->|"AMQP: consome pedido<br/>publica resultado"| fila
    worker -->|"grava o modelo"| modelos
    ia -->|"le o modelo"| modelos
    agente -->|"JSON/HTTP<br/>GET /rag/search"| ia
    agente -->|"JSON/HTTP com o token do usuario<br/>consulta e executa acoes aprovadas"| core
    agente -->|"JSON/HTTP, assincrono<br/>POST /experiments/run, GET /experiments/{id}"| avaliacao
    avaliacao -->|"grava o resultado"| experimentos
    agente -->|"HTTPS (so com LLM_MODE=openai)"| llm
    avaliacao -->|"HTTPS: LLM juiz do RAGAS<br/>(so com OPENAI_API_KEY)"| llm

    classDef pessoa fill:#0d9488,stroke:#0f766e,color:#fff
    classDef cont fill:#2563eb,stroke:#1e40af,color:#fff
    classDef infra fill:#7c3aed,stroke:#5b21b6,color:#fff
    classDef externo fill:#64748b,stroke:#475569,color:#fff
    class colaborador pessoa
    class front,gateway,core,agente,ia,avaliacao,worker cont
    class fila,banco,modelos,experimentos infra
    class llm externo
```

### Nível 3 — Componentes do Core

```mermaid
%% AF - C4 Nivel 3: Componentes do Core (monolito modular hexagonal)
flowchart TB
    gateway["API Gateway<br/><i>container</i>"]

    subgraph core["Core - Spring Boot (porta 8081)"]
        subgraph web["Camada web (adapters de entrada)"]
            ctrlCadastro["AlunoRestController<br/>CursoRestController<br/>MatriculaRestController<br/><i>RF01</i>"]
            ctrlAuth["AuthRestController + JwtFiltro<br/><i>RNF03</i>"]
            ctrlComp["CompetenciaRestController<br/><i>RF02</i>"]
            ctrlTrein["TreinamentoRestController<br/><i>RF05</i>"]
        end

        subgraph modAcesso["Modulo acesso (hexagonal)"]
            acessoApi["AcessoApi (porta de entrada)<br/>AcessoService (interno)"]
            acessoPortas["Portas de saida:<br/>ProvedorDeUsuarios, EmissorDeToken,<br/>CodificadorDeSenha"]
        end

        subgraph modComp["Modulo competencias (hexagonal)"]
            compApi["CompetenciasApi (porta de entrada)<br/>CompetenciasService (interno)"]
            compPortas["Portas de saida:<br/>ClassificadorDeCompetencia, LeitorDePerfil"]
        end

        subgraph modTrein["Modulo treinamento (hexagonal)"]
            treinApi["TreinamentoApi (porta de entrada)<br/>TreinamentoService (interno)"]
            treinPortas["Portas de saida:<br/>PublicadorDePedidos, RepositorioDeSolicitacoes"]
        end

        subgraph modConq["Modulos da AC1/B1"]
            conquistas["ConquistasApi + ConquistasService<br/>RecomendacoesApi (regras)<br/>domain (TDD): PlataformaEnsino, Aluno, Matricula"]
        end

        subgraph adapters["Adapters de saida"]
            jpa["Spring Data JPA<br/>(usuarios, alunos, cursos,<br/>matriculas, solicitacoes)"]
            http["RestClient<br/>(ia-service)"]
            amqp["RabbitTemplate + @RabbitListener<br/>(filas de treinamento)"]
        end
    end

    banco[("PostgreSQL")]
    ia["ia-service"]
    fila[("RabbitMQ")]

    gateway --> ctrlCadastro & ctrlAuth & ctrlComp & ctrlTrein
    ctrlAuth --> acessoApi
    ctrlComp --> compApi
    ctrlTrein --> treinApi
    ctrlCadastro --> conquistas
    acessoApi --- acessoPortas
    compApi --- compPortas
    treinApi --- treinPortas
    acessoPortas --> jpa
    compPortas --> jpa
    compPortas --> http
    treinPortas --> jpa
    treinPortas --> amqp
    conquistas --> jpa
    jpa --> banco
    http -->|"POST /classificar"| ia
    amqp <-->|"AMQP"| fila

    classDef cont fill:#2563eb,stroke:#1e40af,color:#fff
    classDef comp fill:#e9f0fe,stroke:#2563eb,color:#0b1220
    classDef infra fill:#7c3aed,stroke:#5b21b6,color:#fff
    class gateway,ia cont
    class banco,fila infra
    class ctrlCadastro,ctrlAuth,ctrlComp,ctrlTrein,acessoApi,acessoPortas,compApi,compPortas,treinApi,treinPortas,conquistas,jpa,http,amqp comp
```

### Nível 3 — Componentes dos serviços de IA

```mermaid
%% AF - C4 Nivel 3: Componentes dos servicos de IA
flowchart TB
    gateway["API Gateway"]
    core["Core"]

    subgraph agent["agent-service - Spring Boot + Spring AI (porta 8083)"]
        seg["JwtFiltro + JwtVerificador<br/><i>RNF03</i>"]
        subgraph modRec["Modulo recomendacao (hexagonal)"]
            recApi["RecomendacaoApi / RecomendacaoService<br/>PromptRecomendacao, CacheDeRecomendacoes"]
            recPortas["Portas: DocumentSearchPort,<br/>AiGenerationPort, PerfilPort"]
            recAdapt["Adapters: DocumentSearchHttp,<br/>GeracaoStub | GeracaoSpringAi, PerfilCoreHttp"]
        end
        subgraph modAval["Modulo avaliacao (hexagonal)"]
            avApi["AvaliacaoApi / AvaliacaoService<br/>ExecucaoRag, ResultadoDaAvaliacao<br/><i>RF06</i>"]
            avPortas["Portas: RegistroDeExecucoes,<br/>AvaliadorRagPort"]
            avAdapt["Adapters: AvaliadorRagHttp,<br/>RegistroDeExecucoesEmMemoria"]
        end
        subgraph modAg["Modulo agente (hexagonal)"]
            agApi["AgenteApi / AgenteService<br/>PropostaDeAcao, Mascara, PromptAgente"]
            agPortas["Portas: Ferramentas, PlanejadorPort,<br/>ConsultasNoCorePort, AcoesNoCorePort,<br/>RepositorioDePropostas, AuditoriaPort"]
            agAdapt["Adapters: FerramentasSpringAi (@Tool),<br/>PlanejadorDeterministico | PlanejadorSpringAi,<br/>CoreHttp, repositorio e auditoria em memoria"]
        end
    end

    subgraph iasvc["ia-service - FastAPI (porta 8000)"]
        rotaClass["/classificar e /modelo<br/>classificacao/{router, modelo, treino, dataset}<br/><i>RF02</i>"]
        rotaRag["/rag/search e /rag/documentos<br/>rag/corpus (TF-IDF)<br/><i>RF03</i>"]
        rotaRec["/recomendacoes/{id}<br/>regras (Desafio 3 do B1)"]
        docs[("data/docs/*.md<br/>documentos institucionais")]
        modelo[("volume ml_models<br/>competencia.joblib")]
    end

    subgraph avalsvc["avaliacao-service - FastAPI + RAGAS (porta 8000, rede interna)"]
        rotaExp["/experiments/run e /experiments/{id}<br/>app/main.py<br/><i>RF06</i>"]
        runner["app/ragas_runner.py<br/>faithfulness, answer_relevancy,<br/>context_precision, context_recall"]
        expDados[("volume avaliacao_dados<br/>um JSON por avaliacao")]
    end

    worker["ml-worker<br/>app/worker.py<br/><i>RF05/RNF02</i>"]
    fila[("RabbitMQ")]
    llm["Provedor de LLM"]

    gateway --> seg --> recApi & agApi & avApi
    recApi --- recPortas --- recAdapt
    agApi --- agPortas --- agAdapt
    avApi --- avPortas --- avAdapt
    recApi -->|"registra a evidencia da execucao"| avPortas
    recAdapt -->|"GET /rag/search"| rotaRag
    recAdapt -->|"GET /api/matriculas/aluno/{id}<br/>com o token do usuario"| core
    recAdapt -.->|"so com LLM_MODE=openai"| llm
    agAdapt -->|"consulta e executa acoes aprovadas<br/>com o token do usuario"| core
    agAdapt -.->|"tool calling, so com LLM_MODE=openai"| llm
    avAdapt -->|"POST /experiments/run<br/>GET /experiments/{id}"| rotaExp
    rotaExp --> runner --> expDados
    runner -.->|"LLM juiz, so com OPENAI_API_KEY"| llm
    core -->|"POST /classificar"| rotaClass
    rotaRag --> docs
    rotaClass --> modelo
    worker --> modelo
    worker <-->|"AMQP"| fila

    classDef cont fill:#2563eb,stroke:#1e40af,color:#fff
    classDef comp fill:#e3f5f2,stroke:#0d9488,color:#0b1220
    classDef infra fill:#7c3aed,stroke:#5b21b6,color:#fff
    classDef externo fill:#64748b,stroke:#475569,color:#fff
    class gateway,core,worker cont
    class fila,docs,modelo,expDados infra
    class llm externo
    class seg,recApi,recPortas,recAdapt,agApi,agPortas,agAdapt,avApi,avPortas,avAdapt,rotaClass,rotaRag,rotaRec,rotaExp,runner comp
```

### Nível 4 — Implantação

```mermaid
%% AF - C4 Nivel 4: Implantacao (docker compose)
flowchart TB
    navegador["Navegador do usuario<br/><i>dispositivo</i>"]

    subgraph maquina["Maquina do avaliador - Docker Engine"]
        subgraph rede["Rede app_net (bridge)"]
            cFront["gameeducator-frontend<br/>nginx:1.27-alpine<br/>publica 3000 -> 80<br/>limite 64 MB"]
            cGw["gameeducator-gateway<br/>JRE 21 (Spring Cloud Gateway)<br/>publica 8080<br/>limite 384 MB"]
            cCore["gameeducator-core<br/>JRE 21 (Spring Boot)<br/>interno 8081<br/>limite 640 MB"]
            cAgent["gameeducator-agent<br/>JRE 21 (Spring AI)<br/>interno 8083<br/>limite 512 MB"]
            cIa["gameeducator-ia<br/>python:3.12-slim (uvicorn, 2 workers)<br/>interno 8000<br/>limite 512 MB"]
            cAval["gameeducator-avaliacao<br/>python:3.12-slim (FastAPI + RAGAS)<br/>interno 8000<br/>limite 768 MB"]
            cWorker["gameeducator-ml-worker<br/>mesma imagem do ia-service<br/>comando: python -m app.worker<br/>limite 384 MB"]
            cRabbit["gameeducator-rabbitmq<br/>rabbitmq:3.13-management<br/>publica 15672 (painel)<br/>limite 384 MB"]
            cPg["gameeducator-postgres<br/>postgres:16<br/>interno 5432<br/>limite 384 MB"]
            vPg[("volume postgres_data")]
            vMl[("volume ml_models")]
            vAval[("volume avaliacao_dados")]
        end
        env["arquivo .env (nao versionado)<br/>LLM_MODE, OPENAI_API_KEY, JWT_SECRET,<br/>LLM_MAX_TOKENS, RAGAS_JUDGE_MODEL"]
        perfis["perfis opcionais:<br/>--profile tools -> pgadmin (5050)<br/>--profile loadtest -> k6 (RNF01)"]
    end

    llm["API do provedor de LLM<br/><i>internet</i>"]

    navegador -->|"http://localhost:3000"| cFront
    navegador -->|"http://localhost:8080 (API e Swagger)"| cGw
    navegador -->|"http://localhost:15672 (painel das filas)"| cRabbit
    cFront --> cGw
    cGw --> cCore & cAgent
    cCore --> cPg & cIa & cRabbit
    cAgent --> cIa & cCore & cAval
    cWorker --> cRabbit
    cPg --- vPg
    cIa --- vMl
    cAval --- vAval
    cWorker --- vMl
    env -.->|"variaveis de ambiente"| cAgent
    env -.-> cGw
    env -.-> cCore
    env -.-> cAval
    cAgent -.->|"HTTPS, so com LLM_MODE=openai"| llm
    cAval -.->|"HTTPS: LLM juiz do RAGAS,<br/>so com OPENAI_API_KEY"| llm

    classDef disp fill:#0d9488,stroke:#0f766e,color:#fff
    classDef cont fill:#2563eb,stroke:#1e40af,color:#fff
    classDef infra fill:#7c3aed,stroke:#5b21b6,color:#fff
    classDef externo fill:#64748b,stroke:#475569,color:#fff
    classDef nota fill:#fdf1de,stroke:#d97706,color:#0b1220
    class navegador disp
    class cFront,cGw,cCore,cAgent,cIa,cAval,cWorker cont
    class cRabbit,cPg,vPg,vMl,vAval infra
    class llm externo
    class env,perfis nota
```

## Serviços, módulos e por que essa divisão

| Serviço | Stack | Responsabilidade | Por que é um serviço separado |
|---|---|---|---|
| `gateway` | Spring Cloud Gateway | única porta de entrada, valida o JWT, roteia, gera `X-Correlation-Id` | o cliente não precisa saber quantos serviços existem; a autenticação é verificada antes de qualquer serviço |
| `core` | Spring Boot 3.5, Java 21 | cadastro, gamificação, acesso, competências, treinamento | é o monólito modular decidido no B1 (ADR-001): continua um único deploy e um único banco |
| `agent-service` | Spring Boot 3.4 + Spring AI 1.0.3 | IA generativa: RAG e agentes | ciclo de vida e dependências próprias (SDK de LLM); reiniciar ou trocar de modelo não pode afetar o cadastro (RNF04) |
| `ia-service` | Python 3.12 + FastAPI | ML (classificação) e busca nos documentos | o ecossistema de ML é Python; não cabe no Core em Java |
| `avaliacao-service` | Python 3.12 + FastAPI + RAGAS | mede a qualidade das respostas do RAG (RF06) | o RAGAS traz `ragas`, `langchain` e `datasets`; colocar isso no `ia-service` pesaria a imagem que precisa responder rápido no RNF01. Também é a peça que pode falhar sem afetar o usuário |
| `ml-worker` | Python + pika | treina o modelo fora do ciclo da requisição | treino é demorado e não pode bloquear a API nem derrubar o `ia-service` (RNF02) |

O Core continua **monólito modular**: `acesso`, `competencias`, `treinamento`, `conquistas`, `recomendacoes` e o núcleo de cadastro. Cada módulo expõe uma interface pública (`...Api`) e mantém a implementação `package-private`.

### Microsserviços e gateway

A arquitetura é **híbrida, e isso é uma decisão, não um acidente**: um monólito modular para o domínio de negócio, que não tem necessidade medida de escala independente, e microsserviços para a IA, que têm stack diferente (Python/ML), ritmo de evolução diferente e risco diferente (um modelo lento não pode travar o cadastro). O Gateway concentra entrada, autenticação e roteamento; os serviços internos não expõem porta para o navegador.

O que **não** foi feito, de propósito: service discovery, service mesh, banco por serviço e rate limiting no Gateway (precisaria de Redis). Com 4 pessoas e um avaliador rodando tudo em uma máquina, cada peça dessas custaria mais do que entrega — o mesmo raciocínio do ADR-001 do B1.

### Arquitetura hexagonal (ports & adapters)

Todos os módulos novos seguem o mesmo formato:

```
modulo/
  ModuloApi.java            porta de entrada (interface pública)
  ModuloService.java        caso de uso (package-private, sem framework)
  XxxPort.java              portas de saída (interfaces)
  adapter/jpa|http|rabbit|ai|web/   adapters (só eles conhecem infraestrutura)
```

A regra é verificada por **testes de arquitetura**, não por convenção: `FronteiraAcessoTest`, `FronteiraMlTest`, `FronteiraTreinamentoTest`, `FronteiraRecomendacaoTest`, `FronteiraAgenteTest` e `FronteiraAvaliacaoTest` falham se o núcleo importar JPA, HTTP, AMQP, Spring AI — ou se sequer mencionar o nome de um provedor de LLM ou do próprio RAGAS.

## Comunicação: síncrona (REST) × assíncrona (RabbitMQ)

| Fluxo | Estilo | Por quê |
|---|---|---|
| navegador → Gateway → Core / agent-service | **REST** | o usuário está esperando a resposta na tela |
| Core → `ia-service` (`POST /classificar`) | **REST**, timeout 1,5 s | a classificação é parte da resposta ao usuário; o timeout curto protege o p95 do RNF01 e, se estourar, a resposta vem degradada |
| agent-service → `ia-service` (`GET /rag/search`) | **REST**, timeout 2 s | a busca alimenta o prompt na mesma requisição |
| agent-service → Core (consultas e ações aprovadas) | **REST** com o token do usuário | precisa da resposta imediata e da reavaliação de permissão no Core |
| agent-service → `avaliacao-service` (`POST /experiments/run`) | **REST que devolve `202`**, resultado consultado depois | o RAGAS chama o LLM juiz várias vezes e leva dezenas de segundos; ninguém espera a nota. Não virou fila porque a avaliação é pedida por uma pessoa olhando a tela, pode ser descartada e não precisa de retomada garantida (diferente do treino) |
| Core → `ml-worker` (pedido de treinamento) | **RabbitMQ** (`ml.training.requests`) | treino leva minutos; ninguém espera na tela. Fila durável = o pedido é aceito mesmo com o ML fora do ar (RNF02) |
| `ml-worker` → Core (andamento) | **RabbitMQ** (`ml.training.results`) | o worker não sabe nem precisa saber onde o Core está; o Core consome quando puder |

A regra que usamos: **REST quando alguém está esperando; fila quando o trabalho pode esperar, pode falhar e precisa ser retomado.**

| Fila | Publica | Consome | Garantias |
|---|---|---|---|
| `ml.training.requests` | Core | `ml-worker` | durável, mensagem persistente, ack manual, prefetch 1, até 3 tentativas, DLX |
| `ml.training.requests.dlq` | RabbitMQ (dead-letter) | inspeção manual | guarda o que falhou em definitivo |
| `ml.training.results` | `ml-worker` | Core (`@RabbitListener`) | `EM_EXECUCAO` / `CONCLUIDO` / `FALHOU`, aplicado de forma idempotente |

## ASRs e ADRs da AF

| ASR | RNF de origem | Como muda a arquitetura |
|---|---|---|
| ASR-AF-01 | RNF01 (p95 ≤ 2 s com 300 usuários) | a IA síncrona precisa de timeout e resposta degradada; o treino não pode ser síncrono |
| ASR-AF-02 | RNF02 (aceitar pedido com ML fora) | exige mensageria durável e persistência do pedido antes de publicar |
| ASR-AF-03 | RNF03 (dados e acesso dos agentes) | exige identidade propagada ponta a ponta e aprovação humana antes de qualquer ação |
| ASR-AF-04 | RNF04 (evolução independente da IA) | exige IA fora do Core, atrás de portas, com adapters substituíveis |
| ASR-AF-05 | RNF05 (custo baixo) | exige funcionar sem LLM, com limite de tokens e cache |
| ASR-AF-06 | RF06 (qualidade verificável do RAG) | exige guardar a evidência de cada execução (pergunta, trechos, resposta) e um avaliador fora do caminho do usuário |

### ADR-AF-01 — Gateway como única entrada, com JWT validado em profundidade

| Campo | Conteúdo |
|---|---|
| Status | Aceito |
| Contexto | Com 4 serviços, o front precisaria conhecer todos e cada um teria que autenticar sozinho. |
| ASRs | ASR-AF-03 |
| Alternativas | (A) front fala direto com cada serviço; (B) Gateway valida e os serviços confiam nele; (C) Gateway valida **e** cada serviço valida de novo |
| Decisão | (C): o Gateway valida o token e repassa `X-User-Email`, `X-User-Papel` e `X-Aluno-Id`; Core e agent-service validam a assinatura novamente. |
| Consequências | + um serviço exposto por engano não fica aberto; + o segredo é compartilhado por variável de ambiente. − custo de validar duas vezes (desprezível) e um segredo compartilhado em vez de chaves assimétricas. |
| Revisitar se | o sistema sair de uma máquina única: aí vale JWKS/chave assimétrica e emissor dedicado. |

### ADR-AF-02 — Classificação de competência fora do Core, em Python

| Campo | Conteúdo |
|---|---|
| Status | Aceito |
| Contexto | A classificação precisa de scikit-learn; o Core é Java e não pode travar se o modelo estiver lento. |
| ASRs | ASR-AF-01, ASR-AF-04 |
| Alternativas | (A) ML em Java (DJL/Tribuo) dentro do Core; (B) serviço Python chamado por REST; (C) só regras, sem ML |
| Decisão | (B): `ia-service` com FastAPI, chamado por `RestClient` com timeout de 1,5 s e resposta degradada (`origem: INDISPONIVEL`). |
| Consequências | + stack adequada e evolução independente; + o Core nunca fica preso ao modelo. − mais um container e uma chamada de rede no caminho da resposta. |
| Revisitar se | o p95 estourar por causa da rede, ou se a classificação deixar de ser necessária na mesma requisição (aí vira assíncrona também). |

### ADR-AF-03 — Treinamento do modelo por fila, não por requisição

| Campo | Conteúdo |
|---|---|
| Status | Aceito |
| Contexto | Treinar leva minutos; o RNF02 exige aceitar o pedido mesmo com o ML fora do ar. |
| ASRs | ASR-AF-01, ASR-AF-02 |
| Alternativas | (A) treinar na requisição; (B) agendador dentro do Core; (C) RabbitMQ com worker dedicado |
| Decisão | (C): o Core grava a solicitação, publica em fila durável e responde `202 Accepted`; o `ml-worker` consome, treina e publica o resultado. Grava **antes** de publicar e reenvia o que o broker não aceitou. |
| Consequências | + pedido nunca se perde, o ML pode cair e voltar, retentativas e DLQ; + o `ia-service` recarrega o modelo novo sozinho. − dois componentes a mais (broker e worker) e consistência eventual: o status não é imediato. |
| Revisitar se | o volume exigir vários workers com coordenação, ou se for preciso confirmação transacional (publisher confirms + outbox). |

### ADR-AF-04 — RAG dividido: recuperação em Python, geração em Spring AI

| Campo | Conteúdo |
|---|---|
| Status | Aceito |
| Contexto | O RF03 pede recomendação fundamentada nos documentos da empresa, e a AF exige Spring AI. |
| ASRs | ASR-AF-04, ASR-AF-05 |
| Alternativas | (A) tudo no `agent-service` (inclusive a busca); (B) tudo no Python (inclusive a geração); (C) recuperação no Python, aumento do prompt e geração no `agent-service` |
| Decisão | (C), com busca por TF-IDF (scikit-learn) e geração por `ChatClient`. O prompt é montado no domínio (`PromptRecomendacao`), testável sem LLM. |
| Consequências | + usa o melhor de cada stack; + cada resposta cita as fontes; + trocar TF-IDF por embeddings não muda o contrato. − mais um salto de rede e dois lugares para entender o fluxo. |
| Revisitar se | o corpus crescer muito (aí vale um vector store) ou se sinônimos virarem problema (embeddings). |

### ADR-AF-05 — Agentes propõem; o usuário autoriza

| Campo | Conteúdo |
|---|---|
| Status | Aceito |
| Contexto | O RF04 exige ação com autorização do usuário, e o RNF03 exige proteção de dados. Um modelo pode ser induzido por texto malicioso. |
| ASRs | ASR-AF-03 |
| Alternativas | (A) o agente executa direto; (B) o agente executa e dá para desfazer; (C) o agente cria uma proposta e só executa após aprovação explícita |
| Decisão | (C): toda ferramenta que altera dados apenas cria uma `PropostaDeAcao`. A execução usa o **token do usuário**, o Core reavalia a permissão, a proposta expira em 10 minutos, só o dono decide e cada decisão vale uma vez. |
| Consequências | + nenhuma ação indevida mesmo que o modelo seja induzido; + auditoria com e-mail mascarado e sem o conteúdo das perguntas. − mais um clique para o usuário; propostas em memória se perdem ao reiniciar o serviço. |
| Revisitar se | aparecerem ações de baixo risco que mereçam execução direta, ou se as propostas precisarem sobreviver a reinício (aí vão para o banco). |

### ADR-AF-06 — Funcionar sem LLM por padrão (modo `stub`)

| Campo | Conteúdo |
|---|---|
| Status | Aceito |
| Contexto | O RNF05 pede custo baixo e a avaliação precisa rodar em qualquer máquina, com ou sem chave de API. |
| ASRs | ASR-AF-05, ASR-AF-04 |
| Alternativas | (A) exigir chave sempre; (B) simular a resposta inteira; (C) dois adapters da mesma porta, escolhidos por configuração |
| Decisão | (C): `GeracaoStub`/`PlanejadorDeterministico` (padrão) e `GeracaoSpringAi`/`PlanejadorSpringAi` (`LLM_MODE=openai`). O caminho de RAG, proposta e autorização é **idêntico** nos dois modos, e a resposta sempre informa o modo. |
| Consequências | + `docker compose up --build` funciona sem chave e sem custo; + os testes não dependem de rede. − o modo `stub` escolhe ferramenta por palavras-chave, bem mais simples que um modelo. |
| Revisitar se | o projeto passar a ter chave garantida em todos os ambientes. |

### ADR-AF-07 — Avaliar a qualidade do RAG com RAGAS, em um serviço separado e sob demanda

| Campo | Conteúdo |
|---|---|
| Status | Aceito |
| Contexto | O RAG responde com texto gerado. Sem medição, "a resposta está boa" é opinião. O RAGAS mede fidelidade (a resposta se apoia nos trechos recuperados?), relevância, e — quando há resposta de referência — precisão e recall do contexto. O custo é alto: ele usa um LLM como juiz e faz várias chamadas por avaliação. |
| ASRs | ASR-AF-06, ASR-AF-05, ASR-AF-04 |
| Alternativas | (A) RAGAS dentro do `ia-service`; (B) avaliar automaticamente toda recomendação; (C) serviço próprio, acionado sob demanda, com resultado consultado depois |
| Decisão | (C). O `avaliacao-service` é um contêiner próprio (FastAPI + RAGAS) com o mesmo contrato da V5.3.2 da disciplina: `POST /experiments/run` devolve `202` e `GET /experiments/{id}` traz o resultado. O `agent-service` guarda a evidência de cada execução do RAG e fala com o avaliador por uma porta (`AvaliadorRagPort`). |
| Consequências | + o RNF01 não é afetado: nenhuma avaliação entra no caminho da resposta ao usuário; + as dependências pesadas do RAGAS ficam fora da imagem que precisa ser rápida; + trocar o RAGAS por outro framework de métricas é trocar um adapter. − sobe um nono contêiner e o primeiro build fica mais lento; − sem `OPENAI_API_KEY` nenhuma métrica é calculada. |
| Por que não a (B) | avaliar toda recomendação multiplicaria o custo por usuário e contrariaria o RNF05, para medir sempre a mesma coisa. |
| Revisitar se | o corpus passar a mudar com frequência: aí vale um conjunto fixo de perguntas avaliado a cada mudança, dentro de um pipeline, e não pela tela. |

> **Honestidade das métricas.** Sem chave, a avaliação termina como `falhou` com o motivo `SEM_CHAVE`, e a tela diz isso. Métrica sem nota numérica aparece como "não calculada" — nunca como zero. Essa regra está testada nos dois lados (`test_avaliacao.py` e `AvaliadorRagHttpTest`).

## Mapa requisito → código → teste

| Req. | Código principal | Testes |
|---|---|---|
| RF01 | `controller/`, `service/`, `domain/` (AC1) + `acesso/` | `domainTest/`, `AcessoServiceTest`, `FronteiraAcessoTest` |
| RF02 | `ia-service/app/classificacao/`, Core `competencias/` | `ia-service/tests/test_classificacao.py`, `CompetenciasServiceTest`, `ClassificadorDeCompetenciaHttpTest`, `FronteiraMlTest` |
| RNF01 | timeout do adapter, 2 workers do uvicorn | `loadtest/carga-classificacao.js` (k6, 300 VUs), `MlForaDoArIntegracaoTest` |
| RF05 | Core `treinamento/`, `ia-service/app/worker.py` | `test_worker.py`, `SolicitacaoTreinamentoTest`, `TreinamentoServiceTest`, `ResultadosListenerTest`, `TreinamentoIntegracaoTest` |
| RNF02 | grava antes de publicar, DLQ, `ReenvioAgendado` | `TreinamentoServiceTest` (broker fora, reenvio), `scripts/teste-rnf02.ps1` |
| RF03 | `ia-service/app/rag/`, `agent-service/.../recomendacao/` | `test_rag.py`, `RecomendacaoServiceTest`, `DocumentSearchHttpTest`, `GeracaoStubTest` |
| RNF04 | portas e adapters trocáveis, Core sem dependência de IA | `FronteiraRecomendacaoTest`, `scripts/teste-rnf04.ps1` |
| RF04 | `agent-service/.../agente/` | `AgenteServiceTest`, `PlanejadorDeterministicoTest`, `CoreHttpTest`, `FronteiraAgenteTest` |
| RNF03 | Gateway + `JwtFiltro`, `AcessoService`, `Mascara`, auditoria | `AcessoServiceTest`, `JwtAuthFilterTest`, `MascaraTest`, `RepositorioEAuditoriaTest`, `scripts/teste-rnf03.ps1` |
| RF06 | `avaliacao-service/app/`, `agent-service/.../avaliacao/` | `avaliacao-service/tests/test_avaliacao.py` (24 casos), `AvaliacaoServiceTest`, `AvaliadorRagHttpTest`, `RegistroDeExecucoesEmMemoriaTest`, `FronteiraAvaliacaoTest` |
| RNF05 | `LLM_MODE=stub`, `max-tokens`, cache, `mem_limit`, avaliação sob demanda | `GeracaoStubTest`, `RecomendacaoServiceTest` (cache), `docker stats` |

## Endpoints novos da AF

| Método | Rota | Papel | Descrição |
|---|---|---|---|
| POST | `/api/v1/auth/login` | público | autentica e devolve o JWT |
| GET | `/api/v1/auth/eu` | autenticado | dados da sessão atual |
| POST | `/api/v1/colaboradores/{id}/classificacao` | dono ou ADMIN | classifica o nível por ML (RF02) |
| POST | `/api/v1/treinamentos` | ADMIN | solicita treinamento do modelo — `202 Accepted` (RF05) |
| GET | `/api/v1/treinamentos` · `/{id}` | ADMIN | acompanha os pedidos (RF05) |
| POST | `/api/v1/recomendacoes` | dono ou ADMIN | recomendação com RAG e fontes citadas (RF03) |
| POST | `/api/v1/agente/conversas` | autenticado | conversa com o assistente (RF04) |
| GET | `/api/v1/agente/propostas` | autenticado | ações aguardando autorização (RF04) |
| POST | `/api/v1/agente/propostas/{id}/aprovar` · `/recusar` | dono da proposta | autoriza ou recusa a ação (RF04) |
| GET | `/api/v1/agente/auditoria` | ADMIN | log de auditoria mascarado (RNF03) |
| GET | `/api/v1/avaliacoes/execucoes` | autenticado | execuções do RAG que podem ser avaliadas (RF06) |
| POST | `/api/v1/avaliacoes` | dono da execução | inicia a avaliação RAGAS — `202 Accepted` (RF06) |
| GET | `/api/v1/avaliacoes/{id}` | dono da execução | resultado da avaliação, com as métricas (RF06) |

## Como rodar os testes

```powershell
# Core (Java) - rodar na raiz do projeto
.\mvnw test

# Gateway e agent-service (projetos Maven separados, tambem da raiz)
.\mvnw -f gateway/pom.xml test
.\mvnw -f agent-service/pom.xml test

# ia-service e ml-worker (Python)
cd ia-service
pip install -r requirements.txt -r requirements-dev.txt
pytest
cd ..

# avaliacao-service (RAGAS). Os testes NAO precisam de chave nem da internet:
# a execucao das metricas e substituida, e o que se verifica e o contrato e a honestidade do servico.
cd avaliacao-service
pip install -r requirements-dev.txt
pytest
cd ..

# Requisitos não funcionais, com o compose no ar
docker compose --profile loadtest run --rm k6                              # RNF01
powershell -ExecutionPolicy Bypass -File scripts\teste-rnf02.ps1           # RNF02
powershell -ExecutionPolicy Bypass -File scripts\teste-rnf03.ps1           # RNF03
powershell -ExecutionPolicy Bypass -File scripts\teste-rnf04.ps1           # RNF04
powershell -ExecutionPolicy Bypass -File scripts\teste-rf06.ps1            # RF06 (RAGAS)
```

Em Linux ou macOS, os mesmos roteiros estão em `scripts/*.sh` (precisam de `curl` e `jq`).

## Limitações conhecidas

**Dados e modelo**
- O dataset de treino é **sintético** (semente fixa): a acurácia mede o funcionamento do pipeline, não o mundo real.
- Experiência, horas de estudo e conhecimentos são informados na chamada; o cadastro (RF01) não guarda esses campos.
- A busca do RAG é TF-IDF, não embeddings: não captura sinônimos ("entrega contínua" × "CD").
- O corpus institucional é pequeno (6 documentos) e fixo na imagem; não há upload pela interface.

**Mensageria**
- Sem *publisher confirms*: "enviada ao broker" significa que o `send` não falhou, não que o broker confirmou a persistência.
- Sem outbox transacional completo; o reenvio cobre a falha entre gravar e publicar, mas um pedido duplicado é possível em caso raro.
- A DLQ não tem reprocessamento automático.

**Agentes e segurança**
- Propostas e tela de auditoria ficam **em memória**: reiniciar o `agent-service` perde as pendentes (valem 10 min e não executaram nada). O log da aplicação persiste.
- O Core não confere se o `alunoId` enviado em `POST /api/matriculas` é o do token; hoje quem garante isso é o agente, que o preenche a partir do token.
- Sem *rate limiting* no Gateway (precisaria de Redis) e sem refresh token: o JWT vale 120 minutos.
- Segredo JWT simétrico compartilhado por variável de ambiente, adequado a uma máquina única, não a produção.

**Avaliação da qualidade (RAGAS)**
- O RAGAS usa um **LLM como juiz**: sem `OPENAI_API_KEY` nenhuma métrica é calculada, e a tela diz isso em vez de mostrar zero.
- Com o Gemini 3, o Assistente (agente) precisa de `AGENTE_PLANEJADOR=deterministico`: os modelos 3 exigem a *thought signature* na chamada de ferramentas e o Spring AI 1.0.3 não a devolve (erro 400). O fluxo de proposta e autorização é o mesmo; só o planejador deixa de ser o LLM. Recomendação e RAGAS seguem usando o Gemini.
- Com o Gemini, o juiz pede as respostas do `answer_relevancy` uma por chamada (os modelos novos do Gemini recusam várias respostas de uma vez), então essa métrica faz três chamadas em vez de uma; a camada gratuita tem limite de pedidos por minuto, e avaliações seguidas podem esbarrar nele.
- Precisão e recall de contexto só são calculados quando alguém escreve a **resposta de referência**; sem ela, apenas fidelidade e relevância.
- A avaliação é de **uma execução por vez**, pedida na tela. Não há conjunto fixo de perguntas (*golden set*) nem avaliação a cada build.
- As execuções do RAG ficam **em memória** (as 200 mais recentes): reiniciar o `agent-service` apaga o histórico. Foi decisão consciente — elas guardam a pergunta e a resposta do colaborador.
- O limiar de 70% mostrado na tela é **didático**, para leitura do gráfico; não é uma meta acordada com a área de negócio.
- Métrica do RAGAS tem variação entre execuções: o mesmo par pergunta/resposta pode dar notas um pouco diferentes, porque o juiz é um LLM.

**Operação**
- Tudo roda em uma máquina, com `ddl-auto=update` em vez de migrações versionadas (Flyway/Liquibase).
- Uma instância de cada serviço: o cache de recomendação é por instância.
- Sem observabilidade além de logs e `X-Correlation-Id` (sem métricas nem tracing distribuído).
- O modo `stub` é o padrão; para demonstrar LLM de verdade (e qualquer métrica do RAGAS) é preciso chave no `.env`.
- São 9 contêineres no `up` padrão; o `avaliacao-service` é o que mais demora para construir, por causa das dependências do RAGAS.

## Considerações finais

O que a AF mostrou na prática: **a arquitetura não é escolhida por moda, e sim pelo requisito não funcional que dói**. O mesmo sistema ficou monólito modular onde o problema era organização de regra de negócio (B1) e ganhou serviços separados onde o problema era stack diferente, risco de indisponibilidade e ritmo de evolução próprio (AF). O RNF02 forçou fila, o RNF01 forçou timeout e resposta degradada, o RNF03 forçou aprovação humana e identidade ponta a ponta, o RNF04 forçou portas e adapters, e o RNF05 forçou um sistema que funciona sem LLM.

O RF06 acrescentou uma lição que não estava no plano inicial: **sistema com IA precisa de uma forma de medir se a resposta presta**. Medir obriga a guardar a evidência (pergunta, trechos recuperados, resposta) e a aceitar que a medição custa dinheiro — por isso ela ficou sob demanda, fora do caminho do usuário, e nunca inventa um número quando não mediu.

A decisão de que **todo caminho de IA degrada em vez de falhar** (`INDISPONIVEL`, `RAG_SEM_LLM`, `PENDENTE`) foi a que mais mudou o código: sem ela, qualquer lentidão do modelo derrubaria o cadastro, que é a função mais básica da plataforma.

Próximos passos naturais: migrações versionadas, propostas e auditoria no banco, *publisher confirms* com outbox, embeddings no RAG, um *golden set* avaliado pelo RAGAS a cada mudança do corpus e observabilidade com métricas e tracing.

---

# AC1 e B1 (entregas anteriores)

## Descrição do case

**Educação Continuada Gamificada**: uma plataforma de ensino que recompensa o desempenho do aluno. Ao concluir um curso com média acima de 7,0, o aluno ganha o direito de realizar mais 3 cursos gratuitamente — um mecanismo de gamificação para incentivar a continuidade dos estudos e fidelizar o aluno à plataforma.

## User Stories

> **US escolhida para implementação** (autoria: Felipe Rondello A. Lopes):
>
> **COMO** administrador da plataforma,
> **QUERO** que o aluno, ao terminar um curso com média acima de 7,0, tenha direito à realização de mais 3 cursos,
> **PARA** fidelizar alunos a longo prazo e garantir qualidade de ensino.

| Integrante | Eu como | Preciso/Quero | Para |
|---|---|---|---|
| **Felipe Rondello A. Lopes** *(US escolhida)* | Administrador da plataforma | Que o aluno, ao terminar um curso com média acima de 7,0, tenha direito à realização de mais 3 cursos | Fidelizar alunos a longo prazo e garantir qualidade de ensino |
| **Eduardo Bressan Paixão** | Aluno | Pagar um valor mensal e ter acesso a um conjunto de cursos para assinatura básica | Ter oportunidade de conhecimentos variados com um valor acessível |
| **Luiza Bottesi** | Aluno | Obter assinatura "Premium" ao conquistar 12 cursos | Poder ter acesso a mais modalidades e funcionalidades dentro da plataforma |
| **João** | Aluno | Obter um curso no final do mês ao ajudar outros alunos e escrever tópicos no fórum | Poder ter acesso a mais conteúdo através de um incentivo para a comunidade dentro da plataforma |

O grupo optou por implementar a US do Felipe como núcleo do domínio; os BDDs de cada integrante (abaixo) foram construídos como cenários e casos de borda dessa mesma regra, e todos estão conectados na API real.

## BDD por integrante — Acceptance Criteria

| Integrante | Given | When | Then | Teste (`domainTest`) |
|---|---|---|---|---|
| **Felipe Rondello A. Lopes** | Dado que o aluno finalize o curso com média maior que 7,0 | Quando for resgatar seus 3 cursos | Então tenha a escolha de resgatar 3 entre 10 cursos relacionados ao que concluiu | `ResgateDeCursosRelacionadosTest` |
| **Eduardo Bressan Paixão** | Dado que o aluno já utilizou os 3 cursos adicionais concedidos anteriormente | Quando ele finalizar um novo curso com média acima de 7,0 | Então o sistema deve conceder novamente mais 3 cursos adicionais | `CursosAdicionaisAposUsoTest` |
| **Luiza Bottesi** | Dado que o aluno está cursando um curso na plataforma | Quando ele finalizar o curso com média acima de 7,0 | Então ele deve ter direito a realizar mais 3 cursos | `PlataformaEnsinoTest` |
| **João** | Dado que o aluno finalizou um curso com média exatamente igual a 7,0 | Quando o sistema verificar sua elegibilidade para cursos adicionais | Então ele NÃO deve ter direito a realizar mais 3 cursos | `ElegibilidadeDeCursosAdicionaisTest` |

## TDD — RED, GREEN e BLUE

O ciclo foi feito sobre o pacote `domain` (`Aluno`, `Curso`, `Matricula`, `PlataformaEnsino`, `Resgate`, `StatusMatricula` e os Value Objects em `domain/vo`), testado em `domainTest`.

- **RED:** testes escritos antes da implementação, falhando.
- **GREEN:** implementação mínima para os testes passarem.
- **BLUE:** refatoração (extração de Value Objects, remoção de estado indevido em `PlataformaEnsino`, alinhamento com o modelo de domínio da disciplina) mantendo os testes verdes.

A cobertura do JaCoCo é restrita ao pacote `domain/**` (configurado em `pom.xml`), porque a exigência de 100% vale apenas para o exercício de TDD, não para o projeto inteiro.

### RED — testes escritos antes da implementação, falhando

| Eduardo | Felipe | João | Luiza |
|---|---|---|---|
| ![RED Eduardo](docs/evidencias/red-eduardo.png) | ![RED Felipe](docs/evidencias/red-felipe.png) | ![RED João](docs/evidencias/red-joao.png) | ![RED Luiza](docs/evidencias/fotos-luiza/03-red-intellij.png) |

### GREEN — implementação mínima, todos os testes passando

![GREEN todos os testes](docs/evidencias/green-todos.png)

### BLUE — refatorado, todos os testes passando, 100% de cobertura no domínio sem vermelho/amarelo

![Todos os testes passando](docs/evidencias/green-todos.png)

| Relatório JaCoCo — parte 1 | Relatório JaCoCo — parte 2 |
|---|---|
| ![Cobertura domain 1](docs/evidencias/01-green-cobertura-domain.png) | ![Cobertura domain 2](docs/evidencias/02-green-cobertura-domain.png) |

> As fotos antigas em `docs/evidencias/fotos-luiza/` são da primeira rodada, anterior à extração dos Value Objects — não refletem mais o código atual. Pode apagar essa pasta.

## Arquitetura

```
domain/          regras de negócio (TDD), também é a camada JPA (@Entity)
domain/vo/       Value Objects (@Embeddable): NomeAluno, EmailAluno, TituloCurso, DescricaoCurso, AreaCurso
repository/      Spring Data JPA
service/         orquestração, chama as regras do domain
conquistas/      módulo Conquistas (B1, ADR-001): ConquistasApi pública + implementação interna
  adapter/jpa/   adapter de saída (B1, ADR-002): liga a porta CatalogoDeCursos ao Spring Data
recomendacoes/   módulo Recomendações (B1, ADR-003): chama o serviço de IA em Python com timeout e fallback
dto/             entrada/saída da API
controller/      REST controllers + Swagger
```

## Exercício B1 — Architecture Lab

O registro arquitetural completo do B1 (decisões, ADRs, C4 e evidências dos 6 desafios) fica em [`docs/arquitetura/README.md`](docs/arquitetura/README.md).

### Desafio 1 — Drivers e evolução do Core

*Decidir a arquitetura macro antes de decompor o sistema.*

**Cenário / problema:** o MVP cresceu de 1.000 para um cenário de até 100.000 usuários. O ranking cresce mais que outras funcionalidades, enquanto cursos, conquistas e recompensas continuam evoluindo. A equipe precisa decidir se mantém o Monólito em Camadas, evolui para Monólito Modular ou separa capacidades em serviços.

#### 1. RF — o que o sistema precisa fazer

| ID | Requisito | Descrição |
|---|---|---|
| RF01 | Ranking | Classificar e exibir os alunos por desempenho. |
| RF02 | Conquistas | Ao concluir um curso com média acima de 7,0, o aluno ganha direito a +3 cursos adicionais e pode resgatá-los entre até 10 cursos da mesma área. |

#### 2. RNF — qualidades a analisar

| ID | Qualidade | FURPS+ | Descrição |
|---|---|---|---|
| RNF01 | Escalabilidade | Supportability | Suportar o crescimento de 1.000 para 100.000 usuários, sendo o ranking a parte que cresce mais. |
| RNF02 | Desempenho | Performance | Consultas de ranking com tempo de resposta aceitável mesmo com volume alto de leituras. |
| RNF03 | Complexidade operacional | + (Operação) | Custo de implantar, monitorar e manter a solução com uma equipe de 6 devs. |
| RNF04 | Manutenibilidade | Supportability | Alterar uma regra de gamificação sem mexer em várias classes. |

#### 3. ASR — seleção obrigatória

| ASR | RNF de origem | Como altera a arquitetura |
|---|---|---|
| ASR01 | RNF04 — Manutenibilidade | Exige fronteiras explícitas por funcionalidade, o que muda a estrutura do Core. |
| ASR02 | RNF01 — Escalabilidade (ranking) | O ranking pode exigir cache, modelo de leitura ou escala própria, o que muda dados e implantação. |
| ASR03 | RNF03 — Complexidade operacional | Cada serviço separado adiciona deploy, rede e monitoramento, o que muda a operação. |

#### 4. RPC — restrições e premissas do desafio

| ID | Tipo | Restrição / premissa |
|---|---|---|
| RPC01 | Tecnologia (legado) | O Core já existe em Java 21/Spring Boot 3.5 (JPA) e deve continuar nessa stack; alternativas que exijam reescrevê-lo em outra tecnologia ficam fora. |
| RPC02 | Equipe (premissa do case) | O case considera uma equipe de 6 desenvolvedores, que também cuidam de implantação e operação. Isso limita quantos deploys, pipelines e serviços dá para manter. |
| RPC03 | Dados / infraestrutura | Há um único banco relacional (PostgreSQL 16 no `docker-compose`; H2 no perfil local) compartilhado por alunos, cursos e matrículas. Separar serviços exigiria dividir o banco ou aceitar banco compartilhado entre serviços. |
| RPC04 | Legado da AC1 | As regras de gamificação foram construídas por TDD no pacote `domain` (`PlataformaEnsino`, `Aluno`, `Matricula`), com testes; devem ser reaproveitadas, não reescritas. |
| P01 | Premissa | O crescimento até 100.000 usuários é uma projeção. O ranking (RF01) ainda não está implementado no repositório da AC1, então não há medição de gargalo real. |

#### 5. Decisão do Tech Lead

**Quais RNFs tornam-se ASRs neste cenário?**
Manutenibilidade (RNF04), escalabilidade do ranking (RNF01) e complexidade operacional (RNF03). O desempenho (RNF02) depende da escalabilidade do ranking e é tratado junto com ela.

**Há necessidade comprovada de escala/deploy independente?**
Não. O ranking é a funcionalidade que mais cresce, mas o problema dele é volume de leitura, que se resolve dentro do monólito com cache ou com uma tabela/visão pré-calculada de ranking, sem separar o deploy. Nenhuma funcionalidade tem ciclo de entrega ou stack diferente do restante do Core (a IA em Python só entra no Desafio 3).

**A complexidade distribuída é justificável?**
Não neste momento. Com 6 devs e um banco único (RPC02 e RPC03), cada serviço novo traria pipeline, rede, monitoramento e consistência entre bancos sem resolver um problema medido. O problema real encontrado no código é de organização interna: na AC1, a regra "média > 7,0 libera +3 cursos" está duplicada — existe em `PlataformaEnsino` (testada) e foi reimplementada em `MatriculaService` (que é o que a API executa). Ou seja, os testes de domínio não protegem o fluxo real, e alterar a regra exige mexer em mais de uma classe.

**Decisão:** evoluir para **Monólito Modular**, com módulos por capacidade (Alunos, Cursos, Matrículas, Conquistas e Ranking) e fronteiras explícitas: cada módulo expõe uma interface pública e mantém a implementação interna. O ranking ganha um modelo de leitura próprio (cache/tabela de ranking) dentro do monólito. A extração para serviço fica condicionada a gatilhos medidos (ver ADR-001).

#### 6. Alternativas e trade-offs

| Critério | (A) Monólito em Camadas | (B) Monólito Modular | (C) Decomposição seletiva (Ranking como serviço) |
|---|---|---|---|
| ASR01 — Manutenibilidade | Fraca: pacotes por tipo técnico (controller/service/repository) e regra espalhada entre classes | Forte: cada regra fica dentro do seu módulo, atrás de uma interface | Forte no serviço extraído; o restante continua com o mesmo problema |
| ASR02 — Escalabilidade do ranking | Escala o app inteiro; cache possível, mas sem fronteira clara | Escala o app inteiro; cache/modelo de leitura isolado no módulo Ranking | Escala o ranking de forma independente (melhor neste critério) |
| ASR03 — Complexidade operacional | Baixa: 1 deploy, 1 banco | Baixa: 1 deploy, 1 banco | Alta: +1 deploy, rede, monitoramento distribuído, consistência entre Core e Ranking |
| Aderência às RPCs | Atende | Atende e reaproveita o domínio da AC1 | Conflita com RPC02 (equipe) e RPC03 (banco único) |
| Custo de migração | Zero | Baixo/médio: reorganização de pacotes | Alto |

> **Trade-off aceito:** com a opção B, abrimos mão da escala independente do ranking em troca de simplicidade operacional e de regras de domínio bem localizadas. Como os módulos já terão fronteira definida, uma extração futura do Ranking (opção C) fica mais barata.

#### 7. Mini-lab / evidência

**Hipótese testada:** organizar a funcionalidade de Conquistas como um módulo com fronteira explícita reduz o acoplamento da regra de gamificação ao fluxo de matrícula, sem precisar separar serviços.

##### 7.1 Diagnóstico do estado atual (medido na branch `main`)

Contamos os imports entre pacotes de `src/main/java` na branch `main` do repositório (commit `6140a28`):

- O Core está organizado por camada técnica (`controller`, `service`, `repository`, `domain`, `dto`): **37 dependências entre pacotes**.
- O `MatriculaService` tem **10 dependências** e **6 referências à regra de gamificação** (média mínima, +3 cursos, limite de 10 opções).
- Os métodos `PlataformaEnsino.finalizarCurso` e `PlataformaEnsino.iniciarResgate`, cobertos pelos testes de `domainTest`, não são chamados pela API: o `MatriculaService` reimplementa a mesma regra. Por isso, alterar a regra exige mexer em 2 classes, e os testes de domínio não protegem o fluxo real.

##### 7.2 Reorganização modular (protótipo)

Montamos um protótipo da reorganização numa branch de trabalho (`desafio1-modulo-conquistas`):

- Criação do pacote `conquistas` com uma interface pública (`ConquistasApi`) e uma implementação package-private (`ConquistasService`), que delega para o domínio já testado (`PlataformaEnsino`).
- O `MatriculaService` passa a depender apenas de `ConquistasApi`.
- Um teste de arquitetura (`FronteiraConquistasTest`) verifica que a implementação do módulo não é pública.

**Resultado — `main` (atual) × protótipo:**

| Métrica | `main` (atual) | Protótipo modular |
|---|---|---|
| Referências à regra de gamificação fora do domínio/módulo (`MatriculaService`) | 6 | 0 |
| Dependências do `MatriculaService` | 10 | 9 |
| `MatriculaService` depende de `PlataformaEnsino` e `StatusMatricula` | Sim | Não (só de `ConquistasApi`) |
| A API executa a regra coberta pelos testes de domínio? | Não (regra duplicada) | Sim |
| Classes que precisam mudar para alterar a regra de +3 cursos | 2 (`PlataformaEnsino` e `MatriculaService`) | 1 (`PlataformaEnsino`, dentro do módulo) |
| Total de dependências entre pacotes | 37 | 44 |

**Leitura:** o número total de dependências sobe (37 → 44), porque o módulo novo adiciona uma interface e uma implementação. O ganho não está na quantidade, e sim na direção e na concentração: a regra deixa de estar duplicada, o fluxo de matrícula depende só do contrato do módulo e alterar a regra afeta um único lugar. Isso sustenta o ASR01 sem custo operacional novo (ASR03).

**Status da evidência no Git:** a medição da `main` é reproduzível no repositório atual. O protótipo modular, o teste de fronteira e o script de medição devem ser versionados na branch `desafio1-modulo-conquistas` e em `/docs/arquitetura/evidencias/desafio1/`, com a execução de `mvn test` registrada.

#### 8. ADR + C4

##### ADR-001 — Evolução do Core para Monólito Modular

| Campo | Conteúdo |
|---|---|
| Status | Aceito |
| Contexto | O produto vai de 1.000 para até 100.000 usuários, e o ranking (ainda não implementado) é a parte que mais cresce. As regras de gamificação mudam com frequência. Na AC1, o Core é um monólito em camadas técnicas e a regra de cursos adicionais está duplicada entre `PlataformaEnsino` e `MatriculaService`. |
| ASRs | ASR01 Manutenibilidade · ASR02 Escalabilidade do ranking · ASR03 Complexidade operacional |
| RPCs | Core em Java 21/Spring Boot · equipe de 6 devs (premissa do case) · banco relacional único · reaproveitar o domínio da AC1 |
| Alternativas | (A) Monólito em Camadas · (B) Monólito Modular · (C) Decomposição seletiva do Ranking em serviço |
| Decisão | Adotar (B): módulos por capacidade (Alunos, Cursos, Matrículas, Conquistas e Ranking) que se comunicam apenas por interfaces públicas, com 1 deploy e 1 banco. O ranking terá modelo de leitura/cache próprio dentro do módulo. |
| Consequências positivas | Regras em um único lugar; testes de domínio passam a proteger o fluxo real; operação continua simples; extração futura mais barata. |
| Consequências negativas / trade-offs | O ranking não escala separado do restante; a disciplina de fronteiras precisa ser garantida por convenção e teste (o compilador não impede tudo); o banco continua compartilhado entre módulos. |
| Gatilhos para revisitar (rumo à opção C) | Ranking com tempo de resposta fora da meta mesmo com cache; necessidade de deploy do ranking em ritmo diferente do Core; carga do ranking exigindo recursos que encarecem a escala do monólito inteiro. |

##### C4 — Container (nível afetado)

A decisão é interna ao Core: a implantação continua com um container de aplicação (`gameeducator-api`) e um banco PostgreSQL, como no `docker-compose` atual. O front web que roda hoje é HTML/CSS/JS estático em `src/main/resources/static`, servido pelo próprio Core. O arquivo `frontend-vue/index.html` é um cliente Vue avulso que chama `localhost:8080` e não faz parte do `docker-compose`. O pgAdmin do `docker-compose` é ferramenta de apoio e não aparece no diagrama.

![C4 Container do GameEducator — estado-alvo após o ADR-001](docs/arquitetura/c4-container-desafio1.png)

*Figura 1 — C4 Container do GameEducator: estado-alvo após o ADR-001. Elementos tracejados são planejados.*

## Endpoints principais

| Método | Rota | Descrição |
|---|---|---|
| GET | `/api/alunos` | Lista alunos |
| GET | `/api/alunos/{id}` | Busca aluno por id |
| POST | `/api/alunos` | Cria aluno |
| GET | `/api/cursos` | Lista cursos |
| POST | `/api/cursos` | Cria curso |
| POST | `/api/matriculas` | Matricula aluno em curso |
| PUT | `/api/matriculas/{id}/concluir` | Conclui matrícula com média final |
| GET | `/api/matriculas/{id}/resgate` | Resgata cursos relacionados (cenário do Felipe) |
| GET | `/api/matriculas/aluno/{alunoId}` | Lista matrículas de um aluno |

Documentação interativa: `/swagger-ui/index.html`.

![Swagger UI](docs/evidencias/swagger.png)

## Como rodar

### Local, com H2 (banco em memória)

```powershell
mvn spring-boot:run "-Dspring-boot.run.profiles=h2"
```

- Aplicação: http://localhost:8080
- Swagger: http://localhost:8080/swagger-ui/index.html
- Console H2: http://localhost:8080/h2-console (JDBC URL `jdbc:h2:mem:gameeducatordb`, usuário `sa`, senha em branco)

![Console H2](docs/evidencias/H2.png)

### Via Docker, com Postgres + pgAdmin

```powershell
docker compose down -v
docker compose up --build
```

- Aplicação: http://localhost:8080
- pgAdmin: http://localhost:5050 (login `admin@admin.com` / senha `admin`)
- Postgres (dentro da rede do compose): host `postgres`, porta `5432`, banco `gameeducator_db`, usuário/senha `postgres`

> Se a porta 5432 já estiver em uso por um Postgres local, altere o mapeamento de portas do serviço `postgres` no `docker-compose.yml` para `"5433:5432"` — a comunicação interna entre os containers continua em `5432`.

| Docker Desktop — containers rodando | pgAdmin — banco Postgres |
|---|---|
| ![Docker Desktop](docs/evidencias/docker-desktop.png) | ![pgAdmin](docs/evidencias/pdAdmin.png) |

## Testes

```powershell
mvn clean verify
start target\site\jacoco\index.html
```

## Planilha

As User Stories e os BDDs completos do grupo também estão detalhados na planilha **"Grupo1 - US e BDD"**, enviada junto com este projeto no Canvas.
