# Dia 17 (14/12/2026): geração do calendário em turno único

**Etapa 4 (regras de negócio), item 7: gerar o calendário de pontos corridos.**

## Resumo do dia

| Feito | Falta |
|---|---|
| Algoritmo de rodadas entendido no papel | Criar o `Match` dentro do laço |
| Equilíbrio de mando (casa e fora) | Decidir o `matchDate` |
| Número ímpar de times (folga) | Salvar os jogos no banco |
| Teste no `MainTest` | Pensar na transação |
| Consulta `findByEditionIdAndStatus` | Apagar o `MainTest` e commitar |
| Algoritmo adaptado no `CalendarService` | |

---

## 1. O problema

Num **turno único**, cada time enfrenta cada um dos outros **uma única vez**. Uma **rodada** é um grupo de jogos em que cada time joga no máximo uma vez.

Antes deste trecho, o `generateCalendar` já faz cinco verificações:

| Verificação | Por quê |
|---|---|
| A edição existe | Não há calendário de algo inexistente |
| Quem pede é o organizador da edição | Outro organizador não pode mexer nela |
| As inscrições já terminaram | Um time aprovado depois ficaria sem jogos |
| Há pelo menos 2 times aprovados | Um time sozinho não joga |
| Ainda não há jogos da edição | Evita calendário duplicado |

---

## 2. O método do giro

### A ideia

Os times ficam em duas linhas. Quem está na mesma coluna se enfrenta. O **A fica parado** e os outros giram uma casa no sentido horário.

| Rodada | Disposição | Jogos (antes de ajustar o mando) |
|---|---|---|
| 1 | A B / D C | A x D, B x C |
| 2 | A D / C B | A x C, D x B |
| 3 | A C / B D | A x B, C x D |

Uma quarta rodada repetiria a primeira. Isso é esperado: o A tem 3 adversários e já enfrentou todos.

### A disposição vira uma lista

Lendo no sentido horário (cima da esquerda para a direita, baixo da direita para a esquerda):

```text
índice:     0  1  2  3
rodada 1:   A  B  C  D
rodada 2:   A  D  B  C
rodada 3:   A  C  D  B
```

**Índice** é a posição de um elemento na lista. Em Java começa em 0, então numa lista de 4 o último índice é 3.

### Os números

Com `n` posições (`n` par):

| Pergunta | Fórmula | 4 times | 6 times |
|---|---|---|---|
| Quantas rodadas? | `n - 1` | 3 | 5 |
| Jogos por rodada? | `n / 2` | 2 | 3 |
| Total de jogos? | `(n - 1) * n / 2` | 6 | 15 |
| Adversário do índice `i`? | `n - 1 - i` | 0x3, 1x2 | 0x5, 1x4, 2x3 |

**Por que `n - 1 - i`?** Os índices de cada par somam sempre `n - 1`. Sabendo um, o outro é a soma menos ele. Com `n - i`, para `i = 0` sairia 4, um índice que não existe numa lista de 4.

**Por que `i < n / 2`?** Se o laço fosse até `n`, os índices 2 e 3 gerariam D x A e C x B, ou seja, os mesmos jogos com os lados invertidos.

---

## 3. Equilíbrio de mando

O time da esquerda é o **mandante** (joga em casa). Como o A nunca sai do índice 0, ele seria mandante em todas as rodadas.

A correção: no jogo do A (`i == 0`), nas rodadas pares (`% 2 == 0`), os lados são trocados.

- `%` é o operador de **resto da divisão**: `4 % 2` é 0 (par), `3 % 2` é 1 (ímpar).
- `&&` significa **“e”**: as duas condições precisam ser verdadeiras.

Para trocar dois valores é preciso uma **variável temporária**. Se você fizer `a = b; b = a;`, o valor original de `a` se perde e as duas ficam iguais.

Resultado com 4 times (casa / fora): A 2/1, B 1/2, C 2/1, D 1/2. Cada um joga 3 vezes, então diferença de 1 é o melhor possível.

