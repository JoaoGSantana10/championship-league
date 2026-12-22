# Dia 24 (21/12/2026): aplicar e corrigir dedução de pontos

O item 10 foi fechado com commit. Depois, o item 11 da etapa 4.

## 1. Duas operações

| Operação | O que faz | `null` | Negativo | 0 |
|---|---|---|---|---|
| Aplicar | Soma à punição | 400 | 400 | 400 |
| Corrigir | Substitui a punição | 400 | 400 | Aceita (tira a punição) |

Exemplo com 6 pontos de dedução: aplicar 2 resulta em 8; corrigir 2 resulta em 2.

## 2. DTO de entrada

```java
public record HandlePointsDeductionRequest(
        UUID editionId,
        UUID teamId,
        UUID organizerId,
        Integer pointsDeduction
) {
}
```

- **Um DTO para as duas operações:** mesma forma de dados.
- **`Integer`, não `int`:** com `int`, um campo esquecido viraria 0, e na correção isso apagaria a punição sem aviso.
- **`organizerId`:** é quem está pedindo (ainda não há login).
- **Nome neutro:** `pointsDeduction` serve para "somar" e para "novo total".

## 3. DTO de saída

```java
public record HandlePointsDeductionResponse(
        UUID editionId,
        UUID teamId,
        int pointsDeduction,
        int pointsTotalAfterDeduction
) {
}
```

Existe porque o organizador não sabe com quanto o time ficou. Usa `int` porque os valores saem da `Standing` e nunca são nulos.

## 4. O total na Standing

```java
public int pointsTotalAfterDeduction() {
    return points - pointsDeduction;
}
```

A conta fica em um lugar só e será reaproveitada na consulta de classificação. Pode ficar negativa.

## 5. Método privado do StandingService

Faz o que é igual nas duas operações, nesta ordem:

1. **400:** `editionId`, `teamId` ou `organizerId` nulos.
2. **404:** inscrição não encontrada.
3. **403:** quem pede não é o organizador da edição.
4. **404:** classificação não encontrada (ex.: inscrição `PENDING` ou `REJECTED`, porque a `Standing` só nasce na aprovação).

Devolve a `Standing`. É `private` porque só a própria classe usa. Nome sugerido: `findStandingForOrganizer`.

O 403 vem antes da busca da `Standing`, então quem não é o organizador não descobre se o time tem classificação.

## 6. Método de aplicar

```java
public HandlePointsDeductionResponse applyPointsDeduction(
        HandlePointsDeductionRequest handlePointsDeductionRequest) {
    if (handlePointsDeductionRequest.pointsDeduction() == null ||
            handlePointsDeductionRequest.pointsDeduction() <= 0) {
        throw new BadRequestException("Points deduction must be a positive integer.");
    }
    Standing standing = findStandingForOrganizer(handlePointsDeductionRequest);
    standing.applyPointsDeduction(handlePointsDeductionRequest.pointsDeduction());
    standingRepository.save(standing);
    return new HandlePointsDeductionResponse(
            handlePointsDeductionRequest.editionId(),
            handlePointsDeductionRequest.teamId(),
            standing.getPointsDeduction(),
            standing.pointsTotalAfterDeduction());
}
```

- A checagem de `null` vem primeiro: comparar um `Integer` nulo faz **unboxing** e lança `NullPointerException`.

## 7. Método de corrigir

Igual ao de aplicar, com três diferenças:

- condição `< 0` em vez de `<= 0`;
- mensagem `"Points deduction must be a non-negative integer."`;
- chama `standing.correctPointsDeduction(...)`.

## 8. Erro que apareceu

A resposta devolvia o valor **enviado** e não o **acumulado**. Com 12 pontos, dedução 2 e pedido de +3, ela diria dedução 3 e total 7. Correto: dedução 5 e total 7, usando `standing.getPointsDeduction()`.

## 9. Ponto de partida do dia 25

Renomear o método privado, subir a aplicação, commit com `feat` e seguir para o item 12 (consulta da classificação).
