# Dia 23 (20/12/2026): recálculo completo da classificação

**Etapa 4, item 10: atualizar a classificação.**

> Os trechos de código deste dia foram reconstruídos a partir das decisões tomadas. Confira com o código do repositório.

## 1. O problema

Sempre que um placar é registrado ou corrigido, a classificação dos dois times precisa mudar.

Somar o resultado novo em cima da `Standing` já preenchida não funciona. Se um 2x1 for corrigido para 1x1, o time ficaria com 4 pontos e 2 jogos. O certo é 1 ponto e 1 jogo.

**Solução:** recalcular tudo do zero, a partir de todos os jogos do time que já têm placar.

## 2. O que o método da Standing recebe

- **A lista inteira de jogos** (em vez de um jogo por vez). Assim ninguém precisa lembrar de zerar antes.
- A `Standing` **descobre sozinha o id do time** (`registration.getTeam().getId()`). Se o id viesse de fora, passar o time errado daria um resultado errado sem nenhum aviso.

## 3. Standing.recalculate

```java
public void recalculate(List<Match> matches) {
    UUID registrationTeamId = registration.getTeam().getId();
    int totalPoints = 0, totalWins = 0, totalDraws = 0, totalLosses = 0;
    int totalGoalsFor = 0, totalGoalsAgainst = 0;

    for (Match match : matches) {
        int matchGoalsFor;
        int matchGoalsAgainst;
        if (match.getHomeTeam().getId().equals(registrationTeamId)) {
            matchGoalsFor = match.getHomeScore();
            matchGoalsAgainst = match.getAwayScore();
        } else {
            matchGoalsFor = match.getAwayScore();
            matchGoalsAgainst = match.getHomeScore();
        }
        totalGoalsFor += matchGoalsFor;
        totalGoalsAgainst += matchGoalsAgainst;

        if (matchGoalsFor > matchGoalsAgainst) {
            totalPoints += 3;
            totalWins++;
        } else if (matchGoalsFor == matchGoalsAgainst) {
            totalPoints += 1;
            totalDraws++;
        } else {
            totalLosses++;
        }
    }
    updateStanding(totalPoints, totalWins, totalDraws, totalLosses,
            totalGoalsFor, totalGoalsAgainst);
}
```

- **Acumuladores locais começando em 0:** não é preciso zerar os campos.
- **Um único if/else para o lado:** depois dele, a regra 3/1/0 é escrita uma vez só.
- **Chamada ao `updateStanding` depois do laço:** ele valida os valores e calcula `matches`.
- **`pointsDeduction` não é tocada:** senão a punição seria perdida.

## 4. StandingService.recalculateStanding

Ordem: `Registration` (edição + time), `Standing` (pela inscrição), jogos com placar (`@Query`), `recalculate`, `save`.

- Não achar a `Registration` ou a `Standing` aqui é **500** (`InternalServerErrorException`): os ids vieram do próprio banco, então o dado está inconsistente.
- **Lista vazia não é erro:** o time só não tem jogos com placar.

## 5. MatchService

O `StandingService` chega por **injeção de dependência** no construtor. Em `registerMatchResult` e `correctMatchResult`:

```java
matchRepository.save(match);
standingService.recalculateStanding(editionId, homeTeamId);
standingService.recalculateStanding(editionId, awayTeamId);
```

Os dois métodos têm `@Transactional`: ou jogo e as duas classificações são gravados, ou nada é.

## 6. Correção sobre a ordem do save

Foi dito que recalcular antes do `save` deixaria a classificação atrasada. Com `@Transactional`, isso **não acontece** na configuração padrão: o `Match` é gerenciado pelo Hibernate, que faz o **auto flush** (envia a mudança ao banco) antes de rodar uma consulta sobre `Match`. Manter o `save` antes continua bom, porque deixa o código mais claro.

## 7. Termos

- **Recalcular:** refazer o resultado a partir dos dados originais.
- **Acumulador:** variável que vai somando dentro de um laço.
- **JPQL:** linguagem de consulta que usa entidades e atributos.
- **Transação:** grupo de operações que vale por inteiro ou não.
- **Injeção de dependência:** o Spring entrega ao objeto o que ele precisa.
