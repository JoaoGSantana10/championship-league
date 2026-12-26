# Dia 28 (26/12/2026): classificação das exceções e desenho das respostas de erro

**Etapa 5.** Terminamos de classificar as exceções de `Standing` e `Match` e fechamos o desenho das respostas de erro. O handler ainda não foi codado.

## 1. O critério de classificação

A pergunta é: **quem forneceu o valor?**

| Categoria | Significado | Exceção | Status |
|---|---|---|---|
| Dado | o cliente mandou um valor inválido | `InvalidDataException` | 400 |
| Estado | o objeto não permite a operação agora | `InvalidStateException` | 409 |
| Bug | só acontece se o nosso código errar | `IllegalArgumentException` | 500 |

Uma verificação repetida no service não torna o caso um bug. Se o valor é digitado pelo cliente, a verificação da entidade continua sendo de dado, como segunda barreira.

## 2. Standing

- **`validatedNonNegative`**: valida os totais calculados pelo `recalculate`. É bug e continua com `IllegalArgumentException`.
- **`correctPointsDeduction`**: o organizador digita o valor. A verificação passou para dentro do método, com `InvalidDataException`. Recusa negativo e **aceita zero**.
- **`applyPointsDeduction`**: também é dado. A verificação foi para dentro do método. Recusa **zero e negativo** e acumula com `+=`.
- **`validatedPositive`**: tinha um único uso e era um `if` simples, por isso saiu.
- **`validatedRegistration`**: continua com `IllegalArgumentException`, desde que a inscrição venha sempre do sistema.

O Alt+F7 (Find Usages) mostrou quem chamava cada método. Nas chamadas que só repassam parâmetros, foi preciso subir mais um nível, até o `updateStanding`.

## 3. Match

**Construtor (tudo bug):**

- `validatedTeam`: os times vêm do gerador do calendário, que descarta a folga (`null`) antes.
- `validateDifferentTeams`: quem escolhe mandante e visitante é o sistema.
- `validatedEdition`: o service busca a edição pelo id e responde 404 antes do construtor.
- `validatedMatchDay`: o `CalendarService` conta as rodadas a partir de 1.
- `validatedMatchDate`: a data é `firstMatchDate + (rodada − 1) × matchIntervalDays`, com as entradas verificadas antes.

**`defineMatchScore` (dado):** o cliente informa o placar. `validateNonNegativeScores` passou a lançar `InvalidDataException` para `null` ou negativo. O método foi mantido porque tem dois usos.

A aplicação subiu sem erro depois das mudanças. Você também confirmou que não sobrou exceção de dado ou de estado para classificar no `domain`, e que a troca de `IllegalStateException` por `ConflictException` nos services já estava feita.

## 4. Desenho das respostas de erro

| Exceções | Status |
|---|---|
| `InvalidDataException`, `BadRequestException` | 400 |
| `NotAllowedException` | 403 |
| `ResourceNotFoundException` | 404 |
| `InvalidStateException`, `ConflictException` | 409 |
| `IllegalArgumentException`, `InternalServerErrorException` | 500 |

Corpo da resposta:

```json
{
  "status": 404,
  "message": "Edition not found",
  "timestamp": "2026-12-26T18:30:00Z",
  "path": "/editions/3f2b9c1e-7a4d-4e8b-9c15-2d6f8a0b1e47/standings"
}
```

- **No 500**, o cliente recebe uma mensagem genérica (`An unexpected error occurred`). A mensagem original e o stack trace vão para o log do servidor.
- **Campo que falhou:** fica para depois, com o Bean Validation. Hoje a validação para no primeiro erro.
- **`path`:** é a URL chamada, com plural, id e o que se quer do recurso.

## 5. Próximos passos

1. Conferir se o commit foi feito. Sugestão: `refactor: use domain exceptions for invalid input`. A verificação de ids nulos muda comportamento e pode ir em commit separado, se ainda não foi.
2. Decidir entre um record próprio (`ErrorResponse`) e o `ProblemDetail` do Spring.
3. Só então codar o handler em `infrastructure/http`.
