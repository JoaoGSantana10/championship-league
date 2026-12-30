# Dia 32 (30/12/2026): calendário, placar e dedução de pontos na API

Etapa 5 do championship-league. Casos de uso 7, 8, 9 e 11 expostos por HTTP.

## 1. Resumo

| Caso | Requisição | Sucesso | Commit |
|---|---|---|---|
| 7. Gerar calendário | `POST /editions/{editionId}/calendar` | 201 sem corpo | conferir no `git log` |
| 8. Registrar placar | `PATCH /matches/{matchId}` | 200 | feito |
| 9. Corrigir placar | `PATCH /matches/{matchId}/score-correction` | 200 | **a confirmar** |
| 11. Aplicar punição | `POST /editions/{editionId}/teams/{teamId}/points-deduction` | 200 | **a confirmar** |
| 11. Corrigir punição | `PATCH` na mesma rota | 200 | **a confirmar** |

O caso 10 (atualizar classificação) não tem endpoint: o recálculo acontece dentro do registrar e do corrigir placar.

> As requisições abaixo foram montadas a partir do desenho e do código. Troque os `{{...}}` por ids reais.

## 2. Termos usados

- **Recurso:** a "coisa" que a URL nomeia (partida, calendário, punição).
- **Método HTTP:** a ação sobre o recurso. `POST` cria ou executa algo (repetir pode mudar o resultado). `PATCH` altera parte de algo que existe.
- **Path variable:** trecho variável da URL, como `{matchId}`.
- **Header:** dado que acompanha a requisição fora do corpo. `X-Organizer-Id` diz quem está agindo, provisoriamente, até a etapa 6 (JWT).
- **Body:** o JSON enviado.
- **DTO:** objeto que só transporta dados entre camadas; aqui, `record`.
- **Status:** 200 deu certo; 201 criado; 400 requisição inválida; 403 sem permissão; 404 não encontrado; 409 conflita com o estado atual; 500 erro interno.
- **ProblemDetail:** formato padrão do corpo de erro, com `status`, `detail`, `instance` e o campo extra `timestamp`.
- **Handler:** método do `GlobalExceptionHandler` que transforma uma exceção em resposta HTTP.
- **Idempotência:** repetir a requisição deixa o mesmo estado.

## 3. Caso 7: gerar calendário

```http
POST http://localhost:8080/editions/{{editionId}}/calendar
X-Organizer-Id: {{organizerId}}
Content-Type: application/json

{
  "firstMatchDate": "{{data depois do fim das inscrições}}",
  "matchIntervalDays": 7
}
```

- O `editionId` vai na URL, o organizador no header e os dois dados no corpo (`CreateCalendarBody`).
- `firstMatchDate` é `LocalDateTime` e precisa ser depois do fim das inscrições (400).
- `matchIntervalDays` é `int`. Se faltar, o 400 vem da leitura do corpo, antes do service.
- Erros: 400, 403, 404 e 409.
- **Testes:** 17 casos, todos como esperado (a lista item a item não ficou registrada). Com 2 times aprovados, o banco ficou com 1 partida.

## 4. Caso 8: registrar placar

```http
PATCH http://localhost:8080/matches/{{matchId}}
X-Organizer-Id: {{organizerId}}
Content-Type: application/json

{ "homeScore": 3, "awayScore": 1 }
```

Resposta (`MatchResultResponse`): `matchId`, `editionId`, `homeTeamId`, `awayTeamId`, `homeScore`, `awayScore`, `matchDay`, `matchDate`.

### Decisões
- **PATCH e 200:** a partida já existe; só o placar muda.
- **`Integer` no corpo:** campo ausente vira `null` e o service recusa. Um `int` não guarda `null` e poderia assumir 0, dependendo da configuração da leitura do JSON.
- **Placar negativo:** o service lança `BadRequestException`; a `InvalidDataException` da entidade é a segunda barreira.
- **Código:** `MatchController`, `UpdateMatchScoresBody` e o já existente `registerMatchResult`.

### Ordem no service
1. Placares nulos (400) e negativos (400).
2. Ids nulos (400).
3. Partida existe (404).
4. Organizador da edição (403).
5. Partida ainda sem placar (409).
6. Grava o placar e recalcula a classificação dos dois times, na mesma transação.

### Casos de teste

| # | Caso | Esperado | Obtido |
|---|---|---|---|
| 1 | Sem o header | 400 | 400 |
| 2 | Header que não é UUID | 400 | 400 |
| 3 | `/matches/abc` | 400 | 400 |
| 4 | Sem corpo | 400 | 400 |
| 5 | JSON quebrado | 400 | 400 |
| 6 | `"homeScore": "abc"` | 400 | 400 |
| 7 | Sem `homeScore` | 400 | 400 |
| 8 | Sem `awayScore` | 400 | 400 |
| 9 | Placar negativo | 400 | 400 |
| 10 | Partida inexistente | 404 | 404 |
| 11 | Outro organizador | 403 | 403 |
| 12 | 3 a 1 | 200 | 200 |
| 13 | Classificação | dois times atualizados | conferido |
| 14 | Registrar de novo | 409 | 409 |

