# Dia 22 (19/12/2026) — Recalculo da classificacao e a consulta dos jogos

**Etapa 4 (regras de negocio), item 10: atualizar a classificacao.**
Hoje nao foi escrito o metodo final. O dia foi de **desenho** e de **tres consultas nos repositorios**, e o desenho do recalculo ficou quase pronto.

---

## 1. Onde estavamos

Os itens 1 a 9 da etapa 4 estavam prontos: cadastrar Organizer, League, Edition e Team, criar Registration, aprovar e rejeitar, gerar calendario, registrar placar e corrigir placar. Faltavam os itens 10 a 14.

O item 10 responde a uma pergunta: **quando um placar muda, como a tabela de classificacao (a `Standing`) fica certa?**

---

## 2. Quando o recalculo precisa rodar

Voce respondeu que precisa rodar **depois de registrar** e **depois de corrigir** um placar.

O exemplo que voce deu: um jogo registrado como 2x1 e depois corrigido para 1x1.

| Time | Antes da correcao (2x1) | Depois da correcao (1x1) |
|---|---|---|
| Quem tinha vencido | 3 pontos | 1 ponto |
| Quem tinha perdido | 0 ponto | 1 ponto |

Se a classificacao nao fosse atualizada depois da correcao, o vencedor continuaria com 3 pontos e o perdedor com 0, o que ficaria errado.

**Consequencia:** um jogo envolve **dois times**, entao cada placar registrado ou corrigido atualiza **duas Standings**: a do mandante e a do visitante.

---

## 3. O caminho do Match ate a Standing

Quando o Service recebe um jogo (`Match`), ele precisa chegar na `Standing` de cada time. O caminho:

1. Do `Match` pega a **edicao** e o **time**.
2. Busca a **`Registration`** por edicao + time. O par e unico (voce garantiu isso no Service e no banco), entao identifica uma inscricao so.
3. Busca a **`Standing`** ligada a essa Registration.

Por que nao direto do time para a Standing? Porque a `Standing` se liga a `Registration` (relacao 1 para 1), e nao ao `Team`.

### As duas consultas desse caminho

```java
// RegistrationRepository
Optional<Registration> findByEditionIdAndTeamId(UUID editionId, UUID teamId);

// StandingRepository
Optional<Standing> findByRegistrationId(UUID registrationId);
```

**Por que `Optional`?** Uma busca pode nao achar nada. O `Optional` obriga a decidir o que fazer nesse caso (voce ja usa `orElseThrow` com `ResourceNotFoundException`), em vez de receber `null` e tomar um `NullPointerException` mais tarde.

**O erro que voce achou sozinho:** a primeira versao do `findByRegistrationId` tinha **dois parametros** (`UUID teamId, UUID registrationId`). O nome do metodo tem **uma condicao** (`RegistrationId`), entao precisa de **um parametro**. O Spring Data monta a consulta lendo o nome do metodo, e o numero de condicoes precisa bater com o numero de parametros. Se tivesse subido assim, a aplicacao falharia na inicializacao.

---

## 4. A terceira consulta: os jogos de um time

Para recalcular a Standing de um time, o Service precisa da **lista de jogos** que contam. Os filtros, montados em palavras por voce:

- jogos da **edicao** X
- **E** (o time e o **mandante** **OU** o **visitante**)
- **E** o **placar ja esta definido** (jogo ja disputado)

O `existsByEditionId` que ja existia so responde sim ou nao e so olha a edicao. Faltava uma consulta nova.

### 4.1 Por que o placar tem dois filtros

Voce chegou a pensar em checar so um campo. O raciocinio:

- Pela regra do modelo, os dois placares vem **juntos ou nenhum**. Entao, nos dados normais, checar um basta.
- Mas um jogo **inconsistente** (so `homeScore` preenchido) entraria na lista se so o `homeScore` fosse checado. Na hora de ler o `awayScore` (um `Integer` nulo) para comparar gols, o Java tentaria converter `null` em `int` e lancaria um **`NullPointerException`**.

