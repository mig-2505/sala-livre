# Sala Livre

API REST em Java 21 e Spring Boot para cadastrar salas, buscar horários livres e criar, cancelar ou encerrar reservas. A persistência usa Spring Data JPA e Hibernate ORM. Na inicialização, o Spring aplica o `schema.sql` e o Hibernate valida o esquema.

## Executar localmente

Com JDK 21 ou superior, execute no PowerShell:

```powershell
.\mvnw.cmd spring-boot:run
```

No Linux ou macOS, execute `./mvnw spring-boot:run`. Na primeira execução, o Maven Wrapper baixa o Maven e as dependências. A API escuta em `http://127.0.0.1:8080` e usa H2 com persistência na pasta `data/`.

## Experimentar a API

### Buscar salas em português

Para ativar o assistente da versão 0.5.0, crie uma chave nas [configurações da OpenAI API](https://platform.openai.com/api-keys). Preencha as linhas abaixo no arquivo `secrets.local.properties` ao lado do `pom.xml` e reinicie a aplicação a partir dessa pasta. A plataforma de API tem faturamento próprio.

```properties
OPENAI_ENABLED=true
OPENAI_API_KEY=chave-ficticia
```

O modelo padrão é `gpt-5.4-mini-2026-03-17`. Use `OPENAI_MODEL` se precisar configurar outro modelo compatível com Responses API e saídas estruturadas.

No Postman, envie um `POST http://127.0.0.1:8080/api/assistente/disponibilidade` com **Body → raw → JSON**:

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

Em outro terminal PowerShell, cadastre uma sala e faça uma reserva para amanhã:

```powershell
$base = 'http://127.0.0.1:8080/api/salas'
$sala = Invoke-RestMethod -Method Post -Uri $base -ContentType 'application/json' -Body '{"nome":"Laboratório 01","capacidade":20}'
$agenda = "$base/$($sala.id)/reservas"
$inicio = [DateTimeOffset]::UtcNow.AddDays(1)
$fim = $inicio.AddHours(1)
$dados = @{
    responsavel = 'Marina'
    inicio = $inicio.ToString('o')
    fim = $fim.ToString('o')
} | ConvertTo-Json
$reserva = Invoke-RestMethod -Method Post -Uri $agenda -ContentType 'application/json' -Body $dados
$reserva
```

Consultar os horários ocupados nesse período e cancelar a reserva:

```powershell
$inicioConsulta = [uri]::EscapeDataString($inicio.ToString('o'))
$fimConsulta = [uri]::EscapeDataString($fim.ToString('o'))
Invoke-RestMethod -Uri "${agenda}?inicio=$inicioConsulta&fim=$fimConsulta"
Invoke-RestMethod -Method Delete -Uri "$agenda/$($reserva.id)"
```

| Método e rota | Resultado |
| --- | --- |
| `POST /api/salas` | Cadastra uma sala com `nome` e `capacidade`. |
| `GET /api/salas` | Lista as salas cadastradas. |
| `GET /api/salas/disponiveis?inicio=...&fim=...&capacidadeMinima=...` | Lista as salas livres durante todo o intervalo e com a capacidade solicitada ou maior. |
| `GET /api/salas/{salaId}/reservas?inicio=...&fim=...` | Lista as reservas ativas que cruzam o período informado. |
| `POST /api/salas/{salaId}/reservas` | Cria uma reserva com `responsavel`, `inicio` e `fim`. |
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

A API é de uso local. Em uma versão para vários usuários, o encerramento deve ser autorizado com base na conta vinculada à reserva.

## Respostas de erro

Erros da API usam `application/problem+json`, com `status` e `detail`. Quando a validação do corpo encontra campos inválidos, a propriedade `erros` lista o `campo` e a `mensagem` de cada violação.

| HTTP | Caso |
| --- | --- |
| `400` | JSON inválido, campo inválido, UUID ou data malformados, parâmetro obrigatório ausente ou período inválido. |
| `404` | Sala, reserva da sala ou rota inexistente. |
| `405` | Método HTTP incompatível com a rota. |
| `409` | Horário sobreposto a uma reserva ativa, ou ação incompatível com a situação ou o prazo de encerramento. |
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
