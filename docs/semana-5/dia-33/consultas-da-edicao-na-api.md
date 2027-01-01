# Dia 33 (31/12/2026): consultas da edição na API

## 1. O que foi feito

Os casos de uso 12, 13 e 14 já existiam no service. Hoje ganharam endpoints HTTP, na ordem: desenho, código e teste.

| Caso | Endpoint | Controller | Acesso |
|---|---|---|---|
| 12, classificação | `GET /editions/{editionId}/standings` | `StandingController` | público |
| 13, jogos | `GET /editions/{editionId}/matches` | `MatchController` | público |
| 14, inscrições | `GET /editions/{editionId}/registrations` | `RegistrationController` | organizador da edição |

Com isso, os endpoints dos casos de uso ficaram expostos na API.

## 2. Conceitos usados

**GET.** Método HTTP de consulta. Não altera dados e, aqui, não tem corpo.

**Path variable.** Parte variável da URL, como `{editionId}`. O `@PathVariable` entrega esse valor ao parâmetro do método.

**Header.** Informação enviada junto da requisição, fora da URL e do corpo. O `@RequestHeader("X-Organizer-Id")` lê o id do organizador. É provisório, até a etapa 6.

**`@RequestMapping` na classe.** É um prefixo somado ao caminho de **todos** os métodos da classe.

**`@GetMapping`, `@PostMapping`, `@PatchMapping`.** Ligam um método Java a um método HTTP e a um caminho. Dois métodos podem ter a mesma URL se o método HTTP for diferente, como o `POST` e o `GET` de `/registrations`.

**200 OK.** Sucesso. É o padrão quando o método do controller retorna normalmente.

**Lista vazia.** A edição existe, mas não há itens. É sucesso (200 com `[]`), não erro.

**400 Bad Request.** A requisição está errada: id que não é UUID ou header ausente.

**403 Forbidden.** O pedido foi entendido, mas quem pede não tem permissão.

**404 Not Found.** O recurso pedido não existe.

**UUID.** Identificador usado nas entidades. `abc` não é um UUID.

**GlobalExceptionHandler.** Classe que transforma exceções em respostas de erro.

**ProblemDetail.** Formato do corpo de erro: `status`, `detail`, `instance` e o campo extra `timestamp`.

**Teste de regressão.** Rodar de novo o que já funcionava, depois de uma mudança, para ver se continua funcionando.

## 3. De onde vem cada erro

| Situação | Quem percebe | Exceção | Status |
|---|---|---|---|
| Id `abc` na URL ou no header | Spring, antes de chamar o método | `MethodArgumentTypeMismatchException` | 400 |
| Header ausente | Spring, antes de chamar o método | `MissingRequestHeaderException` | 400 |
| Edição inexistente | Service, ao buscar no banco | `ResourceNotFoundException` | 404 |
| Organizador errado | Service | `NotAllowedException` | 403 |

A verificação `editionId == null` não pega a edição inexistente: nesse caso o id tem um valor válido, e só a busca no banco descobre que ela não existe.

## 4. Caso 12: classificação

### Desenho
- Pública, sem header e sem corpo.
- 200 com a lista (pode ser vazia), 400 para id inválido, 404 para edição inexistente.
- Ordem: total, vitórias, saldo, gols pró e nome. Total = pontos − dedução.

### Código e o problema da rota
A classe tinha `@RequestMapping("/editions/{editionId}/teams/{teamId}/points-deduction")`. Com `@GetMapping("/standings")`, a URL ficaria:

```
/editions/{editionId}/teams/{teamId}/points-deduction/standings
```

A solução foi deixar na classe só o trecho comum:

```java
@RestController
@RequestMapping("/editions/{editionId}")
public class StandingController {

    @PostMapping("/teams/{teamId}/points-deduction")
    // applyPointsDeduction(...)

    @PatchMapping("/teams/{teamId}/points-deduction")
    // correctPointsDeduction(...)

    @GetMapping("/standings")
    public List<StandingResponse> getStanding(@PathVariable UUID editionId) {
        return standingService.findStandingsByEdition(editionId);
    }
}
```

