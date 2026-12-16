# Dia 18 (15/12/2026): datas do calendário e validações do `generateCalendar`

Etapa 4 (regras de negócio), item 7: gerar o calendário de pontos corridos.

Neste dia você resolveu uma pergunta que o algoritmo do dia 17 deixou em aberto: **de onde vem a `matchDate` de cada jogo?** No caminho, o `generateCalendar` ganhou três validações novas, uma exceção nova (`BadRequestException`, 400) e a regra matemática da data de cada rodada.

Este documento explica cada decisão, o motivo dela e cada termo técnico que apareceu.

---

## 1. De onde estamos partindo

No fim do dia 17, o `CalendarService.generateCalendar` já tinha:

- as cinco verificações (edição existe, organizador é o da edição, inscrições encerradas, pelo menos 2 times aprovados, calendário ainda não gerado);
- a lista de times aprovados;
- o algoritmo do turno único (giro, pareamento, inversão de mando do primeiro jogo, folga para número ímpar de times).

Faltava criar e salvar os `Match`, no lugar do comentário `// criar o match`.

---

## 2. O que o construtor da `Match` pede

O construtor da `Match` pede cinco dados:

| Dado | De onde vem |
|---|---|
| `edition` | já está no `generateCalendar` (buscada no banco) |
| `homeTeam` | sai do pareamento do laço |
| `awayTeam` | sai do pareamento do laço |
| `matchDay` | número da rodada; seu contador começa em 1, então atende `matchDay >= 1` |
| `matchDate` | **não vinha de lugar nenhum** |

Os placares (`homeScore` e `awayScore`) não entram no construtor: nascem `null`, que significa "jogo ainda não disputado". Foi uma regra fechada na modelagem.

O único dado sem origem era a `matchDate`. O `CalendarGenerationRequest` só levava `organizerId` e `editionId`.

---

## 3. A decisão de design: de onde vem a data

Havia três caminhos:

**A) O organizador informa a data do primeiro jogo e o intervalo entre rodadas.** O service calcula a data de cada rodada. Muda o `CalendarGenerationRequest` e o service.

**B) A data fica fixa no código** (por exemplo, "a rodada 1 começa amanhã e cada rodada seguinte 7 dias depois"). O organizador não escolhe nada.

**C) Os jogos nascem sem data** e o organizador define cada uma depois. Exigiria `matchDate` aceitar `null`, mudando a entidade `Match` e a migration V7.

**Você escolheu a A.** Seu raciocínio:

- A B tira do organizador uma escolha que é dele.
- A C seria a mais fiel ao mundo real, mas custa mudar a modelagem e a migration que já estão prontas e aplicadas.
- A A custa pouco: mexe só no request e no service.

Uma correção que fizemos no raciocínio: a A não muda só o service, muda também o request. É pequeno, mas é um arquivo a mais.

**Regra assumida para o MVP:** todos os jogos de uma mesma rodada ficam na mesma data. Horários e datas por jogo ficam para depois.

---

## 4. O `CalendarGenerationRequest` novo

```java
public record CalendarGenerationRequest(UUID organizerId, UUID editionId, LocalDateTime firstMatchDate,
                                        int matchIntervalDays) {
}
```

- `firstMatchDate`: a data do primeiro jogo (rodada 1).
- `matchIntervalDays`: quantos dias separam uma rodada da seguinte.

### Termos que apareceram

**Record.** Um tipo de classe do Java feito para guardar dados. O Java gera sozinho o construtor, o `equals`, o `hashCode` e os métodos de leitura. Nos records, o método de leitura tem o **mesmo nome do campo, sem o `get`**: `request.firstMatchDate()` e `request.matchIntervalDays()`.

**Tipo primitivo (`int`) × tipo objeto (`LocalDateTime`).**
- `int` é primitivo e **nunca é `null`**. Se o cliente esquecer de mandar `matchIntervalDays`, o Java usa o valor padrão, **0**. Isso é bom aqui, porque a validação "intervalo >= 1" também pega o campo esquecido.
- `LocalDateTime` é um objeto e **pode chegar `null`**. Se alguém chamar um método dele sem checar, estoura uma `NullPointerException`. Por isso a data precisa de uma checagem própria.

---

## 5. As validações do `generateCalendar`, uma a uma

### 5.1 Validação do pedido (antes de qualquer busca)

```java
if (calendarGenerationRequest.firstMatchDate() == null || calendarGenerationRequest.matchIntervalDays() < 1) {
    throw new BadRequestException("Invalid first match date or match interval days.");
}
```

