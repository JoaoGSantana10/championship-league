# Dia 12 (09/12/2026) — Standing, Match e migrations V6 e V7

**Etapa:** 3 — Entidades e persistência (JPA, repositórios, migrations)

Neste dia foram concluídas as entidades `Standing` e `Match` e preparadas as migrations V6 e V7. A V6 cria a tabela de
classificação; a V7 cria a tabela de partidas. As duas migrations foram aplicadas.

## 1. O que ficou pronto

| Item | Situação |
|---|---|
| Classe `Standing` | Concluída: campos, construtor, recálculo, punição, `equals` e `hashCode` |
| Migration V6 (`standings`) | Aplicada: 10 colunas, uma chave estrangeira e constraint `UNIQUE` |
| Classe `Match` | Concluída: campos, construtor, validações, resultado, `equals` e `hashCode` |
| Migration V7 (`matches`) | Aplicada: 8 colunas e três chaves estrangeiras |

O método de trabalho continua sendo **classe primeiro, migration depois**, uma entidade por vez, conferindo cada campo
da classe com sua coluna na tabela.

## 2. Ajustes no modelo

1. A punição de pontos é armazenada como um valor positivo. A pontuação efetiva é **pontos dos jogos − dedução**.
2. As regras que dependem apenas da partida ficam na entidade `Match`: rodada maior ou igual a 1, mandante diferente
   de visitante e placares informados em par.
3. Uma `Standing` só pode ser criada para uma `Registration` aprovada. O fluxo deve aprovar a inscrição antes de criar
   a classificação.
4. As colunas da tabela `standings` não usam `DEFAULT`; a aplicação cria a classificação com os valores iniciais em
   zero.

## 3. Standing

Cada `Standing` representa a classificação de uma inscrição aprovada. Ela aponta para `Registration` em uma relação
1:1 e guarda os números recalculados dos jogos e a dedução de pontos.

### Campos e valores iniciais

| Campo | Tipo | Responsável pela alteração |
|---|---|---|
| `id` | `UUID` | Gerado automaticamente |
| `registration` | `Registration` (`@OneToOne`) | Construtor; não muda depois |
| `pointsDeduction` | `int` | Métodos de punição |
| `points`, `wins`, `draws`, `losses`, `matches`, `goalsFor`, `goalsAgainst` | `int` | `updateStanding` |

Os campos `int` começam em zero. Saldo de gols e pontos após dedução não são armazenados: são valores derivados.
Não há setters; os campos mudam pelos métodos de intenção da entidade.

### Construtor e recálculo

`Standing(Registration registration)` verifica primeiro que a inscrição não é nula e, depois, que seu status é
`APPROVED`. A ordem evita chamar `getStatus()` em uma referência nula.

`updateStanding(points, wins, draws, losses, goalsFor, goalsAgainst)` valida todos os seis valores como não negativos
antes de alterar qualquer campo. A quantidade de partidas é calculada pela entidade:
`matches = wins + draws + losses`. A regra de pontuação 3/1/0 continua sendo responsabilidade do Service.

A dedução tem um ciclo de vida separado do recálculo:

| Método | Comportamento | Validação |
|---|---|---|
| `applyPointsDeduction(int additionalPointsDeduction)` | Soma a nova dedução à atual | Valor maior que zero |
| `correctPointsDeduction(int newPointsDeduction)` | Substitui a dedução atual; zero a revoga | Valor não negativo |

### `equals` e `hashCode`

`equals` compara IDs, usa `instanceof` e retorna `false` se algum ID ainda for nulo. `hashCode` usa
`Standing.class.hashCode()`, mantendo o valor estável quando o ID é gerado ao salvar.

## 4. Migration V6 — `standings`

```sql
CREATE TABLE standings (
    id BINARY(16) NOT NULL,
    registration_id BINARY(16) NOT NULL,
    points_deduction INT NOT NULL,
    points INT NOT NULL,
    wins INT NOT NULL,
    draws INT NOT NULL,
    losses INT NOT NULL,
    matches INT NOT NULL,
    goals_for INT NOT NULL,
    goals_against INT NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT fk_standings_registration
        FOREIGN KEY (registration_id) REFERENCES registrations(id),
    CONSTRAINT uq_standings_registration
        UNIQUE (registration_id)
);
```

A constraint `UNIQUE (registration_id)` garante no banco a relação 1:1: uma inscrição só pode aparecer uma vez na
classificação. A tabela tem a chave primária e o índice único; este último também atende à chave estrangeira.

## 5. Match

