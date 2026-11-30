# Sala Livre — Escopo do projeto

**Versão atual do software** `0.1.0` · **Revisão do escopo** 30/11/2026

## O que é o Sala Livre

O Sala Livre é um sistema de reservas de salas e laboratórios compartilhados. Ele centraliza a agenda de cada espaço para que estudantes, professores ou equipes possam consultar horários ocupados, reservar um período e cancelar uma reserva. Quem administra os espaços pode cadastrar uma sala com nome e capacidade.

O problema principal é evitar que duas pessoas reservem a mesma sala em horários que se cruzam. A evolução do projeto segue três etapas. Primeiro, uma API local com as regras de reserva. Depois, integração com um calendário externo. Por fim, sugestões de horários em linguagem natural com IA.

## Etapa 1 — Sistema de reservas

### O que já foi implementado

| Funcionalidade | Comportamento atual |
| --- | --- |
| Cadastro de salas | Recebe nome e capacidade positiva, gera um identificador UUID e salva os dados. |
| Listagem de salas | Retorna os espaços cadastrados, ordenados por nome. |
| Consulta de agenda | Recebe uma sala e um intervalo, retornando as reservas ativas que se sobrepõem a ele. |
| Criação de reserva | Recebe o nome do responsável, o início e o fim. Confirma a reserva quando o intervalo é válido e está livre. |
| Cancelamento | Marca a reserva como cancelada, preserva seu registro e libera o horário para uma nova reserva. |

O acesso atual é local via HTTP e JSON, com exemplos em PowerShell. Os perfis de administrador e solicitante descrevem os usuários esperados. A aplicação deve ganhar autenticação e permissões antes de ser oferecida a vários usuários pela rede.

### Regras de negócio e respostas da API

- O início de uma reserva deve estar no futuro e o fim deve ser posterior ao início. As datas incluem deslocamento UTC, como `-03:00`, e a agenda trabalha com precisão de microssegundos. Um período inválido recebe HTTP `400`.
- Na mesma sala, uma reserva das 14h às 15h impede outra das 14h30 às 15h30, mas permite uma nova a partir das 15h. Uma sobreposição com reserva ativa retorna HTTP `409`.
- Uma sala inexistente ou um pedido de cancelamento para uma reserva que não pertence à sala retorna HTTP `404`. Repetir um cancelamento válido retorna HTTP `204`.
- A capacidade é um dado do cadastro. A quantidade de pessoas será usada como filtro na etapa de sugestões.

### Arquitetura e dados

O código roda em uma única aplicação Spring Boot. `ReservasApplication` fica no package raiz `br.com.portfolio.reservas` e é o ponto de entrada.

| Package | Responsabilidade | Arquivos |
| --- | --- | --- |
| `controller` | Recebe as chamadas HTTP e delega aos serviços. | `SalaController`, `ReservaController` |
| `service` | Coordena as operações e aplica as regras de negócio. | `SalaService`, `ReservaService` |
| `repository` | Executa consultas SQL parametrizadas via `JdbcTemplate`. | `SalaRepository`, `ReservaRepository` |
| `dto` | Define e valida os dados de entrada da API. | `NovaSala`, `NovaReserva` |
| `model` | Representa os dados de salas e reservas. | `Sala`, `Reserva` |

O banco tem duas tabelas. `salas` registra UUID, nome e capacidade. `reservas` registra UUID, sala, responsável, início, fim e situação do cancelamento. Uma chave estrangeira liga as tabelas, e um índice auxilia a consulta de agenda. A inicialização aplica o arquivo [`schema.sql`](src/main/resources/schema.sql).

A criação e o cancelamento bloqueiam a linha da sala em uma transação. Pedidos para a mesma sala passam em sequência pela regra de conflito. Ao consultar o banco dentro da mesma transação, o segundo pedido consegue detectar a reserva confirmada pelo primeiro.

### Rotas atuais

| Método e rota | Uso |
| --- | --- |
| `POST /api/salas` | Cadastrar uma sala. |
| `GET /api/salas` | Listar as salas. |
| `GET /api/salas/{salaId}/reservas?inicio=...&fim=...` | Consultar reservas ativas no período. |
| `POST /api/salas/{salaId}/reservas` | Criar uma reserva. |
| `DELETE /api/salas/{salaId}/reservas/{reservaId}` | Cancelar uma reserva. |

### Tecnologias e versões atuais

| Tecnologia | Versão | Papel |
| --- | --- | --- |
| Java | **21** como alvo do projeto. Build validado com JDK **24.0.1** | Linguagem e ambiente de execução. |
| Spring Boot | **3.5.16** | Inicialização, configuração, empacotamento e starters Web, JDBC, Validation e Test. |
| Spring Framework | **6.2.19** | Spring MVC para a API, Spring JDBC para SQL e suporte a transações. |
| Apache Tomcat | **10.1.55** | Servidor HTTP embutido. |
| Jackson | **2.21.4** | Leitura e escrita de JSON. |
| Hibernate Validator | **8.0.3.Final** | Validação dos dados de entrada. |
| HikariCP | **6.3.3** | Pool de conexões com o banco. |
| H2 | **2.3.232** | Banco padrão em arquivo e banco em memória nos testes. |
| PostgreSQL JDBC | **42.7.11** | Driver incluído para o perfil `postgres`. A versão do servidor é uma escolha separada, descrita abaixo. |
| Apache Maven e Maven Wrapper | **3.9.12** e **3.3.4** | Gerenciamento de dependências, build e inicialização local. |
| JUnit Jupiter, MockMvc e AssertJ | **5.12.2**, **6.2.19** e **3.27.7** | Testes automatizados, chamadas à API no ambiente de teste e asserções. |