- **Por que antes de buscar no banco?** Porque essa checagem depende só do que veio no pedido. Se o pedido já chegou errado, não faz sentido gastar uma ida ao banco. O erro também sai mais cedo e mais claro.
- **Por que o intervalo precisa ser >= 1?** Com 0, todas as rodadas cairiam na mesma data. Com negativo, as rodadas seguintes viriam **antes** da primeira.
- **Curto-circuito do `||`.** Se `firstMatchDate() == null` for verdadeiro, o Java nem avalia o lado direito. Mas aqui o lado direito (`matchIntervalDays() < 1`) não depende da data, então não haveria problema de qualquer forma.

### 5.2 Buscar a edição

```java
Edition edition = editionRepository.findById(calendarGenerationRequest.editionId())
        .orElseThrow(() -> new ResourceNotFoundException("Edition not found"));
```

Padrão que você já usa: `findById` devolve um `Optional`, e o `orElseThrow` lança a exceção de "não encontrado" (404).

### 5.3 Quem pede é o organizador da edição?

```java
if (!edition.getOrganizer().getId().equals(calendarGenerationRequest.organizerId())) {
    throw new NotAllowedException("Organizer not authorized for this edition.");
}
```

Lança `NotAllowedException` (403).

**Por que essa checagem sobe para antes da comparação da data?** Você mesmo subiu, depois de pensar na pergunta: *se alguém que não é o organizador mandar uma data inválida, que erro ele recebe?* Se a data viesse primeiro, essa pessoa receberia um 400 dizendo que a data está errada, ou seja, ficaria sabendo algo sobre as datas de uma edição que **não é dela**. Com a checagem de permissão primeiro, ela recebe 403 e não descobre nada. Regra geral: **primeiro "você pode pedir isso?", depois "o que você pediu está certo?"**.

### 5.4 A primeira data é depois do fim das inscrições?

```java
if (!edition.isRegistrationClosed(calendarGenerationRequest.firstMatchDate())){
    throw new BadRequestException("Registration is not closed for the specified date.");
}
```

- O método `isRegistrationClosed(moment)` da `Edition` devolve `moment.isAfter(endOfRegistration)`. Ou seja, devolve **`true` quando o momento é válido** (já depois do fim das inscrições).
- Por isso a condição usa `!`: lança a exceção quando o método devolve **`false`**, isto é, quando a data cai durante o período de inscrição. Confira com dois exemplos: data bem depois do fim (válida, `true`, não lança) e data durante as inscrições (inválida, `false`, lança).
- **Esta checagem fica depois de buscar a `Edition`** porque precisa do `endOfRegistration`, que é um dado que está na edição. É uma validação que depende de dado de fora do pedido, igual à regra que você fixou na modelagem.
- **Por que o motivo faz sentido?** Um jogo marcado enquanto ainda se aceitam inscrições poderia acontecer antes de a lista de times estar fechada.

**O limite exato.** `isAfter` é **estrito**: com a data **igual** ao `endOfRegistration`, devolve `false`. Pelo seu método, no instante exato do fim as inscrições ainda não terminaram (as duas pontas do período contam como "dentro", como no `isRegistrationOpen`). Então uma `firstMatchDate` exatamente no fim das inscrições é **rejeitada**. Foi aceito para o MVP por ser simples e seguro.

**A mensagem de erro.** A primeira versão tinha uma mensagem igual à de outra checagem ("Cannot generate calendar while registration is still open."), mas as duas falam de problemas diferentes: uma olha a **data do pedido**, a outra olha o **momento de agora**. Você trocou para "Registration is not closed for the specified date.", que diz o que está errado com a data.

### 5.5 As regras de estado que já existiam

```java
if (!edition.isRegistrationClosed(LocalDateTime.now())) {
    throw new IllegalStateException("Cannot generate calendar while registration is still open.");
}
```

Esta compara o **momento de agora** com o fim das inscrições. Continua valendo: mesmo com uma data futura válida, não dá para gerar o calendário se as inscrições ainda estão abertas hoje.

Seguem, como antes, as checagens de calendário já gerado (`existsByEditionId`) e de pelo menos 2 times aprovados, todas com `IllegalStateException` (409).

### Ordem final das checagens

1. Pedido bem formado (data não nula, intervalo >= 1), **400**.
2. Edição existe, **404**.
3. Quem pede é o organizador da edição, **403**.
4. Primeira data é depois do fim das inscrições, **400**.
5. Inscrições já encerradas agora, **409**.
6. Calendário ainda não gerado, **409**.
7. Pelo menos 2 times aprovados, **409**.

---

## 6. 400, 403, 404 ou 409? Como escolhemos

