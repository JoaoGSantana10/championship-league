# Dia 9 (06/12/2026): nomes em inglês, chaves estrangeiras e ordem das migrations

**Etapa:** 3 — Entidades e persistência (JPA, repositórios, migrations)
**Projeto:** championship-league

Nenhuma classe nova foi escrita hoje; o dia foi de decisões de nomes e de ordem, que preparam as classes e migrations dos próximos dias.

---

## 1. Onde estávamos

- A `Organizer` está completa: `@Table(name = "organizers")`, `equals` por id, `hashCode` constante, migration `V1` aplicada e `ddl-auto=validate` ligado.
- Pendências do ponto de partida: nomes em inglês das outras 6 entidades, ordem de criação, uma migration por entidade e nomes das exceções.

---

## 2. Nomes das entidades em inglês

| Português | Inglês | Tabela |
|---|---|---|
| Organizador | Organizer | organizers |
| Campeonato | League | leagues |
| Edição | Edition | editions |
| Time | Team | teams |
| Inscrição | Registration | registrations |
| Jogo | Match | matches |
| Classificação | Standing | standings |

Status da `Registration`: `PENDING`, `APPROVED`, `REJECTED`.

### Por que cada escolha

- **Match (e não Game):** "match" é o termo mais usado para uma partida de futebol. Descartamos "Football match" porque os critérios (3/1/0 pontos, saldo de gols) já deixam claro que o projeto é de futebol; isso fica na descrição do projeto e as classes mantêm nomes neutros.
- **Standing (e não Classification):** "classification" em inglês costuma significar categorizar algo por tipo. A tabela de pontos se chama "standings". A classe fica no singular porque cada linha representa **um time**; a tabela no banco fica no plural, como `organizers`.
- **League (e não Championship):** guarda só o nome que se repete a cada ano (como a Premier League). A `Edition` representa cada temporada.
- **Registration (e não Application nem Enrollment):** `Application` conflita com o pacote `application`, com a classe `ChampionshipLeagueApplication` e com o `application.properties`. `Enrollment` é mais usada para matrícula escolar. `Registration` é o termo de torneios esportivos ("team registration").
- **Team, Edition:** aceitos sem discussão.

Tarefa para depois: os documentos do dia 4 usam os nomes em português. Decidir se recebem uma nota com a tabela acima ou ficam como registro histórico.

---

## 3. Chaves estrangeiras (FKs): como descobrir

### O que é uma FK

Uma FK é uma coluna que guarda o **id de uma linha de outra tabela**. É como um bilhete com o número do documento de outra pessoa: a Edition guarda o número (id) da League a que pertence, em vez de copiar o nome da League.

### Regra principal: a FK fica no lado "muitos"

Para cada relação do modelo, faça a pergunta, olhando para cada lado:

> "Cada **X** tem exatamente **um** Y?"

- Se **sim**, o X guarda a coluna `y_id` (X tem a FK).
- Se **não** (X tem vários Y), o X não pode guardar, porque uma coluna só cabe um valor.

Exemplo, relação League 1:N Edition:

- "Cada Edition tem exatamente uma League?" **Sim** → a Edition tem `league_id`.
- "Cada League tem exatamente uma Edition?" **Não**, tem várias → a League não tem FK para a Edition.

### Os 3 tipos de relação

| Relação | Onde fica a FK |
|---|---|
| 1 para N | Na tabela do lado N ("muitos") |
| N para N | Em uma tabela do meio, com uma FK para cada lado (no projeto, a Registration liga Team e Edition) |
| 1 para 1 | Na tabela **dependente**, a que não faz sentido existir sem a outra (no projeto, a Standing depende da Registration) |

### Aplicando em cada tabela