O [`pom.xml`](pom.xml) define a versão `0.1.0` e o identificador Maven `br.com.portfolio:reservas`. O Spring Boot gerencia as versões das bibliotecas da tabela, e a [configuração do Maven Wrapper](.mvn/wrapper/maven-wrapper.properties) fixa a distribuição do Maven.

### Validação e execução

O build passou com **3 testes de integração e zero falhas** usando H2 em memória. Os testes cobriram períodos inválidos, reservas consecutivas, liberação de horário após cancelamento e duas solicitações simultâneas. No último caso, uma solicitação retornou `201` e a outra `409`, e a consulta mostrou apenas uma reserva ativa.

O perfil `postgres` já está configurado por meio de `DB_URL`, `DB_USER` e `DB_PASSWORD`. A validação desse perfil com um servidor PostgreSQL ainda está pendente. A versão **PostgreSQL 17.12** é a base proposta para repetir a suíte e validar a persistência e a concorrência nesse banco antes da primeira integração. [Notas oficiais do PostgreSQL 17.12](https://www.postgresql.org/docs/release/17.12/)

No Windows, `./mvnw.cmd spring-boot:run` inicia a API em `127.0.0.1:8080`. O [README](README.md) traz os comandos de execução e um exemplo completo de cadastro, consulta e cancelamento.

## Etapa 2 — Integração com Google Calendar

A primeira integração proposta é publicar as reservas em um calendário autorizado. Quando uma reserva for confirmada, será criado um evento associado a ela. Quando for cancelada, o evento correspondente será removido. O banco do Sala Livre continuará sendo a referência para decidir se um horário pode ser reservado.

| Tecnologia proposta | Versão | Uso previsto |
| --- | --- | --- |
| Google Calendar API | **v3** | Criar e remover eventos de um calendário autorizado. [Referência da API](https://developers.google.com/workspace/calendar/api/v3/reference) |
| OAuth | **2.0** | Autorizar o acesso ao calendário com consentimento e permissões compatíveis com a integração. [Documentação do Google](https://developers.google.com/identity/protocols/oauth2/web-server) |
| Spring `RestClient` | **6.2.19** na base atual | Fazer chamadas HTTP ao Google usando o cliente do Spring Framework. |
| PostgreSQL | **17.12** como base proposta | Guardar o vínculo entre a reserva e o evento, além da situação da sincronização. |

**Critérios de aceite.** Uma reserva confirmada gera um único evento, inclusive quando uma chamada é repetida após timeout. Um cancelamento remove o evento correspondente. Uma falha temporária no Google deixa a sincronização pendente para nova tentativa, com a reserva preservada no banco. O teste também cobre o caso de cancelamento antes do envio ao Google.

## Etapa 3 — Sugestões de horários com IA

O usuário poderá escrever algo como “Preciso de uma sala para oito pessoas por uma hora amanhã à tarde”. O modelo converterá o pedido em critérios como capacidade, duração e intervalo, usando o fuso configurado. O backend validará esses critérios e consultará a agenda para sugerir opções reais. A criação da reserva continuará passando pela ação de confirmação do usuário e pela mesma verificação de conflito da primeira etapa.

| Tecnologia proposta | Versão | Uso previsto |
| --- | --- | --- |
| OpenAI Responses API | **v1**, `POST /v1/responses` | Receber a solicitação e retornar os critérios em formato estruturado. [Referência da API](https://developers.openai.com/api/reference/resources/responses/methods/create) |
| GPT-5.4 mini | **`gpt-5.4-mini-2026-03-17`** | Interpretar solicitações em português com uma versão fixa do modelo para repetir avaliações. [Documentação do modelo](https://developers.openai.com/api/docs/models/gpt-5.4-mini) |
| Spring `RestClient` e Jackson | **6.2.19** e **2.21.4** na base atual | Chamar o serviço de IA e ler o JSON na aplicação Java. |

**Critérios de aceite.** O assistente sugere somente horários que o backend encontrou na agenda, pede os dados necessários quando a solicitação está incompleta e trata o caso em que não há opções. A avaliação usa exemplos em português cobrindo datas relativas, duração, capacidade, pedidos ambíguos e ausência de disponibilidade. O fluxo normal de reservas continua disponível se o serviço de IA estiver indisponível.

## Entrega de portfólio

A demonstração da primeira etapa consiste em cadastrar uma sala, reservar um horário, tentar uma segunda reserva sobreposta e cancelar a primeira para liberar o intervalo. O caso concorrente é demonstrado pela suíte automatizada. Na evolução, a mesma demonstração pode mostrar a publicação no calendário e uma consulta em linguagem natural resolvida com dados da agenda.

## Histórico do projeto

| Versão | Data | Entrega |
| --- | --- | --- |
| `0.1.0` | 30/11/2026 | Base da API de reservas com regras contra sobreposição, persistência local, perfil PostgreSQL, testes de integração e organização por packages. |

O escopo acompanha cada atualização. Entregas significativas entram em um commit local com a documentação correspondente. Quando a entrega altera a versão do projeto, a mesma versão é registrada neste documento e no `pom.xml`. [Instruções do projeto](AGENTS.md)