Simulei o mesmo algoritmo para 2 a 10 times: com número ímpar de times, todos ficam com casa e fora iguais; com número par, a diferença é sempre de 1.

---

## 4. Número ímpar de times

Entra uma **posição fantasma** (em inglês, *bye*), representada por `null`. Quem cai com ela **folga** na rodada.

- `null` significa “nenhum objeto”.
- `||` significa **“ou”**: basta uma condição ser verdadeira. O fantasma gira, então pode cair de qualquer lado.
- `continue` abandona a volta atual do laço e passa para o próximo `i`.

### Por que a folga não é salva no banco

1. Ela já está implícita: quem não aparece na rodada folgou.
2. A tabela `matches` não aceitaria um jogo sem adversário.
3. Um jogo de folga teria placar `null` para sempre, e o campeonato nunca terminaria.

### A ordem importa

```java
int n = times.size();   // n = 5
times.add(null);        // a lista passa a ter 6, mas n continua 5
```

`int n` guarda uma **cópia do valor naquele momento**. Ele não se atualiza quando a lista cresce. Por isso o `int n` vem **depois** do `if`.

### Teste com 5 times

| Rodada | Jogos | Folga |
|---|---|---|
| 1 | B x E, C x D | A |
| 2 | E x A, B x C | D |
| 3 | A x D, E x C | B |
| 4 | C x A, D x B | E |
| 5 | A x B, D x E | C |

São 10 jogos, sem repetição, cada time com uma folga, 2 jogos em casa e 2 fora.

### O `MainTest`: o teste antes do `CalendarService`

Antes de mexer no `CalendarService`, o algoritmo foi testado numa classe separada, a `MainTest`. Nela os times são só textos (`String`) e os jogos são impressos no console, sem banco, repositórios ou Spring. Assim dá para conferir as rodadas rapidamente e, se algo der errado, saber que o problema está no algoritmo.

Ela é **temporária**: não faz parte da aplicação e deve ser apagada antes do commit.

```java
import java.util.ArrayList;
import java.util.List;

public class MainTest {
    public static void main(String[] args){

        List<String> times = new ArrayList<>(List.of("time A", "time B", "time C", "time D", "time E"));

        if (times.size() % 2 != 0){
            times.add(null);
        }

        int n = times.size();

        for (int rodadas = 1; rodadas < n; rodadas++){

            for (int i = 0; i < n / 2; i++){
                String primeiroTime = times.get(i);
                String segundoTime = times.get(n - 1 - i);

                if (primeiroTime == null || segundoTime == null){
                    continue;
                }

                if (i == 0 && rodadas % 2 == 0) {
                    String temp = primeiroTime;
                    primeiroTime = segundoTime;
                    segundoTime = temp;
                }
                System.out.println("Rodada " + rodadas + ": " + primeiroTime + " x " + segundoTime);
            }
            String ultimoTime = times.remove(n - 1);
            times.add(1, ultimoTime);
        }
    }
}
```

**O erro encontrado no teste:** na primeira versão, o `int n = times.size();` estava **antes** do `if`. Com 5 times, `n` ficava 5 enquanto a lista passava a ter 6 elementos, e o último nunca era alcançado. A versão acima já está corrigida.

**Do teste para o service:**

| `MainTest` | `CalendarService` |
|---|---|
| `String` | `Team` |
| `times` | `teamsForCalendar` |
| `rodadas` | `matchDay` |
| `primeiroTime` / `segundoTime` | `homeTeam` / `awayTeam` |
| `temp` / `ultimoTime` | `tempTeam` / `lastTeam` |
| `System.out.println` | `// criar o match` (próximo passo) |

### Teste de mesa completo: 4 times (par)

É o teste de mesa que fiz, atualizado com os `if` da troca de mando e da folga, que entraram no código depois.

