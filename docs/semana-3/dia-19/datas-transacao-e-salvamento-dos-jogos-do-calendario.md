# Dia 19 (16/12/2026): datas, transação e salvamento dos jogos do calendário

Etapa 4 (regras de negócio), item 7 (gerar calendário de pontos corridos): **fechado hoje**.

## 1. Resumo do dia

Hoje terminamos o `CalendarService.generateCalendar`. Faltavam três coisas:

1. Decidir **onde** calcular a data de cada rodada e usar o intervalo que vem no pedido (`matchIntervalDays`).
2. Decidir como proteger a geração para que ela seja "tudo ou nada" (`@Transactional`).
3. **Criar e salvar** os objetos `Match` no lugar do comentário `// criar o match`.

No caminho, você encontrou e corrigiu dois erros reais (o mando de campo ignorado e o `saveAll` no lugar errado) e conferiu no papel o número de jogos para 4 e para 5 times.

## 2. De onde partimos

Ao fim do dia 18 já existiam:

- as validações do `generateCalendar` (entrada inválida = 400, organizador errado = 403, inscrições ainda abertas = 400, menos de 2 times aprovados, calendário já gerado);
- o algoritmo do turno único (cada time enfrenta todos os outros uma vez), com `Team`, com inversão de mando nas rodadas pares e com folga para número ímpar de times;
- a regra da data: a rodada 1 cai em `firstMatchDate`, e cada rodada seguinte soma mais um intervalo.

## 3. Passo a passo do que fizemos

### 3.1 Calculando a data de cada rodada

O código ficou assim, logo no começo do laço das rodadas:

```java
LocalDateTime matchDate = calendarGenerationRequest.firstMatchDate()
        .plusDays((long) (matchDay - 1) * calendarGenerationRequest.matchIntervalDays());
```

**O que isso faz.** Pega a data do primeiro jogo e soma `(rodada − 1) × intervalo` dias.

Exemplo com `firstMatchDate` = 06/02/2027 e `matchIntervalDays` = 7:

| Rodada | Conta | Data |
|---|---|---|
| 1 | 6/02 + 0 × 7 dias | 06/02 |
| 2 | 6/02 + 1 × 7 dias | 13/02 |
| 3 | 6/02 + 2 × 7 dias | 20/02 |

**Por que `matchDay - 1`.** A rodada 1 precisa cair na própria data inicial, sem somar nada. Se usássemos `matchDay`, a primeira rodada já seria "uma semana depois".

**Por que `plusDays`.** `LocalDateTime` é imutável: `plusDays` não altera a data original, ele **devolve uma nova data**. Por isso o resultado é guardado em `matchDate`.

**Por que o `(long)`.** O método `plusDays` recebe um `long`. Fazendo o *cast* (conversão) de `(matchDay - 1)` para `long` antes de multiplicar, a conta inteira é feita em `long`, e não existe risco de estouro de `int` na multiplicação.

**Por que no laço das rodadas e não no dos jogos.** Todos os jogos de uma mesma rodada têm a **mesma data**. O que muda a data é só o número da rodada. Se o cálculo ficasse no laço dos jogos, a mesma conta seria refeita várias vezes por rodada, sempre dando o mesmo resultado. Calcular uma vez por rodada, no laço de fora, é mais claro e mais barato. Regra prática: *o que só depende do laço de fora deve ser calculado no laço de fora*.

### 3.2 Transação: o "tudo ou nada"

O método `generateCalendar` tem a anotação `@Transactional`.

- **Transação** é um conjunto de operações no banco que o sistema trata como **uma coisa só**.
- **Atomicidade** é a propriedade "ou tudo acontece, ou nada acontece".
- **Rollback** é o desfazer: se der erro no meio, o que já foi gravado dentro da transação é desfeito.

Por que isso importa aqui? Imagine que a geração gravasse 6 jogos e falhasse no sétimo. Sem transação, ficariam 6 jogos no banco. Como o `existsByEditionId` passaria a responder "já existe calendário", **não seria mais possível gerar de novo**, e o calendário ficaria pela metade para sempre. Com `@Transactional`, qualquer falha desfaz tudo e o organizador pode tentar outra vez.

Detalhes importantes:

