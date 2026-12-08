# Dia 11 (08/12/2026) — Registration e migration V5

**Etapa:** 3 — Entidades e persistência (JPA, repositórios, migrations)

Neste dia foi feita a entidade **Registration** (a inscrição de um time em uma edição) e a migration **V5**, que cria a tabela `registrations`.

## 1. O que ficou pronto

- Classe `Registration` completa (campos, construtor, métodos de decisão, `equals` e `hashCode`).
- Enum `RegistrationStatus` com `PENDING`, `APPROVED` e `REJECTED`.
- Migration `V5__create_registrations_table.sql` aplicada.
- Aplicação sobe, o Flyway validou 5 migrations e o banco mostra a tabela `registrations` com 4 colunas, 2 chaves estrangeiras e 3 índices.

Ordem das entidades e migrations (o que já foi e o que falta):

| Entidade | Migration | Situação |
|---|---|---|
| Organizer | V1 | pronta |
| League | V2 | pronta |
| Team | V3 | pronta |
| Edition | V4 | pronta |
| Registration | V5 | **pronta (dia 11)** |
| Standing | V6 | falta |
| Match | V7 | falta |

## 2. A classe Registration

### Campos

- `id`: UUID, `@GeneratedValue(strategy = GenerationType.UUID)`.
- `status`: `RegistrationStatus`, com `@Enumerated(EnumType.STRING)` e `@Column(nullable = false)`.
- `edition`: `@ManyToOne` com `@JoinColumn(name = "edition_id", nullable = false)`.
- `team`: `@ManyToOne` com `@JoinColumn(name = "team_id", nullable = false)`.

Anotações da classe: `@Entity`, `@Table(name = "registrations")`, `@Getter` e `@NoArgsConstructor(access = AccessLevel.PROTECTED)`.

### Construtor

O construtor recebe **só `edition` e `team`**. O status não vem de fora: a própria classe atribui `PENDING`.

Passos do construtor, nesta ordem:

1. `validatedEdition(edition)` confere se a edição não é nula.
2. `validatedTeam(team)` confere se o time não é nulo.
3. `this.status = RegistrationStatus.PENDING`.

Se alguma conferência falhar, lança `IllegalArgumentException` e o objeto nunca chega a existir.

### Métodos de decisão

- `approve()`: chama `ensurePending()` e depois muda o status para `APPROVED`.
- `reject()`: chama `ensurePending()` e depois muda o status para `REJECTED`.
- `ensurePending()` (privado): se o status atual não for `PENDING`, lança exceção.

Por enquanto a exceção é `IllegalStateException`, de forma provisória. O nome definitivo e a ligação com o 409 ficam para a etapa 4.

### equals e hashCode

Mesmo modelo da Edition:

- `equals` compara pelo **id**, usa `instanceof` (funciona com proxy LAZY), devolve `false` se algum id for nulo e usa `getId()` para ler o id.
- `hashCode` devolve `Registration.class.hashCode()`, constante, para não mudar quando o id é gerado no `save`.

## 3. Decisões do dia e o porquê

### 3.1 O status não é parâmetro do construtor

Se o construtor recebesse o status, qualquer código de fora poderia criar uma inscrição já `APPROVED` e pular o organizador. Isso quebraria a regra de negócio "só o organizador aprova".

Uma primeira versão tinha o parâmetro `RegistrationStatus status` na assinatura e ignorava o valor no corpo. Isso não criava uma inscrição aprovada, mas a assinatura **prometia** uma escolha e o código descartava em silêncio. Parâmetro que ninguém usa é sinal de que algo sobrou. A assinatura ficou só com o que o construtor realmente usa.

Ao tirar o parâmetro, a linha `this.status = PENDING` foi junto por engano. Sem ela o campo ficava `null` e o banco recusaria o `INSERT` (`nullable = false`). O IntelliJ avisou (campo em cinza) e a linha voltou.

### 3.2 O enum define os valores; o controle de quem escreve é da classe

Enum e proteção da regra de negócio não são alternativas, trabalham juntos:

- O **enum** define quais valores existem.
- O **controle de acesso** define quem consegue colocar um valor no campo.

Para ninguém de fora escrever no status: campo `private`, sem setter, e `@Getter` na classe para todos lerem. As duas "portas" que ficam fechadas são o parâmetro do construtor e um `setStatus` público.

`protected` não serve para isso: em Java ele libera o acesso para subclasses e também para **qualquer classe do mesmo pacote** (`domain`).

### 3.3 Os métodos que mudam o status são verbos no infinitivo

Nomes como `approved()` e `accepted()` (particípio) soam como pergunta ("a inscrição está aprovada?") e passam a ideia de que devolvem `true` ou `false`. Um método que **muda** o objeto deve ser uma ação, como `resolve()` e `dismiss()`. Os nomes escolhidos foram `approve()` e `reject()`, alinhados com `APPROVED` e `REJECTED` do enum.

### 3.4 O status é guardado como texto (STRING), com VARCHAR(20)

Sem anotação, o JPA usa `ORDINAL` e guarda a **posição** do valor no enum (`PENDING` = 0, `APPROVED` = 1, `REJECTED` = 2). Se alguém reordenar o enum, as linhas antigas passam a significar outra coisa e o banco não avisa. Com `STRING`, o JPA guarda o **nome** (`'PENDING'`), e reordenar não causa problema.

