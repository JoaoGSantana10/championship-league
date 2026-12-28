# Dia 30 (28/12/2026): endpoints e erros de requisição

Etapa 5. Hoje os casos de uso 1 a 5 ficaram acessíveis por HTTP (o organizador veio do dia 29).

## 1. Endpoints

| Caso | Rota | Header | Corpo | Sucesso |
|---|---|---|---|---|
| 1 Organizador (dia 29) | `POST /organizers` | não | `name` | 201: `id`, `name` |
| 2 Liga | `POST /leagues` | não | `name` | 201: `id`, `name` |
| 3 Edição | `POST /leagues/{leagueId}/editions` | `X-Organizer-Id` | `startOfRegistration`, `endOfRegistration`, `seatLimit` | 201: `id`, `organizerId`, `leagueId`, datas, `seatLimit` |
| 4 Time | `POST /teams` | não | `name` | 201: `id`, `name` |
| 5 Inscrição | `POST /editions/{editionId}/registrations` | `X-Team-Id` | não tem | 201: id da inscrição, `editionId`, `teamId`, `status` |

Os headers de id são **temporários**: na etapa 6 (segurança) a identidade passa a vir da autenticação. Por enquanto, qualquer cliente pode informar qualquer id.

## 2. Decisões de desenho

- **A URL descreve o recurso.** A edição pertence a uma liga e a inscrição a uma edição; o time existe sozinho, então fica em `/teams`.
- **Nome repetido é permitido** em liga e time, porque o `id` diferencia.
- **DTOs da edição separados:** o corpo HTTP (`CreateEditionBody`) não tem `organizerId` nem `leagueId`, que o service precisa.
- **Um DTO de entrada no time:** corpo e service usam os mesmos dados. Ele fica em `application.dto`, para o service não depender da camada HTTP.
- **Inscrição sem corpo:** `editionId` vem da URL, `teamId` do header, e o sistema define o status `PENDING`. O cliente não pode se declarar `APPROVED`.

## 3. Controllers

```java
@PostMapping
@ResponseStatus(HttpStatus.CREATED)
public TeamResponse registerTeam(@RequestBody TeamRequest request) {
    return teamService.registerTeam(request);
}
```

```java
@RestController
@RequestMapping("/editions/{editionId}/registrations")
public class RegistrationController {
    // service recebido pelo construtor

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public RegistrationResponse registerTeamInEdition(@PathVariable UUID editionId,
                                                      @RequestHeader("X-Team-Id") UUID teamId) {
        var request = new RegistrationRequest(editionId, teamId);
        return registrationService.registerTeamInEdition(request);
    }
}
```

- `@RestController`: a classe atende requisições e o retorno vira o corpo da resposta (JSON).
- `@RequestMapping`: caminho base da classe.
- `@PostMapping`: o método atende `POST`.
- `@RequestBody`: converte o JSON do corpo em objeto.
- `@PathVariable`: lê um trecho da URL.
- `@RequestHeader`: lê um cabeçalho.
- `@ResponseStatus`: define o status de sucesso.
- **Injeção por construtor:** o Spring entrega o service; o campo é `final`.

Atenção: `editionId` e `teamId` são `UUID`. Se forem trocados no construtor do DTO, o compilador não avisa.

## 4. Erros de requisição

Três falhas aconteciam **antes** de o método do controller rodar e não saíam como esperado.

| Exceção | Quando | Antes | Depois |
|---|---|---|---|
| `MethodArgumentTypeMismatchException` | `abc` onde se espera UUID | 500 | 400, `detail` com o nome do parâmetro (`getName()`) |
| `MissingRequestHeaderException` | header ausente | 400 no formato do Spring (`error`, `path`) | 400 no nosso, com `getHeaderName()` |
| `HttpMessageNotReadableException` | JSON quebrado, sem corpo, `seatLimit: "dez"` | 400 fora do padrão | 400 no nosso |

**Por que o 500?** A exceção de conversão tinha como causa uma `IllegalArgumentException`. Um `@ExceptionHandler` também casa com a causa, e essa exceção estava mapeada como 500 (bug interno). O handler específico para a exceção de fora tem prioridade, e os bugs reais continuam 500.

```java
@ExceptionHandler(HttpMessageNotReadableException.class)
public ProblemDetail handleHttpMessageNotReadableException(HttpMessageNotReadableException exception,
                                                           HttpServletRequest request) {
    return createProblemDetail(HttpStatus.BAD_REQUEST,
            "Invalid or missing request body. Check the JSON syntax and field types.", request);
}
```

As mensagens originais não vão para o cliente porque expõem tipos Java e detalhes internos.

**Mapa geral:** 400 dado ou requisição inválida; 403 sem permissão; 404 não encontrado; 409 conflito com o estado atual; 500 falha nossa.

## 5. Casos testados

| Controller | Caso | Resultado |
|---|---|---|
| Organizador (dia 29) | válido / nome em branco | 201 / 400 |
| Liga | válido / nome inválido | 201 / 400 |
| Edição | válida | 201 |
| Edição | `seatLimit` 0, datas iguais, data ausente | 400 |
| Edição | liga inexistente | 404 |
| Edição | sem header | 400 |
| Edição | header `abc` | 500, corrigido para 400 |
| Edição | JSON quebrado, sem corpo, `seatLimit` `"dez"` | 400 |
| Time | válido / erros de nome | 201 / 400 |
| Inscrição | válida | 201 |
| Inscrição | header ausente ou inválido | 400 |
| Inscrição | edição ou time inexistente | 404 |
| Inscrição | inscrições não abertas; time já inscrito | 409 |

Sem teste registrado: `leagueId` inválido na URL. O 500 da inscrição não é alcançável por HTTP, porque o service barra os nulos antes da entidade (fica para teste unitário na etapa 7).

## 6. Requisições

Os ids são os da sua execução; em um banco novo, copie os ids das respostas.

```http
### Organizador
POST http://localhost:8080/organizers
Content-Type: application/json

{ "name": "João Guilherme" }

### Liga
POST http://localhost:8080/leagues
Content-Type: application/json

{ "name": "Liga de Teste" }

### Edição
POST http://localhost:8080/leagues/af40a254-1ba3-44fe-afef-bd2cc3d21567/editions
Content-Type: application/json
X-Organizer-Id: a90b4c2c-bd1d-498a-bee2-6a73d6f7c06c

{
  "startOfRegistration": "2026-12-28T18:43:00",
  "endOfRegistration": "2027-01-10T20:00:00",
  "seatLimit": 10
}

### Time
POST http://localhost:8080/teams
Content-Type: application/json

{ "name": "Time de Teste" }

### Inscrição (201; repetida, 409)
POST http://localhost:8080/editions/8b6f1e1f-d4cd-448c-b47e-e86429190611/registrations
X-Team-Id: e631a445-f82c-497c-bbfc-687dfd348296
```

Para testar inscrição, `startOfRegistration` precisa já ter passado e `endOfRegistration` ainda não.

## 7. Ponto de partida
1. Conferir no `git log` os commits do time e da inscrição (`feat`).
2. Desenhar o caso 6, aprovar ou rejeitar: rota e método, uma ou duas rotas, quem age, status de sucesso e erros (inclui 403).