| Código | Significa | Exemplo no projeto |
|---|---|---|
| **400** Bad Request | o pedido **já chegou errado**, independente do que existe no banco | data nula, intervalo menor que 1, data dentro do período de inscrição |
| **403** Forbidden | quem pede **não tem permissão** | organizador diferente do da edição |
| **404** Not Found | o recurso pedido **não existe** | edição não encontrada |
| **409** Conflict | o recurso está num **estado que não permite** a operação | calendário já gerado, inscrições ainda abertas, poucos times |

Sua primeira ideia foi o 409 para os erros de data. A conversa chegou na conclusão de que **os três novos casos são dado de entrada inválido**, então 400. O teste que ajudou: *"se o resto do sistema fosse outro, esse mesmo pedido seria aceito?"*. A data nula e o intervalo menor que 1 estão errados de qualquer jeito.

A data dentro do período foi o caso mais discutível, porque o resultado depende da edição. Mas o que está errado é **a data que veio no pedido**, não o estado da edição (a edição está num estado válido; quem errou foi o pedido).

**400 × 422.** O 422 (Unprocessable Entity) também serve para "formato certo, valor inválido". Para o MVP, o 400 resolve e é o mais comum, e o Spring já o usa para erros de validação de entrada, então fica consistente quando chegarmos nos controllers (etapa 5).

### A `BadRequestException`

Nova exceção em `application/exception`, no mesmo padrão de `NotAllowedException` e `ResourceNotFoundException`. A tradução para HTTP 400 será feita pelo `@ExceptionHandler` na etapa 5.

---

## 7. A conta da data de cada rodada

Fizemos com o exemplo: **primeira data = 20/01, intervalo = 7 dias.**

| Rodada | Intervalos somados | Dias somados | Data |
|---|---|---|---|
| 1 | 0 | 0 | 20/01 |
| 2 | 1 | 7 | 27/01 |
| 3 | 2 | 14 | 03/02 |
| 4 | 3 | 21 | 10/02 |

O erro no meio do caminho foi pensar "a rodada 1 soma 7 dias". Não soma: a rodada 1 cai **exatamente** na `firstMatchDate`, sem nenhum dia a mais. O número de intervalos é sempre **uma unidade a menos que o número da rodada**.

A regra que você achou:

```
dias somados = (rodada - 1) * intervalo
```

Testes de mesa: rodada 1 dá `0 * 7 = 0`; rodada 4 dá `3 * 7 = 21`. Os dois batem com a tabela.

### Termos

**`plusDays(long dias)`.** Método do `LocalDateTime` que soma dias a uma data. Importante: o `LocalDateTime` é **imutável**, ou seja, `plusDays` **não altera** o objeto original, ele **devolve um objeto novo**. Por isso o resultado precisa ser guardado numa variável.

**`int` para `long`.** O `plusDays` recebe `long`, e o `matchIntervalDays()` é `int`. O Java converte automaticamente de `int` para `long` (é uma conversão que não perde informação), então não precisa de *cast*.

---

## 8. O que ainda falta (ponto de partida do dia 19)

1. **Trocar o `7` do exemplo** pelo valor que o organizador mandou. Pense em qual campo do pedido carrega esse número.
2. **Decidir em qual laço fica o cálculo da data.** Há o laço de fora (as rodadas) e o de dentro (os jogos de cada rodada). Pergunta guia: a data muda quando o `i` avança dentro da mesma rodada? E quantas vezes a conta seria repetida se ficasse no laço de dentro?
3. **Criar e salvar os `Match`** no lugar de `// criar o match`, com `edition`, `homeTeam`, `awayTeam`, `matchDay` e `matchDate`. Pense em como salvar os jogos de uma só vez, em vez de um `save` por jogo.
4. Lembrar do `@Transactional` para que, se algo falhar no meio, **nenhum** jogo fique salvo pela metade.

Pendências antigas que continuam: nomes definitivos das exceções de 409 (hoje `IllegalStateException`), dialeto SQL do IntelliJ, aprovações simultâneas podendo passar do `seatLimit`.

---

## 9. Resumo do dia em poucas linhas

- A `matchDate` não tinha origem; escolheu a opção A: o organizador informa `firstMatchDate` e `matchIntervalDays` no pedido.
- O `CalendarGenerationRequest` virou um record com quatro campos.
- Entrada inválida é **400**; criou a `BadRequestException`.
- Validação do pedido vem antes de qualquer busca; a checagem de permissão (403) vem antes da comparação da data (400); a comparação da data vem depois de buscar a edição.
- A data da rodada é `firstMatchDate` mais `(rodada − 1) × matchIntervalDays` dias, usando `plusDays`.
- Falta ligar a conta ao `matchIntervalDays()`, escolher o laço certo e criar e salvar os `Match`.