Por isso a consulta checa **os dois campos** como nao nulos.

### 4.2 O problema do `Or` no nome do metodo

Se voce escrevesse tudo no nome (derived query):

`EditionId And HomeTeamId Or AwayTeamId And HomeScoreNotNull ...`

O Spring Data **nao aceita parenteses** no nome, e o banco resolve o `And` antes do `Or`. O resultado seriam **dois grupos**:

- **Grupo 1:** edicao **E** time e mandante
- **Grupo 2:** time e visitante **E** placares nao nulos

E cada grupo perderia filtros:

- Um jogo de **outra edicao** com o time como visitante **entraria** (o grupo 2 nao tem filtro de edicao).
- Um jogo **nao disputado** com o time como mandante **entraria** (o grupo 1 nao tem filtro de placar).

A lista ficaria errada nos dois casos.

### 4.3 As tres opcoes

| Opcao | Como funciona | Vantagem | Desvantagem |
|---|---|---|---|
| A | Duas consultas, uma para cada lado do time; o Service junta as listas | Nomes sem `Or`, so usa o que voce ja sabe | Dois nomes compridos e duas idas ao banco |
| B | Uma consulta com `@Query` (JPQL), com parenteses de verdade | Uma consulta so; le como a frase que voce montou | Tecnica nova; o texto e uma String, so da erro ao subir a aplicacao |
| C | Busca todos os jogos da edicao com placar definido e filtra o time no Java | Consulta curta | Traz jogos que nao interessam |

**Voce escolheu a opcao B**, achando um aprendizado a mais.

### 4.4 A consulta com `@Query`

Tres ideias novas:

1. **JPQL fala de classes e campos, nao de tabelas e colunas.** Voce escreve `Match` e `homeScore` (como estao no Java), e nao `matches` e `home_score` (como estao no MySQL).
2. **Todo `@Query` precisa de um apelido** para a entidade (aqui, `m`), e os campos se acessam com ponto (`m.homeScore`).
3. **Parametros entram com `:nome`** dentro do texto, e o metodo recebe cada um com `@Param("nome")`.

**Sua primeira tentativa** tinha `m.homeScore = :homeScore AND m.awayScore = :awayScore`. Isso traria os jogos com um placar **igual a certos valores**, e o recalculo precisa de jogos com placar **ja definido**. A palavra-chave certa e `IS NOT NULL`.

**A versao final, no `MatchRepository`:**

```java
@Query("SELECT m FROM Match m WHERE m.edition.id = :editionId AND " +
       "(m.homeTeam.id = :teamId OR m.awayTeam.id = :teamId) " +
       "AND m.homeScore IS NOT NULL AND m.awayScore IS NOT NULL")
List<Match> findMatchesByEditionAndTeamAndScoreDefined(
        @Param("editionId") UUID editionId,
        @Param("teamId") UUID teamId);
```

Por que cada pedaco esta certo:

- `m.edition.id = :editionId` — filtra a edicao navegando de `edition` ate o `id`.
- `(m.homeTeam.id = :teamId OR m.awayTeam.id = :teamId)` — os **parenteses** fazem o `OR` valer so entre mandante e visitante, sem vazar para o resto.
- `IS NOT NULL` nos dois placares — deixa de fora o jogo nao disputado e o jogo inconsistente.
- So entram dois parametros, que e o que o recalculo tem na mao.
- Retorno `List<Match>`: lista vazia e um resultado valido (time sem jogos disputados), entao nao precisa de `Optional`.

**Onde a consulta fica:** a consulta devolve objetos `Match`, entao vai no **`MatchRepository`**, na pasta `domain`, junto do `existsByEditionId`.

### 4.5 O nome do metodo

Voce passou por quatro versoes:

