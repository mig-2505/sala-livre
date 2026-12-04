# Sala Livre

API REST em Java 21 e Spring Boot para cadastrar salas, buscar horários livres e criar, cancelar ou encerrar reservas. A persistência usa Spring Data JPA e Hibernate ORM. Na inicialização, o Spring aplica o `schema.sql` e o Hibernate valida o esquema.

## Executar localmente

Com JDK 21 ou superior, execute no PowerShell:

```powershell
.\mvnw.cmd spring-boot:run
```

No Linux ou macOS, execute `./mvnw spring-boot:run`. Na primeira execução, o Maven Wrapper baixa o Maven e as dependências. A API escuta em `http://127.0.0.1:8080` e usa H2 com persistência na pasta `data/`.

## Experimentar a API

### Criar o primeiro administrador

A partir da versão 0.6.0, reservas e o assistente usam login por sessão. Para criar o primeiro administrador, acrescente estas linhas ao `secrets.local.properties` local e substitua os exemplos. Escolha uma senha com pelo menos 12 caracteres e até 72 bytes em UTF-8.

```properties
SALA_LIVRE_ADMIN_BOOTSTRAP=true
SALA_LIVRE_ADMIN_NOME=Administrador local
SALA_LIVRE_ADMIN_EMAIL=admin@example.test
SALA_LIVRE_ADMIN_SENHA=substitua-por-sua-senha
```

Inicie a aplicação para criar a conta. Se o banco já tiver um administrador, a inicialização pula esse cadastro. Após confirmar o login, retire as quatro linhas do arquivo. A conta e o hash da senha já estarão no banco.

### Entrar pelo Postman

Use sempre o mesmo endereço, `http://127.0.0.1:8080`, e deixe o Postman guardar os cookies.

1. Faça `GET /api/sessao/csrf`. Guarde `headerName` e `token` da resposta.
2. Envie `POST /login` com **Body → x-www-form-urlencoded**, usando as chaves `email` e `password`. Em **Headers**, envie o token usando o nome de cabeçalho retornado. O login bem-sucedido retorna `204`.
3. Faça outro `GET /api/sessao/csrf` após o login. Envie o token novo no cabeçalho de cada `POST`, `PUT` e `DELETE`, junto com a sessão que o Postman mantém.
4. Como administrador, use `POST /api/usuarios` com JSON `{"nome":"Ana","email":"ana@example.test","senha":"senha-de-teste-123"}` para criar uma conta comum. Depois de enviar `POST /logout` com CSRF, volte ao passo 1 para entrar na conta da Ana.

O cookie usa `HttpOnly` e `SameSite=Lax`. Em ambiente servido por HTTPS, configure `SALA_LIVRE_SESSION_COOKIE_SECURE=true`. A configuração padrão escuta apenas na máquina local e aceita HTTP para desenvolvimento.

Para conferir a conta ativa, envie `GET /login/confirmacao` no mesmo endereço usado no login. Use o cookie que o Postman já guardou. O `GET` dispensa token CSRF. Com sessão ativa, a API responde `200 OK` com `{"nome":"Ana","email":"ana@example.test"}`. Sem sessão autenticada, responde `401 Unauthorized` com `{"mensagem":"Login não feito."}`.

### Buscar salas em português