```text
primeira execução:

times.size() = 4
4 % 2 != 0 é falso, então não entra no if
int n = times.size() = 4

entra no primeiro for, rodada = 1, é menor que n = 4

entra no segundo for, i = 0, é menor que n/2 = 2
primeiroTime = time A
segundoTime = time D
imprime: Rodada 1: time A x time D

entra no segundo for de novo, i = 1, é menor que n/2 = 2
primeiroTime = time B
segundoTime = time C
imprime: Rodada 1: time B x time C

aí sai do segundo for, porque i iria valer 2 e não é menor que n/2 = 2
ele executa o String ultimoTime = times.remove(4 - 1) = time D
times.add(1, ultimoTime): time D vai para a posição 1
então a lista fica: time A, time D, time B, time C

primeiro for de novo, rodada = 2, é menor que n = 4

entra no segundo for, i = 0, é menor que n/2 = 2
primeiroTime = time A
segundoTime = time C
i == 0 e rodada 2 é par, então troca o mando usando o temp:
primeiroTime = time C, segundoTime = time A
imprime: Rodada 2: time C x time A

entra no segundo for de novo, i = 1, é menor que n/2 = 2
primeiroTime = time D
segundoTime = time B
imprime: Rodada 2: time D x time B

aí sai do segundo for, porque i iria valer 2 e não é menor que n/2 = 2
ele executa o String ultimoTime = times.remove(4 - 1) = time C
times.add(1, ultimoTime): time C vai para a posição 1
então a lista fica: time A, time C, time D, time B

primeiro for de novo, rodada = 3, é menor que n = 4

entra no segundo for, i = 0, é menor que n/2 = 2
primeiroTime = time A
segundoTime = time B
imprime: Rodada 3: time A x time B

entra no segundo for de novo, i = 1, é menor que n/2 = 2
primeiroTime = time C
segundoTime = time D
imprime: Rodada 3: time C x time D

aí sai do segundo for, porque i iria valer 2 e não é menor que n/2 = 2
ele executa o String ultimoTime = times.remove(4 - 1) = time B
times.add(1, ultimoTime): time B vai para a posição 1
então a lista fica: time A, time B, time C, time D

primeiro for de novo, rodada = 4, não é menor que n = 4
então ele sai do primeiro for e termina a execução do programa.
```

### Teste de mesa completo: 5 times (ímpar)

