# Dia 20 (17/12/2026) — Etapa 4, item 8: registrar placar

> Projeto **championship-league** · Etapa 4 (regras de negócio) · Item 8 fechado  
> Este documento explica o que foi feito hoje, o porquê de cada decisão e cada termo técnico que apareceu.

---

## 1. Resumo do dia

Hoje o foco foi o **item 8 da lista de casos de uso: registrar o placar de um jogo**. O resultado:

- Fechamos o desenho do pedido (`MatchResultRequest`) e da resposta (`MatchResultResponse`).
- Ajustamos a entidade `Match`: ficou com `defineMatchScore`, `validateNonNegativeScores`, `isScoreDefined` e `hasNoScore`. Dois métodos que sobravam foram apagados.
- Escrevemos o `MatchService.registerMatchResult` com as verificações na ordem **400, 404, 403, 409**, depois define o placar, salva e devolve a resposta.
- Criamos a `ConflictException` (para o 409).
- Descobrimos vários "porquês" importantes (seção 5): o que o `findById(null)` faz, o que o `equals(null)` devolve, `EAGER` x `LAZY`, `@Transactional` e *dirty checking*.

Ficam para o **dia 21**: item 9 (corrigir placar) e, depois, os itens 10 a 14.

---

## 2. O desenho do item 8

### 2.1 O pedido: `MatchResultRequest`

```java
public record MatchResultRequest(UUID organizerId, UUID matchId, Integer homeScore, Integer awayScore) {}
```

O que cada campo faz:

| Campo | Para que serve |
|---|---|
| `matchId` | Qual jogo está recebendo o placar |
| `organizerId` | Quem está pedindo (enquanto não existe login, o pedido diz quem é o organizador) |
| `homeScore` | Gols do mandante (lado esquerdo do placar) |
| `awayScore` | Gols do visitante |

**Por que não tem `editionId`?** Porque o `Match` já guarda a `Edition`, e a `Edition` já guarda o `Organizer`. O sistema descobre sozinho a que edição o jogo pertence. Pedir o `editionId` de novo seria informação repetida, e a pessoa poderia mandar um id que não bate com o do jogo.

**Por que `Integer` e não `int`?** Essa foi a decisão mais importante do desenho:

- `int` é um tipo primitivo: nunca pode ser `null`. Se alguém esquecer de mandar `homeScore` no pedido, o Java coloca `0` sozinho. O sistema registraria **0 x 0**, um resultado que ninguém informou.
- `Integer` é a "caixinha" do número e pode ser `null`. Com ele, o campo esquecido aparece como `null`, e o sistema consegue recusar o pedido com um erro claro (400).

Regra para guardar: **quando "não informado" precisa ser diferente de zero, use `Integer`**.

### 2.2 A resposta: `MatchResultResponse`

Devolve só o que o `Match` guarda diretamente:

```java
matchId, editionId, homeTeamId, awayTeamId, homeScore, awayScore, matchDay, matchDate
```

Tipos: os ids são `UUID`, os placares `Integer`, `matchDay` é `int` e `matchDate` é `LocalDateTime`. Devolvemos `editionId` (e não a `League`) porque é o que o `Match` guarda.

### 2.3 A ordem das verificações e o porquê

| Ordem | Código HTTP | Situação | Exceção |
|---|---|---|---|
| 1 | **400** Bad Request | O pedido veio com dados inválidos (nulos ou negativos) | `BadRequestException` |
| 2 | **404** Not Found | O jogo não existe | `ResourceNotFoundException` |
| 3 | **403** Forbidden | O organizador do pedido não é o da edição do jogo | `NotAllowedException` |
| 4 | **409** Conflict | O jogo já tem placar | `ConflictException` |

A lógica da ordem: **do mais barato para o mais caro**.

1. O **400** só olha o próprio pedido, sem consultar o banco. Se o pedido já está errado, não vale buscar nada.
2. O **404** precisa do banco (`findById`).
3. O **403** precisa do jogo carregado (para chegar na edição e no organizador).
4. O **409** precisa do estado do jogo.

Regra de ouro dos códigos: **400 é erro de quem pediu** (dado inválido); **409 é conflito com o estado atual** do sistema (o pedido estava certo, mas o jogo já tem placar).

---

## 3. A entidade `Match`

### 3.1 `validateNonNegativeScores`