1. `findMatches` — funciona, mas nao diz quais jogos.
2. `findEditionAndTeamsAndScoreDefined` — `find` seguido de `Edition` sugere que devolve uma `Edition`; e `Teams` no plural, mas a consulta recebe um time so.
3. `findMatchesByEditionAndByTeamAndByScoreDefined` — `By` repetido.
4. **`findMatchesByEditionAndTeamAndScoreDefined`** — o nome final: `Matches` diz o que devolve, um `By` marca onde comecam os filtros e `And` separa um do outro, igual ao `findByEditionIdAndTeamId`.

Como o `@Query` manda, o Spring nao le o nome do metodo. O nome e so para **voce** entender o codigo daqui a um mes.

---

## 5. O desenho do recalculo (`updateStanding`)

### 5.1 Somar em cima ou zerar e somar tudo?

Exemplo: o time venceu um jogo 2x1, depois o jogo foi corrigido para 1x1.

| Abordagem | points | wins | draws | matches | goalsFor | goalsAgainst |
|---|---|---|---|---|---|---|
| Somar em cima do que ja esta | 4 | 1 | 1 | 2 | 3 | 2 |
| Zerar e somar todos os jogos | 1 | 0 | 1 | 1 | 1 | 1 |

Foi **um jogo so**, e a primeira abordagem diz que o time jogou 2 e ainda guarda a vitoria velha. A segunda da o resultado certo.

**Conclusao:** o `updateStanding` **zera os contadores** e depois **soma todos os jogos da lista**. Assim o recalculo sempre reflete o que esta nos jogos, nao importa quantas vezes seja chamado.

### 5.2 O que o recalculo zera (e o que nao)

- **Zera os sete campos de jogo:** `points`, `wins`, `draws`, `losses`, `matches`, `goalsFor`, `goalsAgainst`.
- **Nao zera a `pointsDeduction`.** Se zerasse, a punicao sumiria a cada recalculo.

### 5.3 O total de pontos

O `points` guarda **so os pontos dos jogos**. O total e **calculado so quando alguem le** (pontos dos jogos menos a deducao), do mesmo jeito que o saldo de gols. Assim o recalculo nunca mexe na punicao.

### 5.4 O laco, jogo a jogo

Para cada jogo da lista:

**Passo 1 — descobrir o lado do time.** Compara o id do time com o do `homeTeam`: se for igual, e o mandante; senao, e o visitante. **Basta uma comparacao**, porque a consulta garante que o time esta no jogo (mandante ou visitante) e a regra do `Match` garante que ele nao e os dois (mandante diferente de visitante).

**Passo 2 — gols pro e contra, conforme o lado.**

| Lado | Gols pro | Gols contra |
|---|---|---|
| Mandante | `homeScore` | `awayScore` |
| Visitante | `awayScore` | `homeScore` |

Podem ser guardados em variaveis `int`: a consulta ja tirou os jogos com placar nulo, entao nao ha risco de `NullPointerException` na conversao de `Integer` para `int` (unboxing).

**Passo 3 — o que muda em todo jogo.**

- `matches` +1
- `goalsFor` + gols pro do jogo
- `goalsAgainst` + gols contra do jogo

Somar 0 (por exemplo, `goalsAgainst` num 3x0) nao muda nada. O laco soma sempre, sem um `if` extra para pular o zero: o resultado e o mesmo e o codigo fica mais simples.

**Passo 4 — o que muda por resultado.**

| Resultado | Condicao | Campos que mudam |
|---|---|---|
| Vitoria | gols pro > gols contra | `points` +3 e `wins` +1 |
| Empate | gols pro == gols contra | `points` +1 e `draws` +1 |
| Derrota | gols pro < gols contra | `points` +0 e `losses` +1 |

Voce descobriu a tabela comparando tres jogos isolados (2x2, 3x0 e 0x1) e vendo o que mudava em cada um. A derrota **nao pode ficar sem somar nada**: senao `matches` subiria sem `wins`, `draws` ou `losses` subirem junto, e a regra `matches = wins + draws + losses` ficaria quebrada.

### 5.5 O pseudocodigo completo (feito por voce)