- Por padrão o Spring faz rollback quando a exceção é uma `RuntimeException` (ou um `Error`). Todas as suas exceções (`BadRequestException`, `NotAllowedException`, `ResourceNotFoundException`, `IllegalStateException`) são `RuntimeException`, então estão cobertas.
- O Spring aplica a transação por meio de um **proxy** (um "objeto intermediário" que cuida da transação antes e depois do método). Por isso a anotação deve ficar no método **público** chamado de fora. Chamar um método da própria classe passa por dentro e **não** passa pelo proxy; então, se um dia o código for dividido em métodos privados, o `@Transactional` continua no público e vale para tudo.
- Neste projeto, o import usado é `org.springframework.transaction.annotation.Transactional`.

### 3.3 A lista `matches` e o `saveAll`

Duas escolhas que fizemos:

```java
List<Match> matches = new ArrayList<>();   // antes dos laços
// ... laços criam os Match e fazem matches.add(match);
matchRepository.saveAll(matches);          // depois dos laços
```

**Por que uma lista e um único `saveAll`, e não um `save` por jogo.**
Dentro de uma transação o resultado final é o mesmo, então a escolha é de **clareza**. Separar "montar" de "gravar" deixa o método fácil de ler: primeiro o laço só constrói os jogos na memória, depois uma linha grava tudo. Também permite conferir o tamanho da lista antes de gravar.

**Por que a lista é declarada fora dos laços (escopo de variável).**
Uma variável só existe dentro do bloco `{ ... }` em que foi declarada. Se a lista fosse declarada dentro do laço de rodadas, seria **recriada vazia a cada rodada** e deixaria de existir quando o laço terminasse; assim, o `saveAll` não a enxergaria. Declarada logo antes do primeiro `for`, ela vive durante todo o método e acumula os jogos de todas as rodadas.

**Por que `new Match(...)` não grava nada.** Criar o objeto só o monta na memória. A gravação só acontece no `saveAll`.

### 3.4 Criando o `Match`

```java
Match match = new Match(edition, homeTeam, awayTeam, matchDay, matchDate);
matches.add(match);
```

O construtor da `Match` pede, nessa ordem: `edition`, `homeTeam`, `awayTeam`, `matchDay`, `matchDate`. Os placares (`homeScore` e `awayScore`) **nascem `null`**, o que significa "jogo ainda não disputado". Isso é importante lá na frente: é isso que permite saber se o campeonato terminou (nenhum jogo com placar `null`).

### 3.5 Os dois erros que você achou e corrigiu

**Erro 1: o mando de campo era ignorado.**
Na primeira versão a criação era:

```java
Match match = new Match(edition, teams.get(i), teams.get(n - 1 - i), matchDay, matchDate);
```

Mas o `if` que inverte o mando nas rodadas pares trocava apenas as variáveis `homeTeam` e `awayTeam`. Como o `new Match` lia direto da lista `teams`, a troca era **jogada fora**. O IntelliJ avisava com um sublinhado nas linhas da troca: ele marca quando um valor é atribuído e nunca lido.
Correção: usar `homeTeam` e `awayTeam` no construtor.
Lição: *depois de ajustar uma variável, use essa variável; e um sublinhado do IntelliJ de "valor nunca usado" quase sempre indica um bug de verdade.*

**Erro 2: o `saveAll` estava dentro do laço das rodadas.**
A indentação mostrava que ele ficava antes da chave que fecha o laço do `matchDay`. Com 4 times (3 rodadas) ele rodaria 3 vezes: com 2, depois 4, depois 6 jogos na lista, salvando os mesmos objetos repetidamente. Seria trabalho repetido sem necessidade e o código passaria uma ideia errada do que faz.
Correção: mover o `saveAll` para **depois** da chave que fecha o laço.
Lição: *a chave `}` decide onde o laço termina. Clicar numa chave no IntelliJ destaca a chave par, o que ajuda a ver o que está dentro de quê.*

### 3.6 Um detalhe sobre o `continue`

Quando um dos times é `null` (a folga), o `continue` **só pula para o próximo `i`**. Ele não pula a rotação dos times que vem no fim da rodada. É o que garante que, mesmo na rodada com folga, a lista gire normalmente.

### 3.7 Conferindo os números no papel

| Times | `n` no código | Rodadas | Pares por rodada | Jogos reais por rodada | Total |
|---|---|---|---|---|---|
| 4 | 4 | 3 | 2 | 2 | 6 |
| 5 | 6 (entra um `null`) | 5 | 3 | 2 (um par tem o `null` e cai no `continue`) | 10 |