```java
private static void validateNonNegativeScores(Integer value, String fieldName) {
    if (value == null || value < 0) {
        throw new IllegalArgumentException(fieldName + " cannot be null or negative");
    }
}
```

Passo a passo:

- `value == null || value < 0`: lança erro se o valor for nulo **ou** negativo.
- A ordem importa por causa do **curto-circuito** do `||`: se o primeiro lado já for `true`, o Java nem avalia o segundo. Quando `value` é `null`, o `value == null` dá `true` e o `value < 0` nunca roda. Se a ordem fosse invertida (`value < 0 || value == null`), um `null` causaria `NullPointerException`, porque o Java tentaria transformar o `Integer` nulo em número para comparar (isso se chama *auto-unboxing*).
- `fieldName` vem de fora ("Home score" ou "Away score") para a mensagem dizer **qual** placar falhou.
- A mensagem foi corrigida de `"cannot be negative"` para `"cannot be null or negative"`. Antes dizia que um `null` era "negativo", o que não é verdade. **A mensagem tem que descrever o problema real.**

> Detalhe a lembrar: ela começou como `value != null && value < 0` (aceitava `null`). Mudamos para rejeitar `null` porque, para **registrar** um resultado, os dois placares são obrigatórios.

### 3.2 O que apagamos e por quê

Apagamos dois métodos:

- **`validateBothOrNoneScores`** (os dois placares juntos ou nenhum): ficou **redundante**. Se o `validateNonNegativeScores` já recusa qualquer `null`, nunca existe o caso "só um é nulo" chegando nesse ponto. Em nenhuma das três chamadas de teste (`(null,null)`, `(3,null)`, `(3,2)`) ele decidia algo.
- **`validateMatchResult`**: era uma versão antiga do mesmo trabalho do `defineMatchScore`. Estava "sem uso" (*no usages*) e duplicava regra.

Dois conceitos:

- **Código morto**: código que ninguém chama. Atrapalha porque quem lê acha que ele importa.
- **Duplicação de regra**: a mesma regra escrita em dois lugares. Se mudar num e esquecer no outro, o sistema se contradiz.

### 3.3 `defineMatchScore`

```java
public void defineMatchScore(Integer homeScore, Integer awayScore) {
    validateNonNegativeScores(homeScore, "Home score");
    validateNonNegativeScores(awayScore, "Away score");

    this.homeScore = homeScore;
    this.awayScore = awayScore;
}
```

- **Primeiro valida os dois, depois atribui.** Se o placar do visitante for inválido, o do mandante nem chega a ser atribuído. O objeto nunca fica "meio preenchido" por causa de um erro. Isso se chama **atomicidade do objeto** (ou tudo, ou nada).
- O nome mudou de `defineScore` para `defineMatchScore`: descreve melhor o que o método faz.

### 3.4 `isScoreDefined` e `hasNoScore`

```java
public boolean isScoreDefined() {
    return homeScore != null && awayScore != null;
}

public boolean hasNoScore() {
    return homeScore == null && awayScore == null;
}
```

Em vez de o Service olhar `match.getHomeScore() != null`, ele **pergunta à entidade**. Assim, o Service não precisa saber quais campos existem. Se amanhã o significado de "tem placar" mudar, só a `Match` muda. É a mesma ideia do `isRegistrationOpen` na `Edition`.

Tabela de verdade (copie para o caderno):

| homeScore | awayScore | `isScoreDefined()` | `hasNoScore()` |
|---|---|---|---|
| `null` | `null` | `false` | `true` |
| preenchido | preenchido | `true` | `false` |
| só um preenchido | | `false` | `false` |

**Por que dois métodos e não `!isScoreDefined()`?** Olhe a terceira linha (jogo meio preenchido, um estado inconsistente que só aconteceria se alguém mexesse no banco direto):

- `!isScoreDefined()` daria `true` → o registrar deixaria passar e **sobrescreveria** o que já existe.
- `hasNoScore()` dá `false` → o registrar **recusa**. Era o que você queria: o jogo inconsistente falha.

Para o item 9 (corrigir), a regra será o oposto: só corrige se `isScoreDefined()`. O jogo meio preenchido é recusado nos dois casos.

---

## 4. O `MatchService.registerMatchResult` linha a linha

