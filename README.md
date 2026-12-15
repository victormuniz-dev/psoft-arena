# Arena – Avaliação de Soluções de Projeto de Software

![Diagrama de classes UML do modelo de domínio](/uml_dominio_arena_etapa4.png)

## Sobre o projeto

O **PSoft Arena** (`br.com.psoft.arena`) é uma plataforma para submissão e avaliação de soluções de problemas de projeto de software orientado a objetos. O **professor** cadastra problemas, estratégias de avaliação, turmas, atividades e modelos de LLM. Os **estudantes** submetem soluções em **Java** e acompanham o processamento e os resultados das avaliações.

A avaliação é feita automaticamente, **sem executar o código submetido**, por meio de **análise estática** e de **APIs externas de LLM**.

## Equipe

| US | Funcionalidade | Responsável |
|----|----------------|-------------|
| US6 | Criação de atividades | Matheus Costa Chaves |
| US7 | Consulta de atividades | Lucas Ricardo Silva |
| US8 | Submissão de soluções | Mateus Henrique Lima Arruda |
| US9 | Acompanhamento da submissão | Erick Henrique Amorim da Silva |
| US10 | Avaliação da solução | João Victor Muniz Cabral |
| US11 | Consulta do resultado da avaliação | Matheus Costa Chaves |
| US12 | Reprocessamento de submissões | Lucas Ricardo Silva |
| US13 | Histórico de submissões | Mateus Henrique Lima Arruda |
| US14 | Consulta das submissões de uma atividade | Erick Henrique Amorim da Silva |
| US15 | Desempenho em uma atividade | João Victor Muniz Cabral |
| US16 | Desempenho do estudante na turma | Matheus Costa Chaves |
| US17 | Consulta de ranking | Lucas Ricardo Silva |
| US18 | Cadastro e configuração de modelos de LLM | Mateus Henrique Lima Arruda |
| US19 | Feedback sobre a avaliação | Erick Henrique Amorim da Silva |
| US20 | Exportação de resultados | João Victor Muniz Cabral |

As US1 a US5 (problemas, estudantes, estratégias, turmas e associação de estudantes às turmas) já estavam concluídas quando as US6 a US20 foram desenvolvidas.

## Funcionalidades por User Story

### Cadastros e organização (US1 a US5)

#### US1 – Cadastro de Problemas

O professor cadastra problemas de projeto de software para disponibilizá-los depois em atividades para as suas turmas.

- Campos mínimos: título, descrição, requisitos funcionais, requisitos de projeto e status.
- O problema é criado com status **Ativo**.
- O professor pode consultar e editar problemas.
- O professor pode **desativar** um problema, que passa ao status **Inativo**; problemas inativos não podem ser associados a novas atividades.
- Só é possível **remover** um problema que ainda não foi usado em nenhuma atividade; problemas já utilizados não podem ser removidos.

#### US2 – Cadastro de Estudantes

O professor cadastra estudantes para que eles possam participar das atividades da plataforma.

- Campos mínimos: nome, matrícula e e-mail.
- A **matrícula** identifica o estudante de forma única.
- O professor pode criar, consultar e editar estudantes.

#### US3 – Cadastro de Estratégias de Avaliação

O professor cadastra estratégias de avaliação para definir diferentes formas de analisar as soluções submetidas.

- Tipos de estratégia: **Code Smells**; **Baixo Acoplamento, Alta Coesão e Princípios** (programe para uma interface e use herança com moderação); e **Aplicação de Padrões de Projeto**.
- Campos: nome, tipo, descrição e **prompt de avaliação**, que orienta a avaliação feita pela estratégia.
- O professor pode definir e alterar o prompt de cada estratégia.
- Podem existir várias estratégias do mesmo tipo, com prompts diferentes, e uma mesma estratégia pode ser usada em várias atividades.

#### US4 – Cadastro de Turmas

O professor cadastra turmas para organizar os estudantes que participarão das atividades.

- Campos mínimos: nome, código, período letivo, professor responsável e status.
- A turma é criada com status **Ativa**.
- O professor pode consultar e editar as suas turmas.
- O professor pode **encerrar** uma turma, que passa ao status **Encerrada**; turmas encerradas continuam disponíveis para consulta do histórico, mas não recebem novas associações de estudantes nem novas atividades.