```text
primeira execução:

times.size() = 5
5 % 2 != 0, então entra no if: times.add(null)
a lista fica: time A, time B, time C, time D, time E, null
int n = times.size() = 6

entra no primeiro for, rodada = 1, é menor que n = 6

entra no segundo for, i = 0, é menor que n/2 = 3
primeiroTime = time A
segundoTime = null
um dos dois é null, então executa o continue (folga, não imprime nada)

entra no segundo for de novo, i = 1, é menor que n/2 = 3
primeiroTime = time B
segundoTime = time E
imprime: Rodada 1: time B x time E

entra no segundo for de novo, i = 2, é menor que n/2 = 3
primeiroTime = time C
segundoTime = time D
imprime: Rodada 1: time C x time D

aí sai do segundo for, porque i iria valer 3 e não é menor que n/2 = 3
ele executa o String ultimoTime = times.remove(6 - 1) = null
times.add(1, ultimoTime): null vai para a posição 1
então a lista fica: time A, null, time B, time C, time D, time E

primeiro for de novo, rodada = 2, é menor que n = 6

entra no segundo for, i = 0, é menor que n/2 = 3
primeiroTime = time A
segundoTime = time E
i == 0 e rodada 2 é par, então troca o mando usando o temp:
primeiroTime = time E, segundoTime = time A
imprime: Rodada 2: time E x time A

entra no segundo for de novo, i = 1, é menor que n/2 = 3
primeiroTime = null
segundoTime = time D
um dos dois é null, então executa o continue (folga, não imprime nada)

entra no segundo for de novo, i = 2, é menor que n/2 = 3
primeiroTime = time B
segundoTime = time C
imprime: Rodada 2: time B x time C

aí sai do segundo for, porque i iria valer 3 e não é menor que n/2 = 3
ele executa o String ultimoTime = times.remove(6 - 1) = time E
times.add(1, ultimoTime): time E vai para a posição 1
então a lista fica: time A, time E, null, time B, time C, time D

primeiro for de novo, rodada = 3, é menor que n = 6

entra no segundo for, i = 0, é menor que n/2 = 3
primeiroTime = time A
segundoTime = time D
imprime: Rodada 3: time A x time D

entra no segundo for, i = 1, é menor que n/2 = 3
primeiroTime = time E
segundoTime = time C
imprime: Rodada 3: time E x time C

entra no segundo for, i = 2, é menor que n/2 = 3
primeiroTime = null
segundoTime = time B
um dos dois é null, então executa o continue (folga, não imprime nada)

aí sai do segundo for, porque i iria valer 3 e não é menor que n/2 = 3
ele executa o String ultimoTime = times.remove(6 - 1) = time D
times.add(1, ultimoTime): time D vai para a posição 1
então a lista fica: time A, time D, time E, null, time B, time C

primeiro for de novo, rodada = 4, é menor que n = 6

entra no segundo for, i = 0, é menor que n/2 = 3
primeiroTime = time A
segundoTime = time C
i == 0 e rodada 4 é par, então troca o mando usando o temp:
primeiroTime = time C, segundoTime = time A
imprime: Rodada 4: time C x time A

entra no segundo for, i = 1, é menor que n/2 = 3
primeiroTime = time D
segundoTime = time B
imprime: Rodada 4: time D x time B

entra no segundo for, i = 2, é menor que n/2 = 3
primeiroTime = time E
segundoTime = null
um dos dois é null, então executa o continue (folga, não imprime nada)

aí sai do segundo for, porque i iria valer 3 e não é menor que n/2 = 3
ele executa o String ultimoTime = times.remove(6 - 1) = time C
times.add(1, ultimoTime): time C vai para a posição 1
então a lista fica: time A, time C, time D, time E, null, time B

primeiro for de novo, rodada = 5, é menor que n = 6

entra no segundo for, i = 0, é menor que n/2 = 3
primeiroTime = time A
segundoTime = time B
imprime: Rodada 5: time A x time B

entra no segundo for, i = 1, é menor que n/2 = 3
primeiroTime = time C
segundoTime = null
um dos dois é null, então executa o continue (folga, não imprime nada)

entra no segundo for, i = 2, é menor que n/2 = 3
primeiroTime = time D
segundoTime = time E
imprime: Rodada 5: time D x time E

aí sai do segundo for, porque i iria valer 3 e não é menor que n/2 = 3
ele executa o String ultimoTime = times.remove(6 - 1) = time B
times.add(1, ultimoTime): time B vai para a posição 1
então a lista fica: time A, time B, time C, time D, time E, null

primeiro for de novo, rodada = 6, não é menor que n = 6
então ele sai do primeiro for e termina a execução do programa.
```

---

## 5. A consulta no repositório

```java
List<Registration> findByEditionIdAndStatus(UUID editionId, RegistrationStatus status);
```

| Parte | Significado |
|---|---|
| `List<Registration>` | Devolve várias inscrições |
| `findBy` | “Encontre por” |
| `EditionId` | Filtra pelo id da edição |
| `And` | Junta os dois filtros |
| `Status` | Filtra pelo status |
| `(UUID editionId, ...)` | Os valores usados nos filtros |

**Repositório** é a interface que conversa com o banco. O **Spring Data** lê o nome do método e monta a consulta, por isso não há corpo.

A linha com o que o método devolve, o nome e os parâmetros chama-se **assinatura**.

Diferença para a que já existia: `countByEditionIdAndStatus` responde **quantas**; `findByEditionIdAndStatus` responde **quais**.

---

## 6. O código do `CalendarService`, linha a linha

### Buscar as inscrições aprovadas

```java
List<Registration> registrations = registrationRepository.findByEditionIdAndStatus(
        edition.getId(), RegistrationStatus.APPROVED);
```

- `edition.getId()`: pede o id da edição. Os parênteses indicam chamada de método.
- `RegistrationStatus.APPROVED`: um valor do **enum**, um tipo com uma lista fechada de opções.