```java
@Service
public class MatchService {

    private final MatchRepository matchRepository;

    public MatchService(MatchRepository matchRepository) {
        this.matchRepository = matchRepository;
    }

    public MatchResultResponse registerMatchResult(MatchResultRequest request) {
        if (request.homeScore() == null || request.awayScore() == null) {
            throw new BadRequestException("Both home and away scores must be provided");
        }
        if (request.homeScore() < 0 || request.awayScore() < 0) {
            throw new BadRequestException("Scores cannot be negative");
        }
        if (request.matchId() == null || request.organizerId() == null) {
            throw new BadRequestException("Match ID and Organizer ID must be provided");
        }

        Match match = matchRepository.findById(request.matchId())
                .orElseThrow(() -> new ResourceNotFoundException("Match not found"));

        if (!match.getEdition().getOrganizer().getId().equals(request.organizerId())) {
            throw new NotAllowedException("Organizer not authorized for this match");
        }

        if (!match.hasNoScore()) {
            throw new ConflictException("Match result has already been registered");
        }

        match.defineMatchScore(request.homeScore(), request.awayScore());
        matchRepository.save(match);

        return new MatchResultResponse(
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
}
```

Explicação por blocos:

1. **`@Service`**: diz ao Spring que esta classe é um serviço e deve ser criada e gerenciada por ele. O aviso amarelo "nunca é usado" some quando o Controller (etapa 5) existir.
2. **Construtor com `MatchRepository`**: o Spring entrega o repositório pronto. Isso se chama *injeção de dependência* por construtor.
3. **Primeiro `if` (placares nulos) → 400**: só olha o pedido. Vem antes do `< 0` de propósito: com o `null` já descartado, o `< 0` é seguro.
4. **Segundo `if` (placares negativos) → 400**: segunda barreira (a primeira é o `validateNonNegativeScores` na entidade). Ver seção 5.3.
5. **Terceiro `if` (ids nulos) → 400**: sem ele, um id nulo viraria um erro enganoso. Ver seções 5.1 e 5.2.
6. **`findById(...).orElseThrow(...)` → 404**: o `findById` devolve um `Optional<Match>` (uma caixinha que pode estar vazia). O `orElseThrow` abre a caixa e, se estiver vazia, lança a `ResourceNotFoundException`.
7. **Verificação do 403**: compara o `UUID` do organizador da edição do jogo com o `UUID` do pedido, usando `equals`. O `!` inverte: se **não** forem iguais, lança `NotAllowedException`.
8. **Verificação do 409**: se o jogo **não** está sem placar, já tem resultado: `ConflictException`.
9. **`match.defineMatchScore(...)`**: a entidade valida de novo e atribui os dois placares.
10. **`matchRepository.save(match)`**: grava no banco. Como o jogo já tem `id`, o `save` faz uma **atualização** (não cria linha nova).
11. **`return new MatchResultResponse(...)`**: monta o DTO de saída com os 8 campos, na ordem do record.

---

## 5. Os "porquês" que descobrimos hoje

### 5.1 `findById(null)` não devolve `Optional` vazio

O Javadoc do `CrudRepository.findById` diz que ele lança `IllegalArgumentException` se o id for nulo. Dentro do Spring, essa exceção pode sair embrulhada em outra (a `InvalidDataAccessApiUsageException`, por causa da tradução de exceções do Spring Data; vale conferir testando depois).

Consequência: um `matchId` nulo **não** vira "Match not found". O `orElseThrow` nem chega a rodar. Sem tratamento, quem chamou receberia um erro 500 (falha do servidor), embora o erro fosse dele. Por isso o bloco de 400 dos ids vem **antes** da busca.

> Dica de estudo: `Ctrl+Q` no IntelliJ, com o cursor no método, abre o Javadoc.

### 5.2 `x.equals(null)` devolve `false`, não lança exceção

Correção que fizemos no meio do dia:

- `NullPointerException` só acontece quando você chama um método **em** algo que é `null` (o `null` está à **esquerda** do ponto).
- No `getId().equals(request.organizerId())`, o objeto à esquerda é o id do organizador do jogo (nunca nulo). O `null`, se existir, está **dentro dos parênteses**. O contrato do `equals` diz que, nesse caso, o resultado é `false`.

Teste de mesa com `organizerId == null` e **sem** o bloco de 400:

1. `equals(null)` → `false`
2. `!false` → `true`, o `if` entra
3. sai `NotAllowedException` → **403**

Mas quem esqueceu um campo não tentou nada proibido. Seria um 403 **enganoso**. O bloco dos ids evita isso: o erro é pego antes e vira um 400 honesto.

Lição: **um `false` que ninguém checou pode virar uma resposta mentirosa.**