| Tabela | Perguntas e respostas | FKs que ela tem |
|---|---|---|
| Organizer | Cada Organizer tem exatamente uma Edition? Não, promove várias | nenhuma |
| League | Cada League tem exatamente uma Edition? Não, várias | nenhuma |
| Team | Cada Team tem uma Registration? Não, uma por edição. Tem ligação direta com a Edition? Não, só pela Registration | nenhuma |
| Edition | Cada Edition tem uma League? Sim. Tem um Organizer? Sim | `league_id`, `organizer_id` |
| Registration | Cada Registration é de uma Edition? Sim. De um Team? Sim | `edition_id`, `team_id` |
| Standing | Cada Standing é de uma Registration? Sim (1 para 1, única) | `registration_id` |
| Match | Cada Match é de uma Edition? Sim. Tem um mandante? Sim. Um visitante? Sim | `edition_id`, `home_team_id`, `away_team_id` |

### Pontos que costumam confundir

- **Relação não é o mesmo que FK.** "League 1:N Edition" é a relação; a FK é a coluna `league_id` dentro da tabela `editions`. Descrever relações responde "quem se liga a quem"; listar FKs responde "qual coluna cada tabela tem".
- **Dizer "a FK fica em X" é o inverso de "X tem a FK".** São a mesma informação vista de lados opostos. Para a ordem de criação importa o formato "tabela → FKs que ela tem".
- **1 para 1:** a Standing só existe se a Registration existir (e for aprovada), mas a Registration existe sem Standing. Quem depende carrega a FK.
- **A Standing não tem FK para a Edition.** Ela chega à edição pela Registration, que já guarda `edition_id`. Uma segunda FK seria informação duplicada e poderia ficar inconsistente.
- **Match tem duas FKs para a mesma tabela (Team):** uma para o mandante e outra para o visitante, com restrição de serem times diferentes (regra do Service).
- **Tabela sem FK** é a que **não depende de ninguém** para existir: Organizer, League e Team.

---

## 4. Ordem de criação das tabelas

Regra: primeiro as tabelas sem FK; depois, cada tabela só pode vir depois de todas as tabelas que ela referencia.

| Ordem | Tabela | Depende de | Migration |
|---|---|---|---|
| 1 | organizers | nada | V1 (já aplicada) |
| 2 | leagues | nada | V2__create_leagues_table.sql |
| 3 | teams | nada | V3__create_teams_table.sql |
| 4 | editions | leagues, organizers | V4__create_editions_table.sql |
| 5 | registrations | editions, teams | V5__create_registrations_table.sql |
| 6 | standings | registrations | V6__create_standings_table.sql |
| 7 | matches | editions, teams | V7__create_matches_table.sql |

Onde a ordem é livre (League e Team entre si; Standing e Match entre si), o critério escolhido foi do mais simples ao mais complexo (menos FKs primeiro).

### Por que a ordem importa no Flyway

O Flyway executa as migrations pelo número. Se a `V4` (Edition) rodasse antes da League, o `CREATE TABLE` com `FOREIGN KEY` falharia por apontar para uma tabela inexistente, o Flyway interromperia e a aplicação não subiria.

Para pesquisar: o MySQL não desfaz alterações de estrutura (DDL) como o PostgreSQL. Quando uma migration falha, o Flyway registra a falha na `flyway_schema_history` e é preciso limpar esse registro antes de rodar de novo. Pesquisar "Flyway failed migration MySQL repair".

---

## 5. Classe antes da migration

Decisão: seguir o ritmo da Organizer, entidade por entidade: **primeiro a classe, depois a migration**, começando pela League.

Ponto de atenção: com `ddl-auto=validate`, se a classe existir e a aplicação rodar antes da migration, o Hibernate vai procurar uma tabela que não existe. Rodar a aplicação só depois de classe e migration estarem escritas.

---

## 6. Onde paramos e ponto de partida do dia 10 (07/12/2026)

Etapa 3 em andamento, sem classes novas ainda.

Para o dia 10:

1. Escrever a classe `League`. Pensar quais decisões da `Organizer` valem para ela (tabela, tipo e geração do id, tratamento do name, construtores, `equals` e `hashCode`) e quais não se aplicam.
2. Escrever a `V2__create_leagues_table.sql`.
3. Rodar a aplicação e conferir a migration e o validate.

Ainda a decidir em dias futuros: nomes das exceções e demais classes/migrations (`Team`, `Edition`, `Registration`, `Standing`, `Match`).