### Tirar os times das inscrições

```java
List<Team> teams = new ArrayList<>();
for (Registration registration : registrations){
    teams.add(registration.getTeam());
}
```

- Linha 1: cria uma lista vazia de times. `ArrayList` permite adicionar e remover.
- Linha 2: o **for-each** (“para cada”) pega uma inscrição por vez.
- Linha 3: `getTeam()` é um **getter**, gerado pelo Lombok, que devolve o time da inscrição.

`Edition` e `Team` não têm ligação direta: o caminho passa pela `Registration`.

### Preparar a lista do giro

```java
List<Team> teamsForCalendar = new ArrayList<>(teams);
if (teamsForCalendar.size() % 2 != 0){
    teamsForCalendar.add(null);
}

int n = teamsForCalendar.size();
```

- Linha 1: cria uma cópia de `teams`. É opcional, já que `teams` não é usada depois.
- Linha 2: `!=` significa “diferente de”. A condição pergunta se a quantidade é ímpar.
- Linha 3: adiciona o fantasma.
- Última linha: `n` já conta o fantasma, então é sempre par.

### Os dois laços

```java
for (int matchDay = 1; matchDay < n; matchDay++) {
    for (int i = 0; i < n / 2; i++){
```

- `for (início; condição; passo)`: repete enquanto a condição for verdadeira.
- Laço de fora: uma volta por **rodada**, de 1 até `n - 1`.
- Laço de dentro: uma volta por **jogo** da rodada.
- `++` soma 1.

### Montar cada confronto

```java
Team homeTeam = teamsForCalendar.get(i);
Team awayTeam = teamsForCalendar.get(n - 1 - i);

if (homeTeam == null || awayTeam == null) {
    continue;
}

if (i == 0 && matchDay % 2 == 0){
    Team tempTeam = homeTeam;
    homeTeam = awayTeam;
    awayTeam = tempTeam;
}
// criar o match
```

- `get(i)`: o elemento da posição `i`. `homeTeam` é o mandante.
- `get(n - 1 - i)`: o adversário. `awayTeam` é o visitante.
- `==` compara; `=` atribui.
- O primeiro `if` pula a folga.
- O segundo `if` inverte o mando do time fixo nas rodadas pares.

O IntelliJ mostra a troca em cinza porque os novos valores ainda não são usados. Isso muda quando o `Match` for criado.

### O giro

```java
Team lastTeam = teamsForCalendar.remove(n - 1);
teamsForCalendar.add(1, lastTeam);
```

- `remove(n - 1)`: tira o último elemento **e o devolve**.
- `add(1, lastTeam)`: insere na posição 1 e empurra os demais para a direita.
- O índice 0 nunca é tocado: é o time fixo.

O giro fica **dentro** do laço de fora e **fora** do laço de dentro: acontece uma vez por rodada.

---

## 7. Outros termos

| Termo | Significado |
|---|---|
| Algoritmo | Sequência de passos para resolver um problema |
| Teste de mesa | Executar o código “na mão”, anotando cada variável |
| `main` | Ponto de entrada para rodar um programa Java |
| Service | Classe com as regras dos casos de uso |
| Migration | Arquivo que altera o banco de forma versionada (Flyway) |
| Transação | Operações que são salvas todas juntas ou nenhuma |

---

## 8. Continuação no dia 18

1. Abrir o construtor do `Match` e a migration V7: o `matchDate` aceita `null`?
2. Decidir: data marcada depois ou calculada automaticamente.
3. Criar o `Match` no lugar de `// criar o match` e salvar.
4. Pensar: se o quinto jogo falhar ao salvar, o que deve acontecer com os quatro primeiros?
5. Apagar o `MainTest` (está em `src/main/java`) e fazer o commit.

As decisões sobre a origem das datas, as novas validações e o cálculo da data de cada rodada estão registradas em [Datas do calendário e validações do `generateCalendar` — dia 18](../dia-18/datas-calendario-validacoes-generate-calendar.md).