### 5.3 Validar o placar negativo no Service e na entidade

Decisão sua: a validação de placar negativo existe **nos dois lugares**.

- No **Service** (400): recusa o pedido antes de tocar no banco, com a mensagem certa.
- Na **entidade** (`validateNonNegativeScores`): última barreira. Protege o `Match` mesmo se alguém chamar o `defineMatchScore` de outro lugar.

Vantagem: segurança em camadas. Custo: a regra existe em dois lugares; se mudar, é preciso lembrar dos dois, e as mensagens podem ficar diferentes. Para o MVP, o custo é aceitável.

### 5.4 `EAGER` x `LAZY`

- **EAGER** ("ansioso"): quando o JPA carrega o `Match`, já carrega junto a `Edition` e o `Organizer`.
- **LAZY** ("preguiçoso"): só carrega quando você acessa. Isso exige uma sessão aberta, e o `@Transactional` mantém uma durante o método.

O padrão do JPA para `@ManyToOne` é **EAGER**. Como nenhuma das entidades escreve `fetch = LAZY`, o `match.getEdition().getOrganizer().getId()` funciona sem `@Transactional`. (Para `@OneToMany` o padrão é o contrário, LAZY.)

### 5.5 `@Transactional` e *dirty checking*

- **Transação**: um bloco de operações no banco que é "tudo ou nada". Se algo falha no meio, o que já foi feito volta atrás (*rollback*).
- **Entidade gerenciada**: dentro de uma transação, o objeto carregado pelo `findById` é acompanhado pelo Hibernate.
- **Dirty checking** ("verificação de sujeira"): ao fim da transação, o Hibernate compara o objeto com o que leu e **grava a diferença sozinho**, mesmo sem `save`.

No `approveRegistration` o `@Transactional` é necessário: duas gravações diferentes (status da inscrição e criação da `Standing`) precisam acontecer juntas.

No `registerMatchResult` mudamos **uma linha**, e o `save` já roda numa transação própria. Por isso **decidimos manter só o `save`, sem `@Transactional`**. É uma escolha válida; a alternativa (com `@Transactional` e sem `save`) também funcionaria.

### 5.6 `ConflictException` em vez de `IllegalStateException`

Criamos `ConflictException` em `application/exception` (junto de `BadRequestException`, `NotAllowedException` e `ResourceNotFoundException`).

Por quê? Na etapa 5, cada exceção será mapeada para um código HTTP. Se mapearmos a `IllegalStateException` para 409, qualquer `IllegalStateException` do Java ou de uma biblioteca (um bug sem relação com conflito) também viraria 409 e esconderia o erro. Com uma exceção **só nossa**, o mapeamento pega apenas o que lançamos de propósito. O nome diz o **conflito**, não o número do código.

Trocar a `IllegalStateException` nos outros Services (`RegistrationService`, `CalendarService`) ficou para a **etapa 5**.

---

## 6. Pendências

- Trocar a `IllegalStateException` por `ConflictException` nos outros Services (etapa 5).
- `IllegalArgumentException` do `defineMatchScore`: decidir o mapeamento na etapa 5.
- Os avisos "nunca é usado" somem quando o Controller existir.
- Dialeto SQL do IntelliJ.
- Aprovações simultâneas podem passar do `seatLimit`.
- Ajustar a documentação antiga: o total de pontos passou a ser pontos dos jogos − dedução.

---

## 7. Ponto de partida do dia 21 (18/12/2026)

**Etapa 4, item 9: corrigir placar.** Antes do código, decidir o desenho:

1. **O pedido:** reaproveitar o `MatchResultRequest` ou criar um record próprio? O que muda entre registrar e corrigir?
2. **A regra do estado:** a correção só vale se `isScoreDefined()`. Qual exceção lança se o jogo ainda não tem placar?
3. **A classificação:** corrigir o placar muda a `Standing` dos dois times? Isso é o item 10; decidir como o item 9 se comporta agora, sem adiantar a etapa.

Depois seguem os itens 10 a 14.

---

## 8. Sugestão de commits (Conventional Commits)

Sugestões para você adaptar, não commits que já foram feitos:

- `feat: add match result registration use case` (o `MatchService.registerMatchResult`)
- `feat: add ConflictException for state conflicts`
- `refactor: simplify score validation in Match` (remoção dos métodos redundantes e o `isScoreDefined`/`hasNoScore`)