Conferência cruzada: num turno único cada time enfrenta cada outro uma vez, então o total de confrontos é o número de pares diferentes. Com 4 times: A-B, A-C, A-D, B-C, B-D, C-D = 6. Com 5 times: 10. Bate nos dois casos. A fórmula geral é **n × (n − 1) ÷ 2**, com `n` sendo o número de times reais.

## 4. Como ficou o método (resumo comentado)

```java
@Transactional
public void generateCalendar(CalendarGenerationRequest calendarGenerationRequest) {
    // ... validações (400, 403, período, mínimo de 2 times, calendário já gerado) ...

    List<Team> teams = /* times das inscrições APPROVED */;
    if (teams.size() % 2 != 0) { teams.add(null); }   // folga para número ímpar
    int n = teams.size();

    List<Match> matches = new ArrayList<>();           // fora dos laços

    for (int matchDay = 1; matchDay < n; matchDay++) {
        LocalDateTime matchDate = calendarGenerationRequest.firstMatchDate()
                .plusDays((long) (matchDay - 1) * calendarGenerationRequest.matchIntervalDays());

        for (int i = 0; i < n / 2; i++) {
            Team homeTeam = teams.get(i);
            Team awayTeam = teams.get(n - 1 - i);
            if (homeTeam == null || awayTeam == null) { continue; }   // folga: não vira Match

            if (i == 0 && matchDay % 2 == 0) { /* inverte o mando do jogo do primeiro time */ }

            Match match = new Match(edition, homeTeam, awayTeam, matchDay, matchDate);
            matches.add(match);
        }

        Team lastTeam = teams.remove(n - 1);           // giro: o último vai para a posição 1
        teams.add(1, lastTeam);
    }

    matchRepository.saveAll(matches);                  // uma vez só, depois dos laços
}
```

## 5. Glossário (termos de hoje)

- **Transação:** conjunto de operações no banco tratado como uma unidade só.
- **Atomicidade:** ou tudo acontece, ou nada acontece.
- **Rollback:** desfazer o que a transação já tinha feito quando algo falha.
- **`@Transactional`:** anotação que diz ao Spring para rodar o método dentro de uma transação.
- **Proxy:** objeto intermediário que o Spring cria para cuidar de coisas como a transação antes e depois do método.
- **`RuntimeException`:** exceção que não precisa ser declarada no método; é a que provoca rollback por padrão.
- **Escopo de variável:** a região do código (o bloco `{ }`) em que a variável existe.
- **Laço aninhado:** um `for` dentro de outro `for`.
- **`ArrayList` / `List`:** lista que cresce conforme se adiciona elementos com `add`.
- **`saveAll`:** método do Spring Data que grava uma coleção inteira de entidades.
- **`LocalDateTime`:** data e hora sem fuso; é imutável.
- **`plusDays`:** devolve uma nova data com dias a mais.
- **Cast `(long)`:** converte um valor para outro tipo numérico.
- **Teste de mesa:** simular o código no papel, linha por linha.
- **Mando de campo:** quem joga em casa (`homeTeam`).
- **Turno único / pontos corridos:** todos contra todos uma vez.
- **Método do círculo:** técnica em que um time fica fixo e os outros giram para formar as rodadas.

## 6. Pontos de atenção que continuam abertos

- Nomes definitivos das exceções de 409 (hoje `IllegalStateException`, provisória).
- Dialeto SQL do IntelliJ.
- Aprovações simultâneas podem passar do `seatLimit`.
- Ao implementar classificação e consultas, manter a regra já documentada: total de pontos = "pontos dos jogos − dedução".
- Ainda não há Controller (etapa 5) nem testes automatizados (etapa 7); por enquanto o `generateCalendar` foi conferido no papel e no `MainTest` do algoritmo.

## 7. Quanto falta na etapa 4

Itens prontos: 1 a 7 (cadastrar Organizer, criar League, criar Edition, cadastrar Team, criar Registration, aprovar ou rejeitar inscrição, gerar calendário).

Itens que faltam (7): 8 registrar placar, 9 corrigir placar, 10 atualizar classificação, 11 aplicar dedução de pontos, 12 consultar a classificação, 13 consultar os jogos da edição, 14 consultar as inscrições da edição.

## 8. Ponto de partida do dia 20 (17/12/2026)

Etapa 4, **item 8 (registrar placar)**, ainda na fase de desenho, antes de qualquer código:

1. O que o pedido de placar precisa carregar?
2. Quem pode registrar o placar?
3. O que acontece se o jogo já tiver placar? (corrigir é o item 9, separado)

Depois seguem os itens 9 a 14.