#### US5 – Associação de Estudantes às Turmas

O professor associa estudantes às suas turmas para definir quem poderá participar das atividades.

- O professor pode adicionar e remover estudantes de uma turma.
- Somente turmas **ativas** recebem novas associações.
- Um estudante pode participar de várias turmas, e uma turma pode ter vários estudantes (relação muitos-para-muitos).
- A mesma associação entre estudante e turma não pode se repetir.
- Apenas estudantes associados à turma podem participar das atividades dela.

### Atividades e submissões (US6 a US9)

- **US6 – Criação de atividades:** associada a uma **turma ativa**, um **problema ativo**, **uma** estratégia e um **LLM padrão** (nome do modelo, URL da API e chave armazenada de forma segura). Tem título, descrição, prazo e status; criada como **Aberta** e, ao ser encerrada, passa a **Concluída** e deixa de aceitar submissões.
- **US7 – Consulta de atividades:** o estudante vê apenas as atividades das turmas em que está, com título, turma, problema, descrição, requisitos, estratégia, prazo e status. Atividades concluídas continuam consultáveis.
- **US8 – Submissão de soluções:** código em **Java**, associado ao estudante, à atividade e à data e hora. Cada nova submissão é uma **nova versão**; só estudantes da turma submetem, e só em atividades abertas. A submissão nasce como **Submetida** e o estudante é informado do recebimento.
- **US9 – Acompanhamento da submissão:** estados **Submetida → Em fila → Processando → Concluída** ou **Falha**, com consulta do estado atual, **histórico de mudanças de estado** e **notificação** a cada mudança (impressa no terminal). O processamento é **assíncrono**, por uma **fila centralizada**.

### Avaliação e resultados (US10 e US11)

- **US10 – Avaliação da solução:** uma única avaliação final por submissão, baseada nos requisitos funcionais e de projeto do problema e no prompt da estratégia, por **análise estática**. Com múltiplos LLMs, todos avaliam a mesma submissão; o resultado de cada modelo é registrado e compõe a avaliação final. A avaliação concluída traz **nota de 0 a 10**, **evidências** e **justificativa**, e resulta em **Falha** se algum modelo não responder, a API retornar erro, houver falha de comunicação ou qualquer erro impedir um resultado válido.
- **US11 – Consulta do resultado da avaliação:** o estudante vê **nota, justificativa, evidências e situação** apenas das próprias submissões, associadas à submissão correspondente e **somente após a conclusão da avaliação**. Ele é **notificado** quando o resultado fica disponível.

### Reprocessamento, histórico e acompanhamento do professor (US12 a US15)

- **US12 – Reprocessamento de submissões:** o professor reprocessa **somente submissões em Falha**, com o **mesmo código-fonte**, **sem criar nova submissão**. A submissão volta ao estado **Em fila**, o histórico das tentativas é preservado e as novas mudanças de estado geram notificações ao estudante.
- **US13 – Histórico de submissões:** o estudante consulta, só das próprias submissões, atividade, turma, data e hora, versão, status e nota (quando disponível), da mais recente para a mais antiga, e os detalhes de uma submissão específica. O histórico não se perde quando uma nova versão é enviada.
- **US14 – Submissões de uma atividade:** o professor vê as submissões dos estudantes da turma da atividade (estudante, data e hora, versão, status e nota), com **filtro por status** e detalhes e resultado de cada uma. Não acessa atividades de turmas pelas quais não é responsável.
- **US15 – Desempenho em uma atividade:** disponível **somente para atividades concluídas**. O resumo traz quantidade de estudantes, quantos submeteram, avaliações concluídas, **média, maior e menor nota**; também há a lista individual e o detalhe (nota e resultado da avaliação) de cada estudante.

### Desempenho, ranking, modelos de LLM, feedback e exportação (US16 a US20)