Classificação depois do 3 a 1: mandante com 3 pontos, 1 vitória, 3 gols pró e 1 sofrido; visitante com 0 pontos, 1 derrota, 1 gol pró e 3 sofridos.

## 5. Ajuste na consulta dos jogos

O cliente não tinha como descobrir o id da partida. O `MatchResponse` ganhou `UUID matchId`, preenchido com `match.getId()` no `findMatchesByEditionId`. O valor só aparecerá em JSON quando o `GET` dos jogos for criado. Para testar hoje, o id veio do banco:

```sql
SELECT BIN_TO_UUID(id) AS match_id, matches.* FROM matches;
```

## 6. Caso 9: corrigir placar

```http
PATCH http://localhost:8080/matches/{{matchId}}/score-correction
X-Organizer-Id: {{organizerId}}
Content-Type: application/json

{ "homeScore": 1, "awayScore": 1 }
```

- **Rota separada:** deixa a intenção explícita. Um registro repetido por engano continua dando 409, sem sobrescrever nada.
- **Nome:** substantivo, minúsculas e hífen.
- **Reaproveitado:** `UpdateMatchScoresBody`. Resposta `CorrectMatchResultResponse`, com os mesmos campos do registro.
- **409 invertido:** aqui ele ocorre quando a partida **não tem** placar.

| # | Caso | Esperado | Obtido |
|---|---|---|---|
| 1 | Sem o header | 400 | 400 |
| 2 | Header que não é UUID | 400 | 400 |
| 3 | `matchId` que não é UUID | 400 | 400 |
| 4 | Sem corpo | 400 | 400 |
| 5 | JSON quebrado | 400 | 400 |
| 6 | Tipo errado | 400 | 400 |
| 7 | Sem `homeScore` | 400 | 400 |
| 8 | Sem `awayScore` | 400 | 400 |
| 9 | Placar negativo | 400 | 400 |
| 10 | Partida inexistente | 404 | 404 |
| 11 | Outro organizador | 403 | 403 |
| 12 | Correção para 1 a 1 | 200 | 200 |
| 13 | Classificação | recalculada | 1 jogo, 1 empate, 1 ponto, 1 a 1 em gols |
| 14 | Partida sem placar | 409 | 409 |

A vitória anterior sumiu em vez de somar: a classificação é **recalculada** a partir dos jogos.

## 7. Dúvida: "a tabela está fora de ordem"

A tabela `standings` só guarda números. Não há coluna de posição, e sem `ORDER BY` o banco não garante ordem. A classificação é montada no `findStandingsByEdition`: pontos após a dedução, vitórias, saldo, gols pró e nome; posição = índice + 1. Não era erro, faltava expor a consulta.

## 8. Caso 11: dedução de pontos

```http
### Aplicar (soma)
POST http://localhost:8080/editions/{{editionId}}/teams/{{teamId}}/points-deduction
X-Organizer-Id: {{organizerId}}
Content-Type: application/json

{ "pointsDeduction": 2 }

### Corrigir (substitui)
PATCH http://localhost:8080/editions/{{editionId}}/teams/{{teamId}}/points-deduction
X-Organizer-Id: {{organizerId}}
Content-Type: application/json

{ "pointsDeduction": 1 }
```

Resposta: `editionId`, `teamId`, `pointsDeduction`, `pointsAfterDeduction`.

- **Mesma rota, métodos diferentes:** `POST` acumula; `PATCH` troca o valor e é idempotente.
- **Zero:** recusado no `POST`; aceito no `PATCH`, para remover a punição.
- **Código:** `StandingController` e `UpdatePointsDeductionBody(Integer pointsDeduction)`.
- **Cuidado:** há três `UUID` seguidos no request (`editionId`, `teamId`, `organizerId`); trocar a ordem compila.

### Casos de erro

| # | Caso | Método | Esperado | Obtido |
|---|---|---|---|---|
| 1 | Sem o header | ambos | 400 | 400 |
| 2 | Header que não é UUID | ambos | 400 | 400 |
| 3 | Id da URL que não é UUID | ambos | 400 | 400 |
| 4 | Sem corpo, JSON quebrado ou tipo errado | ambos | 400 | 400 |
| 5 | `{}` | ambos | 400 | 400 |
| 6 | Valor negativo | ambos | 400 | 400 |
| 7 | Edição ou time inexistente | ambos | 404 | 404 |
| 8 | Outro organizador | ambos | 403 | 403 |
| 9 | Valor 0 | `POST` | 400 | 400 |

### Sequência (time com 1 ponto em jogos)

| # | Requisição | Status | Punição | Total |
|---|---|---|---|---|
| 10 | `POST` 2 | 200 | 2 | -1 |
| 11 | `POST` 2 | 200 | 4 | -3 |
| 12 | `PATCH` 1 | 200 | 1 | 0 |
| 13 | `PATCH` 1 | 200 | 1 | 0 |
| 14 | `PATCH` 0 | 200 | 0 | 1 |

Total = `points` - `pointsDeduction`. A punição é guardada à parte, sem alterar os pontos dos jogos.

## 9. Ponto de partida

1. Confirmar os commits dos casos 9 e 11.
2. Desenhar o `GET` da classificação (caso 12): rota, acesso, status, resposta e erros.
3. Depois, os `GET` dos jogos (13) e das inscrições (14).
