# Dia 21 (18/12/2026): corrigir placar, DTOs próprios e ordem das verificações

Etapa 4 (regras de negócio), **item 9: corrigir placar**. Este documento explica o que foi decidido hoje, o código que ficou pronto, o bug que apareceu no 403 e o ponto de partida do dia 22.

---

## 1. Onde estávamos

- Itens 1 a 8 da etapa 4 prontos: cadastrar Organizer, League, Edition e Team, criar Registration, aprovar/rejeitar inscrição, gerar calendário e **registrar placar**.
- O último código escrito (dia 20) foi o `registerMatchResult` no `MatchService`, com a ordem de verificações **400, 404, 403, 409**.
- O item 9 já tinha uma decisão do dia 20: o corrigir só vale se o jogo **já tem placar** (`isScoreDefined()`), e corrigir não é o mesmo que registrar.
- Faltava o **desenho** antes do código: o que o pedido carrega, qual exceção lançar se o jogo não tem placar, e a ordem das verificações.

---

## 2. Decisão 1: DTO de entrada próprio para o corrigir

### O problema
O pedido de correção carrega **os mesmos quatro dados** do pedido de registrar: `matchId`, `organizerId`, `homeScore` e `awayScore`. A diferença entre registrar e corrigir não está nos dados. Está na **regra dentro do Service**:

| Caso de uso | Regra do 409 |
|---|---|
| Registrar placar | só segue se o jogo **não tem** placar |
| Corrigir placar | só segue se o jogo **já tem** placar definido |

### Vantagem e risco de reaproveitar o `MatchResultRequest`
- **Vantagem:** menos código (não escreve outro record com os mesmos campos).
- **Risco:** se um dia o corrigir precisar de um campo que o registrar não tem (por exemplo, o **motivo da correção**), o record compartilhado teria de ganhar esse campo. Aí o registrar passaria a receber um campo que não usa, e quem chama o registrar teria de mandar o campo ou deixar `null`, o que pode virar confusão ou erro silencioso. Além disso, as duas assinaturas (`registerMatchResult(MatchResultRequest)` e `correctMatchResult(MatchResultRequest)`) ficariam com o mesmo tipo, e só pelo tipo não dá para saber qual é qual.

### O que você decidiu
Criar um **DTO próprio** para o corrigir, mesmo com os mesmos campos hoje, porque no futuro eles podem divergir e é melhor prevenir agora.

### A regra que você usou (vale anotar)
- **DTO compartilhado** quando os casos de uso têm a **mesma forma de dados** e é **improvável que divirjam**. Exemplo: `HandleRegistrationRequest` serve para aprovar **e** rejeitar, porque os dois recebem exatamente o id da inscrição e o id do organizador e nenhum dos dois ganharia um campo que o outro não teria.
- **DTO separado** quando os casos de uso **podem divergir**. Exemplo: registrar e corrigir placar.

### O nome
Você propôs `MatchScoreCorrectionRequest` e depois mudou para **`CorrectMatchResultRequest`**, para seguir o padrão do registrar (`registerMatchResult` / `MatchResultRequest`): **verbo + MatchResult + Request**. Manter o mesmo vocabulário nos dois casos de uso ajuda quem lê o código.

### O código

```java
public record CorrectMatchResultRequest(UUID matchId, UUID organizerId, Integer homeScore, Integer awayScore) {
}
```

**Por que `Integer` e não `int` nos placares?** Mesma razão do dia 20: um `int` que o cliente esquece de mandar vira `0` e o sistema registraria um resultado (0 a 0) que nunca aconteceu. Com `Integer`, o campo esquecido fica `null` e o Service consegue perceber e lançar o 400.

---

## 3. Decisão 2: o 409 do corrigir e a pegadinha do jogo inconsistente

### O conflito de estado
Corrigir só faz sentido se existe um placar para corrigir. Se o jogo **ainda não tem placar**, é um **conflito de estado** (409): a operação não combina com o estado atual do recurso.

### Os três estados possíveis de um jogo

| Estado do jogo | homeScore | awayScore | `hasNoScore()` | `isScoreDefined()` |
|---|---|---|---|---|
| Sem placar | null | null | **true** | false |
| **Inconsistente** (um placar só) | null ou valor | valor ou null | **false** | **false** |
| Com placar completo | valor | valor | false | **true** |

**Lição:** `hasNoScore()` e `isScoreDefined()` **não são opostos**. Existe um terceiro estado (inconsistente) em que **os dois dão `false`**. Por isso `!isScoreDefined()` **não é** o mesmo que `hasNoScore()`.

Um jogo inconsistente não deveria existir (a entidade exige os dois placares juntos ou nenhum), mas decidimos tratá-lo mesmo assim, porque o banco pode ter dado sujo e a regra do dia 20 é: *registrar só segue se `hasNoScore()`; corrigir só segue se `isScoreDefined()`*.

### As duas formas de escrever o `if`

- **A:** `if (match.hasNoScore()) throw ...`
- **B:** `if (!match.isScoreDefined()) throw ...`