- **US16 – Desempenho do estudante na turma:** o estudante consulta o próprio desempenho em uma turma. Para cada atividade da turma, vê a **quantidade de submissões**, a **situação da última submissão** e a **nota**, quando disponível. Há também indicadores gerais: **média, maior e menor nota** e **quantidade de atividades avaliadas**. Um estudante só consulta o seu próprio desempenho. Implementada em `DesempenhoEstudanteTurmaController`, `DesempenhoEstudanteTurmaService` e `DesempenhoEstudanteTurmaServiceImpl`, com consultas em lote por projeções (`SubmissaoResumoProjection` e `AvaliacaoNotaProjection`).
- **US17 – Consulta de ranking:** ranking de uma **atividade** ou de uma **turma**, com **posição, estudante e pontuação** e tratamento consistente de empates. Estudantes consultam os rankings das turmas em que estão, e professores, os das turmas pelas quais são responsáveis. Implementada em `RankingController` e `RankingServiceImpl`, com `RankingResponseDto`, `ItemRankingDto` e `PontuacaoEstudanteDto`.
- **US18 – Cadastro e configuração de modelos de LLM:** o professor **cadastra, consulta, edita e remove** modelos de LLM (nome, URL da API e chave de acesso). A **chave nunca aparece nas consultas**. Um modelo cadastrado pode ser usado em **várias atividades**, e o professor pode adicionar **modelos adicionais** a uma atividade (escolhidos entre os cadastrados) ou removê-los sem apagar o modelo do cadastro. O **LLM padrão** definido na criação da atividade permanece identificado como padrão. Com múltiplos modelos, todos avaliam a mesma submissão; o resultado e as **falhas de cada modelo** (sem resposta, erro da API ou falha de comunicação) são registrados separadamente, e a falha de qualquer um impede a conclusão da avaliação. Implementada com `ModeloLlmModel`, `TentativaLlmModel`, `TipoFalhaLlm`, `UrlApiLlm`, `ModeloLlmController`, `ConfiguracaoLlmController`, `ModeloLlmService`, `ConfiguracaoLlmService` e `RegistroTentativaLlmService`.
- **US19 – Feedback sobre a avaliação:** após a avaliação ser concluída, o estudante envia um **feedback** com **comentário** e **posição** (concordância ou discordância) sobre o resultado. O feedback fica associado à avaliação, o estudante consulta o que enviou, o professor consulta os feedbacks dos estudantes de suas turmas e o **histórico** é mantido. Implementada com `FeedbackModel`, `PosicaoFeedback`, `FeedbackService`, `FeedbackServiceImpl`, `FeedbackEstudanteController` e `FeedbackProfessorController`.
- **US20 – Exportação de resultados:** o professor exporta, em **CSV**, os resultados de uma **atividade** ou de uma **turma**, apenas das turmas pelas quais é responsável. O arquivo traz **estudante, matrícula, atividade, quantidade de submissões, última submissão, status e nota**, com uma linha por estudante e por atividade. Estudantes sem submissão aparecem com quantidade 0, status "Sem submissão" e demais campos vazios; a nota só aparece quando a última submissão está concluída e avaliada, e fica vazia (nunca zero) caso contrário.

## Endpoints informados pelo grupo

| Método | Rota | US | Descrição |
|--------|------|----|-----------|
| GET | `/submissoes/{id}/avaliacao` | US10 | Avaliação de uma submissão |
| GET | `/estudantes/{estudanteId}/historico-submissoes` | US13 | Histórico do estudante, da mais recente para a mais antiga |
| GET | `/estudantes/{estudanteId}/historico-submissoes/{submissaoId}` | US13 | Detalhe de uma submissão |
| GET | `/atividades/{id}/desempenho` | US15 | Resumo do desempenho da turma |
| GET | `/atividades/{id}/desempenho/estudantes` | US15 | Lista individual de desempenho |
| GET | `/atividades/{id}/desempenho/estudantes/{estudanteId}` | US15 | Nota e resultado de um estudante |
| GET | `/professores/{professorId}/atividades/{atividadeId}/resultados/exportacao` | US20 | Exporta em CSV os resultados de uma atividade |
| GET | `/professores/{professorId}/turmas/{turmaId}/resultados/exportacao` | US20 | Exporta em CSV os resultados de uma turma |