Ponto fraco do `STRING`: renomear um valor no código deixa as linhas antigas com um texto que o enum não conhece. Nesse caso é preciso uma migration nova que atualize os dados.

O `VARCHAR(20)` comporta com folga o maior nome atual (`APPROVED` e `REJECTED`, 8 caracteres).

### 3.5 Quais regras a Registration confere sozinha

- **Sozinha (no próprio objeto):** time não nulo, edição não nula, status nasce `PENDING`, só decide se estiver `PENDING`.
- **Precisa de algo de fora (Service e banco):** "esse time já tem inscrição nessa edição?", porque exige olhar outras inscrições.

## 4. A migration V5

```sql
CREATE TABLE registrations (
    id BINARY(16) NOT NULL,
    edition_id BINARY(16) NOT NULL,
    team_id BINARY(16) NOT NULL,
    status VARCHAR(20) NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT fk_registrations_edition
        FOREIGN KEY (edition_id) REFERENCES editions(id),
    CONSTRAINT fk_registrations_team
        FOREIGN KEY (team_id) REFERENCES teams(id),
    CONSTRAINT uq_registrations_edition_team
        UNIQUE (edition_id, team_id)
);
```

Pontos importantes:

- As colunas de chave estrangeira têm o **mesmo tipo** do `id` da tabela para a qual apontam (`BINARY(16)`). Se os tipos forem diferentes, o MySQL recusa criar a chave estrangeira.
- A migration só funciona porque `editions` e `teams` já existem (V3 e V4). A ordem dos arquivos importa.
- `UNIQUE (edition_id, team_id)` proíbe repetir o **par**. Dois times diferentes na mesma edição passam; o mesmo time duas vezes na mesma edição é recusado. É a última barreira da regra do par, no banco, como combinado no dia 4.

## 5. Índices: por que a tabela mostra 3 índices

No painel Database, `registrations` mostra **keys 2** e **indexes 3**. Foram criados só a chave primária e o `UNIQUE`. Os três índices são:

1. `PRIMARY` (em `id`).
2. `uq_registrations_edition_team` (em `edition_id, team_id`), criado pelo `UNIQUE`.
3. `fk_registrations_team` (em `team_id`), criado automaticamente pelo MySQL.

O MySQL (InnoDB) exige um índice em cada coluna de chave estrangeira, e cria um sozinho quando não existe nenhum que sirva. Compare com a tabela `editions`, que tem `PRIMARY`, `fk_editions_league` e `fk_editions_organizer`: cada chave estrangeira ganhou o seu índice.

**Por que `edition_id` não ganhou índice próprio?** O índice do `UNIQUE (edition_id, team_id)` começa por `edition_id`. Um índice composto serve para buscas pela **primeira coluna** (e pelo conjunto das duas), então ele já atende a chave estrangeira de `edition_id`.

**Por que `team_id` ganhou o seu?** `team_id` é a **segunda** coluna do índice composto, e um índice assim não ajuda numa busca só por ela. Por isso o MySQL criou `fk_registrations_team`.

Consequências para as consultas:

- "Todas as inscrições de uma edição" usa o índice do `UNIQUE`.
- "Todas as inscrições de um time" usa `fk_registrations_team`.

## 6. Termos técnicos do dia

- **Parâmetro de construtor não usado:** assinatura que promete uma escolha e a descarta; confunde quem lê o código.
- **ORDINAL / STRING:** formas de o JPA guardar um enum (posição numérica ou nome em texto).
- **`protected`:** acesso para subclasses e para o mesmo pacote; não é "só quem herda".
- **Índice composto:** índice sobre mais de uma coluna; vale para a primeira coluna e para o conjunto, não para a segunda sozinha.
- **Chave estrangeira (FK):** coluna que aponta para o `id` de outra tabela e garante que o valor exista lá.
- **Constraint `UNIQUE` composta:** proíbe repetir uma combinação de colunas.

## 7. Pendências

- Confirmar o que o IntelliJ diz no ícone vermelho do `hashCode` da Registration (linha 77), que pode ser só efeito das tabelas que ainda não existiam no momento.
- O aviso "SQL dialect is not configured" nos arquivos `.sql` é só do IntelliJ; "Change dialect to…" configura o MySQL.
- Nomes das exceções (herança de `RuntimeException`, ligação com 404, 403 e 409) e a regra do `seatLimit` contra inscrições aprovadas: ficam para a etapa 4 (Service).
- Pendência antiga: o `ensurePending` usa `IllegalStateException` de forma provisória.

## 8. Próximos passos (dia 12)

Terminar as duas entidades que faltam, na ordem combinada:

1. **Standing** (tabela `standings`) e `V6__create_standings_table.sql`: referência única à Registration (1 para 1), punição de pontos e os valores recalculados dos jogos.
2. **Match** (tabela `matches`) e `V7__create_matches_table.sql`: edition, time mandante e time visitante (três chaves estrangeiras), rodada, data e placares.

Depois disso a etapa 3 termina e começa a etapa 4 (regras de negócio).