Para ativar o assistente da versão 0.5.0, crie uma chave nas [configurações da OpenAI API](https://platform.openai.com/api-keys). Preencha as linhas abaixo no arquivo `secrets.local.properties` ao lado do `pom.xml` e reinicie a aplicação a partir dessa pasta. A plataforma de API tem faturamento próprio.

```properties
OPENAI_ENABLED=true
OPENAI_API_KEY=chave-ficticia
```

O modelo padrão é `gpt-5.4-mini-2026-03-17`. Use `OPENAI_MODEL` se precisar configurar outro modelo compatível com Responses API e saídas estruturadas.

Com sessão autenticada e cabeçalho CSRF, envie um `POST http://127.0.0.1:8080/api/assistente/disponibilidade` no Postman com **Body → raw → JSON**:

```json
{
  "mensagem": "Qual laboratório está livre amanhã das 14h às 15h para oito pessoas?"
}
```

O assistente interpreta datas no fuso `America/Sao_Paulo`. Com critérios válidos, o servidor consulta o banco e retorna até três opções com identificador da sala, capacidade, início e fim. Também aceita janelas como “uma hora amanhã à tarde para oito pessoas”, com inícios de 15 em 15 minutos. Se faltar alguma informação, envie uma nova pergunta completa com a resposta ao esclarecimento. Para confirmar uma opção, use o endpoint de criação de reservas.

| Resultado | Significado |
| --- | --- |
| `200 ENCONTRADAS` | Há opções na lista. |
| `200 SEM_DISPONIBILIDADE` | Nenhuma sala atende aos critérios. |
| `200 PRECISA_ESCLARECIMENTO` | A pergunta precisa de um dado adicional ou de uma correção. |
| `200 FORA_DO_ESCOPO` | O assistente atende consultas de disponibilidade. |
| `400 Bad Request` | O JSON é inválido ou a mensagem está vazia ou passa de 500 caracteres. |
| `503 Service Unavailable` | O assistente está desabilitado, sem chave ou sem resposta utilizável. A consulta por parâmetros continua disponível. |

### Sincronizar reservas com o Google Calendar

A versão 0.4.0 envia novas reservas a uma agenda do Google. O banco local decide a disponibilidade. A criação e o cancelamento registram a sincronização na mesma transação da reserva. O envio acontece em segundo plano.

Para ativar, crie `secrets.local.properties` ao lado do `pom.xml` e inicie a aplicação a partir dessa pasta. Substitua os valores de exemplo localmente. O Spring também aceita essas chaves como variáveis de ambiente.

```properties
GOOGLE_CALENDAR_ENABLED=true
GOOGLE_CALENDAR_ID=identificador@group.calendar.google.com
GOOGLE_CALENDAR_CLIENT_ID=cliente-ficticio
GOOGLE_CALENDAR_CLIENT_SECRET=segredo-ficticio
GOOGLE_CALENDAR_REFRESH_TOKEN=token-ficticio
```

Autorize a conta proprietária da agenda com o escopo `https://www.googleapis.com/auth/calendar.events.owned`. O backend solicita um access token com o refresh token e o mantém em memória. Guarde o arquivo privado fora de `src/main/resources`.

No Postman, use o cadastro de sala e o POST de reserva abaixo. Aguarde o processamento e confira o nome da sala e o horário na agenda configurada. Envie `DELETE /api/salas/{salaId}/reservas/{reservaId}` e confira a remoção. Uma reserva encerrada mantém seu evento e o relato de problemas fica no Sala Livre.

Para investigar um evento que não apareceu, consulte `resultado`, `tentativas` e `proxima_tentativa` na tabela `sincronizacoes_calendario` pelo ID da reserva. Falhas temporárias recebem nova tentativa com intervalo crescente. Se o Google recusar a renovação do token, corrija as credenciais, reinicie a aplicação e reagende a linha afetada com o comando abaixo, substituindo o UUID de exemplo.

```sql
UPDATE sincronizacoes_calendario
SET proxima_tentativa = CURRENT_TIMESTAMP, resultado = 'PENDENTE'
WHERE reserva_id = '00000000-0000-0000-0000-000000000000'
  AND proxima_tentativa IS NULL AND resultado <> 'CONCLUIDA';
```

### Criar e cancelar uma reserva

No Postman, entre como administrador e envie `POST /api/salas` com `{"nome":"Laboratório 01","capacidade":20}`. Copie o ID retornado. Entre com a conta que fará a reserva e envie `POST /api/salas/{salaId}/reservas` com as datas do intervalo desejado, usando um dia futuro:

```json
{
  "inicio": "2027-01-15T14:00:00-03:00",
  "fim": "2027-01-15T15:00:00-03:00"
}
```

O responsável vem da sessão. Use o ID da resposta para consultar o encerramento ou cancelar a reserva. Para testar o isolamento, tente repeti-los com outra conta comum e depois com a conta que criou a reserva.

| Método e rota | Resultado |
| --- | --- |
| `POST /api/salas` | Cadastra uma sala com `nome` e `capacidade`. Acesso administrativo. |
| `POST /api/usuarios` | Cadastra um usuário comum com `nome`, `email` e `senha`. Acesso administrativo. |
| `GET /api/salas` | Lista as salas cadastradas. |
| `GET /api/salas/disponiveis?inicio=...&fim=...&capacidadeMinima=...` | Lista as salas livres durante todo o intervalo e com a capacidade solicitada ou maior. |
| `GET /api/salas/{salaId}/reservas?inicio=...&fim=...` | Lista reservas ativas do usuário no intervalo. Administradores podem ver todas. |
| `POST /api/salas/{salaId}/reservas` | Cria uma reserva com `inicio` e `fim`, vinculada à conta autenticada. |
| `DELETE /api/salas/{salaId}/reservas/{reservaId}` | Cancela a reserva e libera o horário. |
| `GET /api/salas/{salaId}/reservas/{reservaId}/encerramento` | Consulta a situação e o relato de encerramento. |
| `PUT /api/salas/{salaId}/reservas/{reservaId}/encerramento` | Registra `OK` ou `PROBLEMA` após o término da reserva. |

## Buscar uma sala livre

Para procurar uma sala de pelo menos oito lugares das 14h às 15h, faça um `GET` para `http://127.0.0.1:8080/api/salas/disponiveis` no Postman e preencha **Params**. Substitua a data do exemplo por um dia futuro conforme necessário.

| Parâmetro | Exemplo |
| --- | --- |
| `inicio` | `2026-12-02T14:00:00-03:00` |
| `fim` | `2026-12-02T15:00:00-03:00` |
| `capacidadeMinima` | `8` |

A resposta `200` lista `id`, `nome` e `capacidade`, priorizando as menores salas que atendem ao grupo. Sem opções, a resposta é `200` com `[]`. Os três filtros são obrigatórios, e um filtro inválido retorna `400`. Para reservar uma sala do resultado, use seu `id` em `POST /api/salas/{salaId}/reservas`. A criação confere a disponibilidade novamente e retorna `409` caso outra pessoa tenha ocupado o período.

## Regras da agenda

- Datas e horários incluem um deslocamento UTC, como `Z` ou `-03:00`, e usam precisão de microssegundos. O início da reserva precisa estar no futuro, e o fim deve ser posterior ao início.
- Reservas consecutivas podem compartilhar o instante de fim e início. Reservas ativas com sobreposição na mesma sala retornam HTTP `409`.
- Criação e cancelamento bloqueiam a linha da sala dentro de uma transação. Dessa forma, dois pedidos para a mesma sala passam pela verificação de conflito em sequência, mesmo quando chegam juntos.
- Cancelar novamente a mesma reserva retorna HTTP `204` e preserva o registro cancelado.

## Encerrar uma reserva

A sala fica livre ao término do horário reservado. Nesse momento, o encerramento passa de `AGUARDANDO_FIM` para `PENDENTE`. O responsável tem até 24 horas após o `fim` para enviar uma resposta. No instante em que esse prazo termina, uma reserva pendente passa a `SEM_CONFIRMACAO`.

No Postman, use `GET` na rota de encerramento para consultar o nome da sala, o responsável, `situacao`, `prazoEncerramento` e a resposta registrada. Para encerrar, use `PUT` na mesma rota com um dos corpos abaixo.

```json
{"resultado":"OK"}
```

```json
{"resultado":"PROBLEMA","observacoes":"Faltava um multímetro na bancada 3."}
```

`PROBLEMA` exige uma observação de até 1.000 caracteres. Uma confirmação aceita retorna `200` com a situação `ENCERRADA`, o resultado e `encerradaEm`. Reenviar a mesma confirmação preserva o registro e o horário originais, mesmo após o prazo. O servidor retorna `409` se o primeiro envio ocorrer fora do prazo, se a reserva estiver cancelada ou se o envio tentar substituir um encerramento já registrado. Uma reserva encerrada, inclusive sem confirmação, também retorna `409` ao tentar cancelá-la.

O dono da reserva e administradores podem consultar e registrar o encerramento. As reservas criadas antes da versão 0.6.0 continuam ocupando seus horários. Os detalhes ficam acessíveis à administração, pois esses registros ainda têm somente o nome do responsável.

## Respostas de erro

Erros da API usam `application/problem+json`, com `status` e `detail`. Quando a validação do corpo encontra campos inválidos, a propriedade `erros` lista o `campo` e a `mensagem` de cada violação.

| HTTP | Caso |
| --- | --- |
| `400` | JSON inválido, campo inválido, UUID ou data malformados, parâmetro obrigatório ausente ou período inválido. |
| `401` | Falta uma sessão autenticada ou as credenciais de login são inválidas. |
| `403` | Leia `detail` para distinguir um problema com o token CSRF de uma operação que a conta não pode executar. |
| `404` | Sala, reserva da sala ou rota inexistente. |
| `405` | Método HTTP incompatível com a rota. |
| `409` | E-mail de conta já cadastrado, horário ocupado ou ação incompatível com a situação da reserva. |
| `415` | Tipo de conteúdo incompatível com o endpoint. |
| `503` | Falha temporária de acesso ao banco. |
| `500` | Falha inesperada registrada no servidor. |

## Testes

```powershell
.\mvnw.cmd verify
```

A suíte de integração usa H2 por padrão e cobre concorrência, busca por disponibilidade, horários consecutivos, cancelamento, encerramento e respostas de erro. Para rodar os mesmos testes em PostgreSQL, configure `RESERVAS_TEST_DB_URL` com a URL JDBC de um banco dedicado a testes, configure `DB_USER` e `DB_PASSWORD` e execute `.\mvnw.cmd verify '-Dspring.profiles.active=postgres'`. Os testes gravam dados nesse banco.

## Executar com PostgreSQL

Com um banco PostgreSQL disponível e um usuário com permissão para aplicar o `schema.sql`, incluindo adicionar colunas às tabelas existentes, configure `DB_URL` (URL JDBC), `DB_USER` e `DB_PASSWORD`. Ative o perfil `postgres`:

```powershell
.\mvnw.cmd spring-boot:run '-Dspring-boot.run.profiles=postgres'
```

## Evolução do projeto

1. **Reservas de salas** com cadastro, consulta, busca por disponibilidade, criação, cancelamento e encerramento com relato.
2. **Integrações externas**, como sincronização com calendário ou confirmação por e-mail.
3. **IA**, como sugestões de horários a partir da disponibilidade ou consultas à agenda em linguagem natural.