| Estado do jogo | Opção A | Opção B |
|---|---|---|
| Sem placar | lança | lança |
| Inconsistente | **não lança** (passa) | **lança** |
| Placar completo | não lança | não lança |

Teste de mesa com o jogo inconsistente:
- A: `hasNoScore()` é `false`, então `if (false)` **pula** o `throw`. A correção seguiria, corrigindo algo que nunca foi registrado direito.
- B: `isScoreDefined()` é `false`, então `!false` é `true`, e `if (true)` **executa** o `throw`. A correção é recusada.

Na primeira tentativa o resultado saiu invertido (B "passaria"). O erro estava em **um passo só**: a negação `!` troca `false` por `true`, e é um `if (true)` que **entra** no bloco e lança a exceção. Refazendo passo a passo, chegou-se à conclusão certa: **a opção B é a correta** e combina com a decisão do dia 20.

### O código

```java
if (!match.isScoreDefined()) {
    throw new ConflictException("Match result has not been registered yet");
}
```

---

## 4. Decisão 3: a ordem das verificações (400, 404, 403, 409)

A ordem é a **mesma do registrar**. O importante é o **porquê** de cada posição:

1. **400 (pedido mal formado)** vem primeiro e antes de qualquer busca no banco, porque só olha o próprio pedido (placares nulos, negativos, ids nulos). Se o pedido já está errado, não vale gastar uma consulta.
2. **404 (o jogo existe?)** vem antes do 403 porque o organizador da edição só é descoberto **através do jogo** (`match.getEdition().getOrganizer()`). Sem achar o jogo, não há como checar a permissão.
3. **403 (você pode mexer nisso?)** vem antes do 409 por causa do **vazamento de informação**.
4. **409 (o estado permite a operação?)** vem por último.

### Por que o 403 vem antes do 409?
Imagine o contrário: uma pessoa que **não é** o organizador da edição manda uma correção para um jogo que ainda não tem placar.
- Ela receberia um **409** (conflito) quando o erro correto seria **403** (sem permissão).
- E ficaria sabendo que **o jogo ainda não tem placar**, uma informação sobre um recurso que ela nem tem permissão de mexer.

**Regra geral:** primeiro "o pedido está bem formado?", depois "a coisa existe?", depois "você pode mexer nela?" e só no fim "o estado dela permite essa operação?". Quem não pode mexer não aprende nada sobre o estado do recurso.

---

## 5. O bloco do 400 e a ordem null antes de negativo

```java
if (correctMatchResultRequest.homeScore() == null || correctMatchResultRequest.awayScore() == null) {
    throw new BadRequestException("Both home and away scores must be provided");
}
if (correctMatchResultRequest.homeScore() < 0 || correctMatchResultRequest.awayScore() < 0) {
    throw new BadRequestException("Scores cannot be negative");
}
if (correctMatchResultRequest.matchId() == null || correctMatchResultRequest.organizerId() == null) {
    throw new BadRequestException("Match ID and Organizer ID must be provided");
}
```

**Por que a checagem de `null` vem antes da de negativo?** `homeScore()` é `Integer`. Ao escrever `homeScore() < 0`, o Java faz o **unboxing** (converte o `Integer` em `int`). Se o valor for `null`, o unboxing lança **`NullPointerException`**. Checando `null` primeiro, a segunda condição nunca vê um `null`.

**Por que validar o negativo no Service se a entidade também valida?** É uma **barreira a mais**: o Service rejeita cedo e devolve um 400 claro, e a entidade continua protegendo o próprio estado (dia 20).

**Por que os ids nulos são 400?** Sem esse bloco, um `organizerId` nulo cairia no 403 (`equals(null)` devolve `false`) e o erro seria enganoso: o problema não é falta de permissão, é dado faltando. Além disso, `findById(null)` lança `IllegalArgumentException`, e não "Match not found".

---

## 6. Decisão 4: DTO de saída também próprio

O que se discutiu:
- O **Request descreve a operação** (o que o cliente manda), e isso muda de caso de uso para caso de uso.
- O **Response descreve o estado do jogo depois da operação**, e esse estado tem os mesmos dados para registrar e corrigir (id, edição, times, placares, rodada, data). Por isso reaproveitar o `MatchResultResponse` seria razoável.
- O risco de reaproveitar é o mesmo de antes: se a correção precisar devolver algo que o registrar não tem (por exemplo, o placar antigo), o response compartilhado ganharia um campo que não faz sentido no registrar.

**O que você decidiu:** criar também o **`CorrectMatchResultResponse`**, para seguir o padrão (um Request e um Response por caso de uso). É uma escolha coerente: a regra de "DTO separado quando pode divergir" vale para os dois lados.

Campos (os mesmos do `MatchResultResponse`, pelo que o `return` monta): `id`, `editionId`, `homeTeamId`, `awayTeamId`, `homeScore`, `awayScore`, `matchDay`, `matchDate`.

---

## 7. O código final do `correctMatchResult`