As URLs do `POST` e do `PATCH` não mudaram.

## 5. Caso 13: jogos

### Desenho
- Pública, sem header e sem corpo.
- 200 com a lista (vazia sem calendário), 400 e 404.
- Ordem: rodada (`matchDay`) e, na mesma rodada, nome do mandante.

### Mapeamento
`/matches/{matchId}` e `/editions/{editionId}/matches` só têm a `/` em comum. Por isso o `MatchController` ficou sem `@RequestMapping` na classe, com o caminho completo em cada método.

```java
@PatchMapping("/matches/{matchId}")
// registerMatchResult(...)

@PatchMapping("/matches/{matchId}/score-correction")
// correctMatchResult(...)

@GetMapping("/editions/{editionId}/matches")
public List<MatchResponse> getMatchesByEdition(@PathVariable UUID editionId) {
    return matchService.findMatchesByEditionId(editionId);
}
```

O `matchId` no `MatchResponse` permite descobrir qual jogo usar nos `PATCH`.

## 6. Caso 14: inscrições

### Desenho
- Só o organizador da edição, pelo header `X-Organizer-Id`.
- 200 com a lista, 400, 403 e 404.
- Ordem: status (`APPROVED`, `PENDING`, `REJECTED`) e nome do time.

A ordem é alfabética pelo texto do status, porque ele é gravado como `STRING`.

### Código

```java
@GetMapping
public List<EditionRegistrationResponse> getRegistrationsForEdition(
        @PathVariable UUID editionId,
        @RequestHeader("X-Organizer-Id") UUID organizerId) {
    return registrationService.findRegistrationsByEditionId(editionId, organizerId);
}
```

## 7. Casos de teste e resultados

Todos os status obtidos foram os esperados. No caso 12.1, a ordem também foi confirmada.

### Caso 12 (9 testes)

| # | Requisição | Cenário | Esperado | Obtido |
|---|---|---|---|---|
| 1 | GET standings | Times com resultados | 200, ordem correta | 200, ordem correta |
| 2 | GET standings | Time com dedução | 200 | 200 |
| 3 | GET standings | Aprovados, sem jogos | 200, zerados | 200 |
| 4 | GET standings | Sem aprovados | 200, `[]` | 200 |
| 5 | GET standings | Edição inexistente | 404 | 404 |
| 6 | GET standings | Id `abc` | 400 | 400 |
| 7 | POST points-deduction | Regressão, valor 2 | 200 | 200 |
| 8 | PATCH points-deduction | Regressão, valor 0 | 200 | 200 |
| 9 | GET standings | Depois do caso 8 | 200 | 200 |

### Caso 13 (7 testes)

| # | Requisição | Cenário | Esperado | Obtido |
|---|---|---|---|---|
| 1 | GET matches | Com calendário | 200 | 200 |
| 2 | GET matches | Jogos com e sem placar | 200 | 200 |
| 3 | GET matches | Sem calendário | 200, `[]` | 200 |
| 4 | GET matches | Edição inexistente | 404 | 404 |
| 5 | GET matches | Id `abc` | 400 | 400 |
| 6 | PATCH placar | Regressão, jogo sem placar | 200 | 200 |
| 7 | PATCH score-correction | Regressão, jogo com placar | 200 | 200 |

### Caso 14 (7 testes)

| # | Cenário | Header | Esperado | Obtido |
|---|---|---|---|---|
| 1 | Com inscrições | Dono | 200 | 200 |
| 2 | Sem inscrições | Dono | 200, `[]` | 200 |
| 3 | Edição existente | Outro organizador | 403 | 403 |
| 4 | Edição inexistente | UUID válido | 404 | 404 |
| 5 | Id `abc` na URL | UUID válido | 400 | 400 |
| 6 | Edição existente | Ausente | 400 | 400 |
| 7 | Edição existente | `abc` | 400 | 400 |

## 8. Requisições (.http)

Ajuste a porta se precisar e preencha as variáveis com ids do seu banco.