```
antes do laco:
  zera points, wins, draws, losses, matches, goalsFor, goalsAgainst
  (a pointsDeduction NAO entra)

para cada jogo da lista:
  1. se o time e o mandante:  goalsFor = homeScore,  goalsAgainst = awayScore
     senao (visitante):       goalsFor = awayScore,  goalsAgainst = homeScore
  2. em todo jogo soma: matches +1, goalsFor, goalsAgainst
  3. se goalsFor > goalsAgainst:  points +3 e wins +1
     senao se goalsFor == goalsAgainst:  points +1 e draws +1
     senao:  points +0 e losses +1
```

**Atencao com os nomes:** `goalsFor` aparece com **dois sentidos**: os gols **deste jogo** e o **total acumulado** na `Standing`. Na hora de escrever o codigo, voce precisa diferenciar os dois (por exemplo, com nomes que digam "deste jogo").

---

## 6. Onde cada parte fica (Service ou Standing)

Decisoes do dia:

- As somas ficam **dentro da `Standing`**. Ela usa `@Getter` sem setters; se as somas ficassem no Service, ele teria que abrir os campos para fora, e a `Standing` perderia o controle do proprio estado (por exemplo, `matches` poderia ficar diferente de `wins + draws + losses`).
- A `Standing` chega no time sozinha: ela tem a `registration`, que guarda o `team`, e o `getId()` do time resolve a comparacao do lado.
- A `Standing` **nao tem repositorio** e nao deve ter. Pela regra do modelo, o que precisa de dados de fora (buscas no banco) fica no **Service**.

**Divisao:**

- **Service:** busca a `Registration` por edicao + time, a `Standing` pela `Registration` e os jogos do time; entrega para a `Standing`.
- **Standing:** zera, percorre os jogos, descobre o lado, soma.

---

## 7. Ponto de partida do dia 23 (20/12/2026)

**Fazer antes de tudo:**

1. Subir a aplicacao para validar o `@Query` (ele so e validado na inicializacao; erro de nome de campo aparece no log).
2. Se subir sem erro, commit com `feat` dos tres repositorios.

**Decisoes que faltam:**

- O metodo de recalculo da `Standing` recebe **a lista de jogos de uma vez** ou **um jogo de cada vez**? Lembrando que o recalculo precisa **zerar antes** de somar. Se recebesse um jogo por vez, quem zeraria os contadores, e quantas vezes?
- A divisao em duas listas: o que fica no Service (as tres buscas, em ordem) e o que fica na `Standing`.

**Depois disso:**

- Escrever o codigo.
- Decidir onde o `updateStanding` e chamado: depois de registrar e depois de corrigir placar, **para os dois times** do jogo.
- Itens 11 a 14 (aplicar deducao de pontos e as tres consultas).

**Pendencias gerais:** trocar `IllegalStateException` por `ConflictException` nos outros Services e mapear a `IllegalArgumentException` do `defineMatchScore` (etapa 5); dialeto SQL do IntelliJ; aprovacoes simultaneas acima do `seatLimit`; ajustar a documentacao antiga do total de pontos (pontos dos jogos menos a deducao).

---

## 8. Resumo em uma tabela

| O que | Decisao |
|---|---|
| Quando recalcular | Depois de registrar e depois de corrigir placar |
| Quantas Standings por jogo | Duas (mandante e visitante) |
| Caminho | Match -> Registration (edicao + time) -> Standing |
| Consulta da Registration | `Optional<Registration> findByEditionIdAndTeamId(UUID, UUID)` |
| Consulta da Standing | `Optional<Standing> findByRegistrationId(UUID)` |
| Consulta dos jogos | `@Query` (JPQL) com `OR` entre parenteses e `IS NOT NULL` nos dois placares |
| Nome da consulta dos jogos | `findMatchesByEditionAndTeamAndScoreDefined` |
| Recalculo | Zera sete campos e soma todos os jogos da lista |
| `pointsDeduction` | Nao e zerada; total calculado so na leitura |
| Onde ficam as somas | Dentro da `Standing` |
| Onde ficam as buscas | No Service |
