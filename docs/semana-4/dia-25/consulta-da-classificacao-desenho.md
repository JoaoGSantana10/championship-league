# Dia 25 (22/12/2026): consulta da classificação (desenho)

Etapa 4, regras de negócio.

## 1. O que foi feito

- **Item 11 (dedução de pontos) fechado:** método `findStandingByPointsDeduction` renomeado, aplicação subiu sem erro, commit feito.
- **Item 12 (consulta da classificação) iniciado:** somente desenho, sem código.

## 2. Decisões do item 12

### Entrada e permissão

A consulta é **pública** e recebe o **id da edição**. Por ser pública, não há verificação de organizador (nem o 403 do item 11).

### Fluxo até aqui

1. Id nulo: `BadRequestException` (400).
2. Buscar a edição no `EditionRepository`; se não existir, `ResourceNotFoundException` (404).
3. Buscar as `Standing` da edição no `StandingRepository`.
4. Devolver uma lista de DTOs.

### Por que buscar a edição antes

| Caso | Busca só de standings | Resposta correta |
|---|---|---|
| Edição existe, sem times aprovados | lista vazia | lista vazia (válido) |
| Edição não existe | lista vazia | 404 |

Os retornos são iguais, então a busca de standings não diferencia os dois casos.

### Caminho entre as entidades

- `Standing` → `Registration` → `Edition`: a `Standing` não conhece a edição diretamente.
- `Standing` → `Registration` → `Team`: é de onde vem o nome do time.

### Linha da tabela

| Campo | Origem |
|---|---|
| posição | calculada na consulta (sugestão) |
| nome do time | `Team`, via `Registration` |
| total de pontos | `points − pointsDeduction` |
| dedução | atributo da `Standing` |
| jogos | vitórias + empates + derrotas |
| vitórias, empates, derrotas | atributos da `Standing` |
| gols pró e gols sofridos | atributos da `Standing` |
| saldo | gols pró − gols sofridos |

Jogos **não** é o número de rodadas: há folgas e partidas ainda sem placar.

### Ordenação

Sugestão adotada na conversa: ordenar em Java, no Service, com `Comparator`, para não repetir na consulta as contas de total e saldo.

| Ordem | Critério | Sentido |
|---|---|---|
| 1 | total de pontos | invertido (maior primeiro) |
| 2 | vitórias | invertido |
| 3 | saldo | invertido |
| 4 | gols pró | invertido |
| 5 | nome do time | natural (A a Z) |

A posição não deve ser guardada (sugestão): um placar pode mudar o lugar de vários times.

## 3. Termos

- **Consulta (query):** operação que apenas lê dados, sem alterar nada.
- **Caso de uso:** uma ação que o sistema oferece a alguém, como "consultar a classificação".
- **Service:** classe da camada `application` que coordena as regras e os repositórios.
- **Repository:** interface que busca e salva uma entidade no banco.
- **Entidade:** objeto do domínio mapeado para uma tabela (JPA).
- **DTO (Data Transfer Object):** objeto que leva dados para fora ou para dentro da aplicação; no projeto, um `record`. Evita expor a entidade.
- **Lista vazia:** resposta válida do mesmo tipo da lista cheia; quem exibe decide a mensagem.
- **Exceção:** objeto que interrompe o fluxo para sinalizar um erro.
- **400 Bad Request:** o pedido está incorreto. **404 Not Found:** o recurso não existe. **403 Forbidden:** não há permissão.
- **Atributo guardado:** valor salvo em uma coluna.
- **Valor calculado:** obtido a partir de outros no momento do uso.
- **Comparator:** objeto Java que define como ordenar dois elementos.
- **Ordem natural:** crescente para números, A a Z para textos (no `String`, maiúsculas vêm antes de minúsculas).
- **comparing / thenComparing:** criam o primeiro critério e os critérios de desempate.
- **reversed():** inverte **toda** a cadeia montada antes dele. Chamado duas vezes, devolve os primeiros critérios ao sentido anterior.

## 4. Ponto de partida do dia 26

1. Descobrir o que diz o segundo argumento de `comparing` e `thenComparing`, qual método estático inverte e se o nome precisa dele.
2. Escrever o fluxo completo em passos numerados (ordenação, posição, DTOs).
3. Depois disso, ir para o código.