```java
public CorrectMatchResultResponse correctMatchResult(CorrectMatchResultRequest correctMatchResultRequest) {
    // 400: pedido mal formado (só olha o pedido, antes de qualquer busca)
    if (correctMatchResultRequest.homeScore() == null || correctMatchResultRequest.awayScore() == null) {
        throw new BadRequestException("Both home and away scores must be provided");
    }
    if (correctMatchResultRequest.homeScore() < 0 || correctMatchResultRequest.awayScore() < 0) {
        throw new BadRequestException("Scores cannot be negative");
    }
    if (correctMatchResultRequest.matchId() == null || correctMatchResultRequest.organizerId() == null) {
        throw new BadRequestException("Match ID and Organizer ID must be provided");
    }

    // 404: o jogo existe?
    Match match = matchRepository.findById(correctMatchResultRequest.matchId())
            .orElseThrow(() -> new ResourceNotFoundException("Match not found"));

    // 403: o organizador do pedido é o da edição do jogo?
    if (!match.getEdition().getOrganizer().getId().equals(correctMatchResultRequest.organizerId())) {
        throw new NotAllowedException("Organizer not authorized for this match");
    }

    // 409: só corrige se já existe placar completo
    if (!match.isScoreDefined()) {
        throw new ConflictException("Match result has not been registered yet");
    }

    match.defineMatchScore(correctMatchResultRequest.homeScore(), correctMatchResultRequest.awayScore());
    matchRepository.save(match);

    return new CorrectMatchResultResponse(
            match.getId(),
            match.getEdition().getId(),
            match.getHomeTeam().getId(),
            match.getAwayTeam().getId(),
            match.getHomeScore(),
            match.getAwayScore(),
            match.getMatchDay(),
            match.getMatchDate()
    );
}
```

Observações:
- Sem `@Transactional`, como no registrar: só uma linha muda (o `save`), então não há operação em duas etapas para proteger.
- `defineMatchScore` é o método da `Match` que valida os placares (não nulos e não negativos) e grava. Reaproveitado do registrar, sem criar um método novo.
- O aviso "no usages" do IntelliJ some quando o Controller existir (etapa 5).

---

## 8. O bug do 403 e o que ele ensina

A primeira versão da checagem de permissão estava assim:

```java
if (!match.getEdition().getId().equals(correctMatchResultRequest.organizerId())) {
```

O que cada parte devolve:
- `match.getEdition().getId()` é o **id da edição**.
- `organizerId()` do pedido é o **id do organizador**.

Um id de edição **nunca** é igual a um id de organizador. O `equals` daria sempre `false`, o `!` viraria `true`, e **o organizador correto receberia 403 em toda correção**.

A correção:

```java
if (!match.getEdition().getOrganizer().getId().equals(correctMatchResultRequest.organizerId())) {
```

### Por que esse bug é perigoso
- **Compila sem nenhum aviso.** `equals` recebe qualquer `Object`, então comparar um `UUID` com outro `UUID` de outra coisa é válido para o compilador. É um erro **lógico**, não de sintaxe.
- Só aparece **rodando** a funcionalidade com os dados certos. É um ótimo argumento para a **etapa 7 (testes)**: um teste "organizador correto corrige o placar" pegaria esse erro na hora.

### Como você achou
Você abriu o `registerMatchResult`, viu a linha da checagem, voltou na do corrigir e percebeu que ela estava pegando o id da edição. **Hábito para guardar:** quando algo parece estranho, compare com um trecho parecido que você sabe que funciona.

---

## 9. Resumo do item 9 (fechado)

- `CorrectMatchResultRequest` (record, `Integer` nos placares), em `application/dto/input`.
- `CorrectMatchResultResponse` (record), em `application/dto/output`.
- `MatchService.correctMatchResult` na ordem **400, 404, 403, 409**, com `ConflictException` e `!isScoreDefined()`.
- Decisões de desenho: DTOs próprios, 403 antes de 409 (sem vazar informação), 409 que recusa também o jogo inconsistente.

---

## 10. Pendências (nada novo hoje, só confirmadas)

- Trocar `IllegalStateException` por `ConflictException` nos outros Services (`RegistrationService`, `CalendarService`), na etapa 5.
- Mapear o `IllegalArgumentException` do `defineMatchScore` para 400 na etapa 5.
- Dialeto SQL do IntelliJ.
- Aprovações simultâneas podendo passar do `seatLimit`.
- Ajustar a documentação antiga: o total de pontos é **pontos dos jogos − dedução**.

---

## 11. Ponto de partida do dia 22 (19/12/2026): item 10, atualizar classificação

Antes de qualquer código, responder com as suas palavras:

1. **Quando** o `updateStanding` precisa rodar? Só depois de registrar um placar, ou também depois de corrigir?
2. Se rodar nos dois, o que acontece com a classificação se a correção for esquecida?

Pista: a regra fechada na modelagem diz que a `Standing` é **recalculada a partir dos jogos da edição** com o time e o placar não nulo (`updateStanding`, com `matches = wins + draws + losses`). Depois seguem os itens 11 a 14 da etapa 4: dedução de pontos e as consultas (classificação, jogos e inscrições da edição).