## Decisões de projeto

- **Padrão State** para o ciclo de vida da submissão (`EstadoSubmissao` e suas implementações), criadas por `EstadoSubmissaoFactory`. O reprocessamento da US12 usa esse mesmo mecanismo: de `EstadoFalha`, a submissão retorna a **Em fila**.
- **Processamento assíncrono** com fila centralizada (`FilaSubmissao`, `SubmissaoProcessador` e `AsyncConfig`); transições e histórico ficam em `SubmissaoTransicaoService` e `HistoricoStatusSubmissao`.
- **Notificações persistidas** em `Notificacao`, ligadas ao estudante e à submissão, geradas nas mudanças de estado (US9, US12) e quando o resultado fica disponível (US11).
- **Cliente de LLM abstraído** por `LLMClient` (`GrokClient` como implementação HTTP), com `PromptBuilder` e `CalculadoraNotaFinal`; a chave de API é tratada por `CriptografiaService`.
- **Exceções de avaliação** baseadas em `AvaliacaoFalhaException`, que levam a submissão ao estado **Falha**; o acesso indevido do professor gera `AcessoNegadoException`, e o `GlobalExceptionHandler` converte as exceções de negócio em respostas HTTP (404 e 422, entre outras).
- **Consultas em lote** nos repositórios (histórico, últimas versões por atividade, avaliações por submissão e turma com estudantes) para evitar o problema N+1.
- **Desempenho (US15):** vale a **última versão** de cada estudante; média, maior e menor nota consideram só avaliações concluídas e ficam **nulas** (não zero) quando não há nenhuma. As notas usam `BigDecimal` com 2 casas decimais, calculadas por `CalculadoraEstatisticasDesempenho`.
- **Desempenho do estudante (US16):** os resumos das submissões vêm de uma única consulta por projeção (`SubmissaoResumoProjection`), sem carregar o código-fonte, e as notas de `AvaliacaoNotaProjection`.
- **Modelos de LLM (US18):** o cadastro do modelo (`ModeloLlm`) é separado da configuração por atividade (`ConfiguracaoLlm`), o que permite reutilizar um modelo em várias atividades e removê-lo de uma atividade sem apagá-lo do cadastro. Cada chamada a um modelo é registrada em `TentativaLlm`, com o tipo de falha em `TipoFalhaLlm`.
- **Feedback (US19):** associado à avaliação, com `PosicaoFeedback` para concordância ou discordância, e histórico preservado.
- **Exportação (US20):**
  - `GeradorCsv` é uma classe pura, sem acesso a banco, que gera o texto do arquivo.
  - Formato: separador `;`, UTF-8 com BOM (para o Excel abrir os acentos corretamente), nota com vírgula decimal e última submissão em `yyyy-MM-dd HH:mm:ss`.
  - Segurança: textos que começam com `=`, `+`, `-` ou `@` recebem o prefixo `'` para evitar injeção de fórmulas, e a resposta usa `Cache-Control: no-store`, porque o arquivo contém dados pessoais.
  - Acesso: reaproveita a regra da US14 (professor inexistente gera 404; professor que não é responsável pela turma gera 403).
  - Dados: a query `findResumosParaExportacao` do `SubmissaoRepository` usa uma projeção sem o código-fonte, e `NotasSubmissaoConsulta` busca as notas em lote, podendo ser compartilhado com a US14.
- **Arquitetura em camadas:** `Controller → Service → Repository`, com DTOs de entrada e saída, classes `Model` para o domínio e padrão de interface com `Impl` nos serviços de consulta.

## Tecnologias

- Java e Spring Boot 4
- Spring Data JPA / Hibernate e Lombok
- Maven
- API pública do Grok para a avaliação por LLM
- JUnit, Mockito e Spring Boot Test (testes unitários, de camada web e de integração)

## Como executar

Pré-requisitos: JDK 17 ou superior e Maven.

```bash
# executar os testes
mvn test

# subir a aplicação
mvn spring-boot:run
```

Os modelos de LLM e as chaves de API são cadastrados pelo professor (US18) e escolhidos em cada atividade, então não há chave global para configurar.
