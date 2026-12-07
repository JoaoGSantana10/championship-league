# Dia 10 (07/12/2026) — League, Team, Edition e migrations V2 a V4

**Etapa:** 3 — Entidades e persistência (JPA, repositórios, migrations)

## 1. Resumo do dia

Hoje foram concluídas três entidades do domínio e as três migrations correspondentes:

| Entidade | Tabela | Migration | Situação |
|---|---|---|---|
| League (Campeonato) | `leagues` | `V2__create_leagues_table.sql` | aplicada |
| Team (Time) | `teams` | `V3__create_teams_table.sql` | aplicada |
| Edition (Edição) | `editions` | `V4__create_editions_table.sql` | aplicada |

Com a Organizer (dias 6 a 8), o banco agora tem 4 tabelas de negócio mais a `flyway_schema_history`. A aplicação sobe com `ddl-auto=validate`.

## 2. League e Team

As duas seguem a estrutura da Organizer:

- `@Entity` e `@Table` com o nome da tabela no plural (`leagues`, `teams`).
- `@Getter` na classe, `@NoArgsConstructor(access = AccessLevel.PROTECTED)` e id `UUID` com `GenerationType.UUID`.
- `name` com `@NotBlank` e `@Column(nullable = false)`.
- Construtor e `setName` chamam o método privado `validatedName`, que lança `IllegalArgumentException` se o nome for nulo ou vazio e devolve o nome.
- `equals` compara o id (usando `instanceof` e os getters); `hashCode` devolve `Classe.class.hashCode()`.
- Correção do dia: o `validatedName` da Team estava `public` e passou para `private`, porque é um detalhe interno da classe; o público é o `setName`.

Migrations: `id BINARY(16) NOT NULL`, `name VARCHAR(255) NOT NULL`, `PRIMARY KEY (id)`.

## 3. Edition

### 3.1 Campos

| Campo | Tipo | Observação |
|---|---|---|
| `id` | `UUID` | gerado pelo JPA |
| `startOfRegistration` | `LocalDateTime` | início do período de inscrição; `nullable = false` |
| `endOfRegistration` | `LocalDateTime` | fim do período de inscrição; `nullable = false` |
| `seatLimit` | `int` | limite de vagas; `nullable = false` |
| `organizer` | `Organizer` | `@ManyToOne`, `@JoinColumn(name = "organizer_id", nullable = false)` |
| `league` | `League` | `@ManyToOne`, `@JoinColumn(name = "league_id", nullable = false)` |

Decisão: `LocalDateTime` em vez de `Timestamp`, porque o projeto quer a hora junto com a data e `LocalDateTime` é o tipo moderno do Java para isso.

### 3.2 Regras que dependem só do próprio objeto (validadas na entidade)

1. As duas datas não podem ser nulas.
2. O início tem que ser **estritamente antes** do fim (igual não vale).
3. O limite de vagas tem que ser maior que 0.
4. Liga e organizador não podem ser nulos.

### 3.3 Construtor

O construtor recebe `startOfRegistration`, `endOfRegistration`, `seatLimit`, `organizer` e `league`. A conferência vem **antes** da atribuição:

- `validateDates(inicio, fim)`: `void`, porque a regra envolve dois campos juntos. Testa `null` primeiro e só depois `isBefore`.
- `validatedOrganizer`, `validatedLeague` e `validatedSeatLimit`: validam um campo e devolvem o valor, no mesmo estilo do `validatedName`.

Bug corrigido no dia: a condição estava invertida e lançava exceção para uma edição **válida** (10h antes de 12h). A condição certa é `!startOfRegistration.isBefore(endOfRegistration)`. O erro foi achado com teste de mesa.

### 3.4 O que pode mudar depois de criada

- `organizer` e `league`: **sem setter** (uma edição não troca de liga nem de organizador), como o `id`.
- As duas datas: mudam **juntas**, num único método público, `rescheduleRegistrationPeriod(novoInicio, novoFim)`. Ele chama `validateDates` com os dois valores novos e só então atribui. Um setter por data não funcionaria: para adiar a edição inteira, o primeiro setter falharia porque o novo início ficaria depois do fim antigo. O "validate" saiu do nome, porque o método **faz** a troca (a conferência é detalhe interno).
- `seatLimit`: `public void setSeatLimit(int)`, que atribui `validatedSeatLimit(novoValor)`. Retorno `void`, como todo setter; quem quiser ver o valor usa o getter.

### 3.5 Regra que ficou para o Service

"O limite de vagas não pode ficar abaixo do número de inscrições aprovadas" precisa consultar as inscrições no banco, o que a Edition não faz sozinha. Fica no `Service`, na etapa 4 (regras de negócio).