Uma partida pertence a uma edição, tem um time mandante e um visitante, uma rodada e uma data. Os placares são
`Integer` anuláveis: ambos nulos representam um jogo ainda não disputado.

### Construtor e validações

`Match(Edition edition, Team homeTeam, Team awayTeam, int matchDay, LocalDateTime matchDate)` valida os times antes de
compará-los, garantindo que nenhuma referência nula seja usada em `equals`. Em seguida, valida que os times são
diferentes, que a edição e a data não são nulas e que a rodada é pelo menos 1.

A comparação dos times detecta igualdade por ID quando as entidades já foram carregadas do banco, como esperado no
fluxo do Service.

### Registrar o resultado — `defineScore(Integer homeScore, Integer awayScore)`

| Entrada | Decisão |
|---|---|
| Os dois valores são nulos | Aceita; limpa o resultado |
| Só um valor é nulo | Rejeita |
| Algum valor é negativo | Rejeita |
| O jogo já tem resultado | Aceita; permite corrigir o placar |

O método verifica primeiro se os placares foram informados em par e depois valida os valores não nulos como não
negativos. Só então atualiza os campos.

### `equals` e `hashCode`

`equals` compara IDs com `instanceof` e trata IDs nulos como diferentes. `hashCode` usa
`Match.class.hashCode()`, mantendo-se estável após a geração do ID.

## 6. Migration V7 — `matches`

A V7 cria a tabela de partidas com a chave primária e três chaves estrangeiras: a edição, o time mandante e o time
visitante. Não há constraints `UNIQUE` ou `CHECK`; as regras do jogo são verificadas pela entidade e, quando
dependem de outras inscrições, pelo Service.

```sql
CREATE TABLE matches (
    id BINARY(16) NOT NULL,
    edition_id BINARY(16) NOT NULL,
    home_team_id BINARY(16) NOT NULL,
    away_team_id BINARY(16) NOT NULL,
    match_day INT NOT NULL,
    match_date DATETIME(6) NOT NULL,
    home_score INTEGER,
    away_score INTEGER,
    PRIMARY KEY (id),
    CONSTRAINT fk_matches_edition
        FOREIGN KEY (edition_id) REFERENCES editions (id),
    CONSTRAINT fk_matches_home_team
        FOREIGN KEY (home_team_id) REFERENCES teams (id),
    CONSTRAINT fk_matches_away_team
        FOREIGN KEY (away_team_id) REFERENCES teams (id)
);
```

Como não há constraints `UNIQUE` que possam atender às chaves estrangeiras, o MySQL mantém índices para as três
relações, além do índice da chave primária.

## 7. Padrões de código

- Validar todos os valores antes de atribuir campos, para evitar alterações parciais quando há erro.
- Usar auxiliares privados para concentrar regras de validação.
- Usar `validated...` para validar e devolver um valor; usar `validate...` para validar sem retorno.
- Deixar a entidade calcular os valores que consegue deduzir, como a quantidade de partidas.
- Nomear métodos que alteram o estado com verbos de ação no infinitivo: `apply`, `correct` e `define`.
- Usar auxiliares estáticos quando não dependem de `this`.
- Escolher `int` para valores que não podem ser nulos e `Integer` quando `null` representa um estado significativo.

## 8. Onde mora cada regra

| Regra | Responsável |
|---|---|
| Rodada igual ou maior que 1 | Entidade `Match` |
| Mandante diferente do visitante | Entidade `Match` |
| Ambos os placares nulos ou ambos informados; nenhum negativo | Entidade `Match` |
| Valores da classificação não negativos; dedução aplicada maior que zero | Entidade `Standing` |
| `Standing` criada somente para inscrição aprovada | Entidade `Standing` |
| Uma classificação por inscrição | Banco (`UNIQUE`) |
| Pontuação 3/1/0 | Service |
| Times inscritos e aprovados na edição | Service, na etapa 4 |
| Limite de vagas contra inscrições aprovadas | Service, na etapa 4 |

## 9. Próximos passos

1. Concluir a etapa 3 criando os repositórios, com interfaces no pacote `domain` estendendo `JpaRepository`, conforme
   decidido no dia 5.
2. Na etapa 4, implementar as regras que dependem de consultas ao banco, incluindo limite de vagas e validação das
   inscrições dos times.
3. Definir os nomes definitivos das exceções.
4. Atualizar a documentação anterior para refletir que pontos efetivos são **pontos dos jogos − dedução** — corrigido no dia 13.
5. Configurar o dialeto SQL do IntelliJ para remover o aviso de dialeto não configurado.