```http
@baseUrl = http://localhost:8080
@editionId = COLE_AQUI
@editionSemAprovados = COLE_AQUI
@editionSemJogos = COLE_AQUI
@editionSemCalendario = COLE_AQUI
@editionSemInscricoes = COLE_AQUI
@teamId = COLE_AQUI
@organizerId = COLE_AQUI
@outroOrganizerId = COLE_AQUI
@matchSemPlacar = COLE_AQUI
@matchComPlacar = COLE_AQUI
@inexistente = 11111111-2222-3333-4444-555555555555

### 12.1 Classificação com resultados
GET {{baseUrl}}/editions/{{editionId}}/standings

### 12.2 Com dedução (aplique uma dedução antes)
GET {{baseUrl}}/editions/{{editionId}}/standings

### 12.3 Aprovados sem jogos
GET {{baseUrl}}/editions/{{editionSemJogos}}/standings

### 12.4 Sem aprovados
GET {{baseUrl}}/editions/{{editionSemAprovados}}/standings

### 12.5 Edição inexistente
GET {{baseUrl}}/editions/{{inexistente}}/standings

### 12.6 Id inválido
GET {{baseUrl}}/editions/abc/standings

### 12.7 Aplicar dedução
POST {{baseUrl}}/editions/{{editionId}}/teams/{{teamId}}/points-deduction
X-Organizer-Id: {{organizerId}}
Content-Type: application/json

{ "pointsDeduction": 2 }

### 12.8 Corrigir dedução
PATCH {{baseUrl}}/editions/{{editionId}}/teams/{{teamId}}/points-deduction
X-Organizer-Id: {{organizerId}}
Content-Type: application/json

{ "pointsDeduction": 0 }

### 12.9 Classificação depois da correção
GET {{baseUrl}}/editions/{{editionId}}/standings

### 13.1 Jogos da edição
GET {{baseUrl}}/editions/{{editionId}}/matches

### 13.2 Jogos com e sem placar
GET {{baseUrl}}/editions/{{editionId}}/matches

### 13.3 Sem calendário
GET {{baseUrl}}/editions/{{editionSemCalendario}}/matches

### 13.4 Edição inexistente
GET {{baseUrl}}/editions/{{inexistente}}/matches

### 13.5 Id inválido
GET {{baseUrl}}/editions/abc/matches

### 13.6 Registrar placar
PATCH {{baseUrl}}/matches/{{matchSemPlacar}}
X-Organizer-Id: {{organizerId}}
Content-Type: application/json

{ "homeScore": 2, "awayScore": 1 }

### 13.7 Corrigir placar
PATCH {{baseUrl}}/matches/{{matchComPlacar}}/score-correction
X-Organizer-Id: {{organizerId}}
Content-Type: application/json

{ "homeScore": 1, "awayScore": 1 }

### 14.1 Inscrições
GET {{baseUrl}}/editions/{{editionId}}/registrations
X-Organizer-Id: {{organizerId}}

### 14.2 Sem inscrições
GET {{baseUrl}}/editions/{{editionSemInscricoes}}/registrations
X-Organizer-Id: {{organizerId}}

### 14.3 Outro organizador
GET {{baseUrl}}/editions/{{editionId}}/registrations
X-Organizer-Id: {{outroOrganizerId}}

### 14.4 Edição inexistente
GET {{baseUrl}}/editions/{{inexistente}}/registrations
X-Organizer-Id: {{organizerId}}

### 14.5 Id inválido na URL
GET {{baseUrl}}/editions/abc/registrations
X-Organizer-Id: {{organizerId}}

### 14.6 Sem header
GET {{baseUrl}}/editions/{{editionId}}/registrations

### 14.7 Header inválido
GET {{baseUrl}}/editions/{{editionId}}/registrations
X-Organizer-Id: abc
```

## 9. Ponto de partida de amanhã

1. Confirmar com `git log --oneline` os commits dos casos 12, 13 e 14 (e dos casos 9 e 11).
2. Começar a etapa 6 (Segurança: JWT e perfis) pelo planejamento, sem código.
3. Pensar: o que impede alguém de enviar o `X-Organizer-Id` de outro organizador?

Pendências anteriores: aprovações simultâneas podem passar do `seatLimit`, dialeto SQL do IntelliJ e documentação antiga do total de pontos.