### 3.6 equals e hashCode

`equals` por id (com `instanceof`, `getId()` e `false` quando algum id é nulo) e `hashCode` constante por classe (`Edition.class.hashCode()`), pelo mesmo motivo das outras entidades.

## 4. Migration V4

```sql
CREATE TABLE editions (
    id BINARY(16) NOT NULL,
    organizer_id BINARY(16) NOT NULL,
    league_id BINARY(16) NOT NULL,
    start_of_registration DATETIME(6) NOT NULL,
    end_of_registration DATETIME(6) NOT NULL,
    seat_limit INT NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT fk_editions_organizer
        FOREIGN KEY (organizer_id) REFERENCES organizers(id),
    CONSTRAINT fk_editions_league
        FOREIGN KEY (league_id) REFERENCES leagues(id)
);
```

Pontos:

- As colunas das FKs têm o mesmo tipo das colunas referenciadas (`BINARY(16)`).
- Cada FK tem a sua `CONSTRAINT` com nome.
- `DATETIME(6)` é a precisão que o Hibernate 6 usa por padrão para `LocalDateTime` no MySQL; assim o `validate` não reclama.
- O primeiro rascunho esqueceu o `seat_limit` (5 colunas para 6 campos). Foi encontrado comparando a lista de campos da classe com as colunas da tabela. **Conferir campo por coluna antes de rodar** passa a ser rotina em toda migration.
- Resultado: a aplicação subiu, a V4 foi aplicada e o banco mostra `editions` com 6 colunas e 2 foreign keys.

## 5. Situação e próximos passos (ainda na etapa 3)

Ordem de criação das entidades: League ✅ → Team ✅ → Edition ✅ → **Registration** → Standing → Match.

- Próxima: **Registration** (`edition_id`, `team_id`, status com `PENDING`, `APPROVED`, `REJECTED`; par time + edição único) e a `V5__create_registrations_table.sql`.
- Depois: Standing (V6) e Match (V7).
- Pendências: nomes das exceções; regra do `seatLimit` contra as inscrições aprovadas (Service, etapa 4); pergunta em aberto do dia 8 sobre o custo de muitos objetos no mesmo hash.

## 6. Glossário

- **Entidade (`@Entity`)**: classe que representa uma linha de uma tabela do banco.
- **`@Table`**: define o nome da tabela da entidade.
- **Lombok / `@Getter`**: biblioteca que gera código repetitivo (como os getters) na compilação.
- **`@NoArgsConstructor(access = PROTECTED)`**: construtor sem argumentos que o Hibernate usa para criar o objeto; protegido para o código comum não usar.
- **UUID / `BINARY(16)`**: identificador único universal; no MySQL é guardado em 16 bytes.
- **`@NotBlank`**: validação que barra texto nulo, vazio ou só com espaços, ao salvar.
- **`nullable = false`**: a coluna não aceita `null` (barra só `null`, não texto vazio).
- **Construtor**: código que roda quando o objeto nasce; aqui garante que ele só existe válido.
- **Setter**: método que altera um campo depois de criado.
- **Estado inválido**: objeto com dados que quebram as regras; a conferência antes de atribuir impede isso.
- **`IllegalArgumentException`**: exceção do Java para um argumento inválido.
- **`equals` / `hashCode`**: definem quando dois objetos são "o mesmo" e como entram em coleções como `HashSet`.
- **Proxy LAZY**: objeto "substituto" que o Hibernate cria e só carrega do banco quando usado; por isso se usa `instanceof` e os getters.
- **`@ManyToOne` / `@JoinColumn`**: muitos objetos apontam para um (muitas edições para uma liga); a coluna da chave estrangeira é a do `@JoinColumn`.
- **FK (chave estrangeira)**: coluna que aponta para o id de outra tabela e impede referências inexistentes.
- **Migration / Flyway**: arquivo SQL versionado (`V4__...`) que o Flyway executa em ordem para criar e alterar o banco.
- **`flyway_schema_history`**: tabela em que o Flyway registra as migrations já aplicadas; por isso não se edita uma migration aplicada.
- **`ddl-auto=validate`**: o Hibernate só confere se as entidades batem com as tabelas e não cria nada.
- **`LocalDateTime` / `DATETIME(6)`**: data e hora sem fuso no Java e no MySQL; o `(6)` é a precisão da fração de segundo.
- **`CONSTRAINT`**: regra nomeada da tabela (como uma FK).
- **Service**: camada onde ficam as regras de negócio que precisam de algo de fora da entidade.
- **Teste de mesa**: simular o código à mão com valores de exemplo para achar erros de lógica.
- **snake_case**: nomes com `_` entre as palavras (`seat_limit`), padrão das colunas do banco.
