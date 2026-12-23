# Dia 26 (23/12/2026): consultas da edição (itens 12, 13 e 14)

Etapa 4 (regras de negócio). Com estes três itens, os 14 casos de uso ficam fechados.

## 1. O que é uma consulta

Uma **consulta** (leitura) busca dados e os devolve, sem alterar nada. É diferente dos casos de uso que gravam, como aprovar uma inscrição ou registrar um placar.

Fluxo comum aos três itens:

1. Validar a entrada.
2. Verificar se a edição existe (e, no item 14, a permissão).
3. Buscar no repositório.
4. Converter as entidades em DTOs.
5. Devolver a lista. Sem resultados, a lista vem vazia, o que é uma resposta válida.

| Item | Consulta | Acesso | Entrada | Ordem |
|---|---|---|---|---|
| 12 | Classificação | pública | editionId | total, vitórias, saldo, gols pró, nome |
| 13 | Jogos | pública | editionId | rodada, nome do mandante |
| 14 | Inscrições | organizador da edição | editionId, organizerId | status, nome do time |

## 2. Termos

- **DTO (Data Transfer Object):** objeto que só transporta dados para fora ou para dentro da aplicação. Evita expor a entidade inteira.
- **record:** tipo do Java para dados imutáveis; gera construtor, acessores, `equals`, `hashCode` e `toString`.
- **Entidade:** classe mapeada para uma tabela do banco.
- **Repositório:** interface que acessa o banco.
- **Service:** classe com as regras e o fluxo de cada caso de uso.
- **Query derivada:** o Spring Data monta a consulta a partir do nome do método. O nome é validado na inicialização.
- **`Optional`:** "caixa" que pode ou não conter um valor. `findById` devolve um.
- **`orElseThrow`:** tira o valor da caixa ou lança a exceção informada.
- **`existsById`:** devolve `boolean`; serve quando o objeto não será usado.
- **Stream e `map`:** percorrem a lista transformando cada elemento.
- **`toList()`:** junta o resultado em uma lista que não pode ser modificada.
- **`@Transactional(readOnly = true)`:** abre uma transação marcada como somente leitura. A marcação é uma otimização e uma declaração de intenção; não substitui o cuidado de não alterar dados.
- **EAGER:** a associação é carregada junto com a entidade. É o padrão do `@ManyToOne`. Em listas, pode gerar consultas extras (problema N+1).
- **Enum:** tipo com um conjunto fixo de valores. `EnumType.STRING` grava o nome do valor no banco.
- **Collation:** regra do banco para comparar e ordenar textos.

## 3. Item 12: classificação

- `StandingService.findStandingsByEdition`, com `findByRegistrationEditionId` (o caminho até a edição passa pela `Registration`) e o DTO `StandingResponse`.
- Ordenação no service com `Comparator`: números em ordem invertida (`reverseOrder()`) e nome com `String.CASE_INSENSITIVE_ORDER`.
- Cuidado: `reversed()` inverte toda a cadeia montada antes dele, e não só o último critério.
- A posição é calculada na consulta (índice + 1), não é salva no banco.
- Os pontos mostram o total com a dedução, e a punição aparece.

## 4. Item 13: jogos da edição

```java
List<Match> findByEditionIdOrderByMatchDayAscHomeTeamName(UUID editionId);
```

| Parte do nome | Significado |
|---|---|
| `findBy` | buscar filtrando por |
| `EditionId` | `match.edition.id` |
| `OrderBy` | começa a ordenação |
| `MatchDayAsc` | rodada, crescente |
| `HomeTeamName` | desempate por `homeTeam.name` (crescente por padrão) |

`MatchResponse`: `matchDay`, `matchDate`, `homeTeamId`, `homeTeamName`, `awayTeamId`, `awayTeamName`, `homeScore`, `awayScore`.

Decisões:

- **id e nome do time:** o nome é para a pessoa ler; o id diferencia times com o mesmo nome.
- **Placar `Integer`:** `null` significa não disputado. Com `int`, o padrão 0 pareceria um 0 × 0.
- **Sem `editionId` na resposta:** quem consulta já o conhece.
- **Folga:** não vira `Match` (há um `continue` na geração), então os dois times sempre existem.

Método: `MatchService.findMatchesByEditionId`, usando `existsById`.

## 5. Item 14: inscrições da edição

```java
List<Registration> findByEditionIdOrderByStatusAscTeamNameAsc(UUID editionId);
```

`EditionRegistrationResponse`: `registrationId`, `teamId`, `teamName`, `registrationStatus`.

Decisões:

- **Restrita ao organizador da edição**, comparando id com id. Id nulo: 400; edição inexistente: 404; outro organizador: 403.
- **DTO separado** do `RegistrationResponse`, porque falta o nome do time e sobra o `editionId`.
- **`findById`** porque o objeto `Edition` é usado para ler o organizador.
- **Ordem:** `APPROVED`, `PENDING`, `REJECTED`. Vem da ordem **alfabética** do texto, não da declaração do enum (`PENDING`, `APPROVED`, `REJECTED`). Um status novo pode mudar a ordem.

## 6. Pendências

- O `organizerId` é aceito como veio; na etapa 6 ele passa a sair do JWT.
- Testar as três consultas com dados: subir a aplicação valida os nomes dos métodos, mas não o resultado.
- Conferir na migration se a coluna `status` é `VARCHAR`. Se for `ENUM` do MySQL, a ordenação segue a ordem definida na coluna.
- Observar no log do SQL as consultas extras causadas pelo EAGER.
- Trocar `IllegalStateException` por `ConflictException` em `RegistrationService` e `CalendarService`, e mapear `IllegalArgumentException` (etapa 5).
- Aprovações simultâneas podem passar do `seatLimit`.
- Configurar o dialeto SQL no IntelliJ e ajustar a documentação antiga do total de pontos.
