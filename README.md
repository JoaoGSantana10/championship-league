<div align="center">

# Championship League

**Uma base para organizar ligas, edições e campeonatos esportivos em um só lugar.**

[![Status](https://img.shields.io/badge/status-em%20desenvolvimento-orange)](#progresso-de-desenvolvimento)
[![License](https://img.shields.io/github/license/JoaoGSantana10/championship-league)](LICENSE)

**Status: em desenvolvimento — regras de negócio em construção**

</div>

---

## Sobre o projeto

O Championship League é um backend em desenvolvimento para apoiar a organização de campeonatos e ligas. A proposta é
reunir o ciclo de uma competição: configurar uma edição, receber inscrições de times, registrar partidas e acompanhar
resultados e classificação.

O domínio, a persistência e os 14 primeiros casos de uso já estão implementados. A etapa atual inicia a exposição do
sistema pela API HTTP, começando pela organização das exceções que serão convertidas em respostas. As funcionalidades
descritas como objetivo abaixo representam o escopo planejado do MVP — nem todas estão disponíveis ainda.

## Objetivo do MVP

- **Organizar competições:** cadastrar ligas e criar edições com período de inscrição e limite de vagas.
- **Gerenciar inscrições:** permitir que times se inscrevam e que suas inscrições sejam aprovadas ou rejeitadas.
- **Registrar partidas:** associar jogos a uma edição, definir rodada e data e registrar placares.
- **Acompanhar a classificação:** consolidar pontos, vitórias, empates, derrotas e gols por time.
- **Manter o histórico:** separar os dados por edição para que cada campeonato tenha seu próprio ciclo.

### Modelo de domínio

| Conceito | Papel no campeonato |
|---|---|
| `Organizer` | Organiza uma edição |
| `League` | Identifica a liga ou competição |
| `Edition` | Agrupa a competição, o período de inscrição e o limite de vagas |
| `Team` | Representa um time participante |
| `Registration` | Vincula um time a uma edição e acompanha o status da inscrição |
| `Match` | Representa uma partida da edição, com rodada, data e placar |
| `Standing` | Guarda os números da classificação e a dedução de pontos de uma inscrição aprovada |

### Regras de domínio já modeladas

- Uma classificação só pode ser criada para uma inscrição aprovada.
- A classificação mantém os números dos jogos; partidas e resultados são validados antes de alterar o estado.
- Jogos ainda não disputados têm os dois placares vazios. O organizador da edição pode registrar o resultado uma vez, somente quando o jogo não tem placar; a correção só é permitida quando já há um placar completo. Um jogo com apenas um dos placares preenchido não pode ser registrado nem corrigido.
- A dedução de pontos é armazenada como valor positivo; os pontos efetivos são **pontos dos jogos − dedução**.
- Quando um placar é registrado ou corrigido, a classificação dos dois times do jogo é recalculada do zero com base
  em todos os jogos disputados da edição e do time. O processo atualiza pontos, resultados, gols e jogos disputados.
  A dedução de pontos não entra nesse recálculo e continua sendo aplicada separadamente.
- As buscas necessárias já estão preparadas: `Registration` por edição e time, `Standing` por inscrição e
  jogos disputados de uma edição para um time com `@Query` JPQL.

## Arquitetura

A implementação está sendo construída de forma incremental. O modelo de domínio fica no pacote `domain`, com
entidades JPA e regras que dependem dos próprios objetos. A camada `application` já contém DTOs, exceções e Services
que orquestram os primeiros casos de uso. O esquema do MySQL é versionado com Flyway; o Hibernate valida o mapeamento
com `ddl-auto=validate`, sem criar ou alterar tabelas automaticamente.

```text
src/main/java/.../
├── ChampionshipLeagueApplication.java
├── application/
│   ├── dto/
│   │   ├── input/                  # Requests recebidos pelos casos de uso
│   │   └── output/                 # Responses devolvidos pelos casos de uso
│   ├── exception/                  # Exceções da aplicação
│   └── service/                    # Orquestração dos casos de uso
└── domain/
    ├── exception/                  # Exceções próprias do domínio
    └── ...                         # Entidades, regras e repositórios

src/main/resources/
├── application.properties          # Configuração da aplicação e conexão
└── db/migration/                   # Histórico do esquema mantido pelo Flyway
```

A camada HTTP (controllers e tratamento de erros para respostas HTTP) ainda não foi criada. As exceções de domínio
`InvalidDataException` e `InvalidStateException` separam dados inválidos e estados incompatíveis das exceções Java,
preservando a independência do domínio em relação à aplicação. Quando a camada HTTP entrar, ela chamará os Services
sem colocar regras de negócio nos controllers nem expor as entidades do domínio diretamente.

### Casos de uso implementados

A etapa 4 (regras de negócio) está concluída, com 14 casos de uso. Eles têm `Service`, `Request` e `Response`;
os DTOs são `record`s e carregam dados entre as camadas, enquanto os Services usam injeção de dependência por
construtor e retornam os dados da entidade salva.

| Caso de uso | Entrada | Saída | Comportamento principal |
|---|---|---|---|
| Cadastrar `Organizer` | `OrganizerRequest(name)` | `OrganizerResponse(id, name)` | Valida e salva o organizador |
| Criar `League` | `LeagueRequest(name)` | `LeagueResponse(id, name)` | Valida e salva a liga |
| Criar `Edition` | `EditionRequest(leagueId, organizerId, startOfRegistration, endOfRegistration, seatLimit)` | `EditionResponse(id, organizerId, leagueId, startOfRegistration, endOfRegistration, seatLimit)` | Busca liga e organizador pelos ids, cria e salva a edição |
| Cadastrar `Team` | `TeamRequest(name)` | `TeamResponse(id, name)` | Valida e salva o time |
| Criar `Registration` | `RegistrationRequest(editionId, teamId)` | `RegistrationResponse(id, editionId, teamId, status)` | Confere entidades, período de inscrição e duplicidade; nova inscrição começa `PENDING` |
| Aprovar ou rejeitar `Registration` | `HandleRegistrationRequest(registrationId, organizerId)` | `RegistrationResponse(id, editionId, teamId, status)` | Confere o organizador responsável; aprovação respeita o limite de vagas e cria uma `Standing` zerada; rejeição não cria classificação |
| Gerar calendário de pontos corridos | `CalendarGenerationRequest(organizerId, editionId, firstMatchDate, matchIntervalDays)` | — | Valida o pedido, a edição e as inscrições; calcula confrontos e a data de cada rodada em turno único; cria e persiste os `Match` em uma transação |
| Registrar placar | `MatchResultRequest(organizerId, matchId, homeScore, awayScore)` | `MatchResultResponse(matchId, editionId, homeTeamId, awayTeamId, homeScore, awayScore, matchDay, matchDate)` | Valida os dados, busca o jogo, confere o organizador da edição, recusa um placar já definido e recalcula a classificação dos dois times |
| Corrigir placar | `CorrectMatchResultRequest(matchId, organizerId, homeScore, awayScore)` | `CorrectMatchResultResponse(id, editionId, homeTeamId, awayTeamId, homeScore, awayScore, matchDay, matchDate)` | Valida os dados, busca o jogo, confere a permissão antes do estado, só corrige um placar completo já registrado e recalcula a classificação dos dois times |
| Aplicar dedução de pontos | `HandlePointsDeductionRequest(editionId, teamId, organizerId, pointsDeduction)` | `HandlePointsDeductionResponse(editionId, teamId, pointsDeduction, pointsTotalAfterDeduction)` | Confere a inscrição, a classificação e o organizador; exige dedução positiva e soma o valor informado à punição atual |
| Corrigir dedução de pontos | `HandlePointsDeductionRequest(editionId, teamId, organizerId, pointsDeduction)` | `HandlePointsDeductionResponse(editionId, teamId, pointsDeduction, pointsTotalAfterDeduction)` | Confere a inscrição, a classificação e o organizador; aceita valor não negativo e substitui a punição atual |

As entidades `Organizer`, `League` e `Team` rejeitam nomes nulos, em branco ou com mais de 255 caracteres. A `Edition`
exige datas não nulas, início do período de inscrição anterior ao fim, `seatLimit` positivo e referências válidas a
`Organizer` e `League`. Se uma dessas referências não existir, o `EditionService` lança
`ResourceNotFoundException`. Essa exceção ainda não é convertida em HTTP 404 porque a camada HTTP não foi
implementada.

O período de inscrição inclui os instantes exatos de início e fim. Uma equipe só pode ter uma inscrição por edição,
independentemente do status. Apenas o organizador associado à edição pode aprovar ou rejeitar a inscrição; a aprovação
é transacional, verifica o limite de vagas e cria uma classificação inicial. A aplicação ainda recebe o `organizerId`
diretamente no pedido, portanto essa identificação não é autenticação: a proteção por token está planejada para uma
etapa posterior.

O calendário só pode ser gerado depois que o período de inscrição terminou, sem partidas já existentes e com pelo menos
dois times aprovados. A existência de partidas também impede aprovar novas inscrições; rejeitar uma inscrição continua
permitido. Essas condições estão implementadas no `CalendarService`, `RegistrationService`, `Edition` e
`MatchRepository`. O organizador informa a data do primeiro jogo e o intervalo entre rodadas; o algoritmo de turno único
calcula confrontos, rodadas e a data de cada rodada, incluindo folgas para quantidades ímpares de times e alternância
de mando. Os `Match` são criados e persistidos em uma transação. A mensagem do bloqueio de período também precisa
distinguir inscrições ainda não iniciadas das que continuam abertas.

`ResourceNotFoundException` representa recursos inexistentes, `NotAllowedException` representa falta de permissão e
`BadRequestException` representa dados de entrada inválidos identificados na aplicação. No domínio, `InvalidDataException`
representa dados inválidos e `InvalidStateException` representa uma ação incompatível com o estado. O registro e a
correção de placar usam `ConflictException` para conflitos de estado. Os códigos HTTP 404, 403, 400 e 409 são os
resultados planejados; como a camada HTTP e seu `@ExceptionHandler` ainda não existem, essas exceções ainda não são
traduzidas em respostas HTTP. O recálculo automático
da classificação já está implementado: depois de registrar ou corrigir um placar, `MatchService` recalcula as
classificações dos dois times dentro da mesma transação. Os casos de uso de consulta da edição estão implementados para
classificação, jogos e inscrições. A aplicação e a correção de deduções também estão implementadas: a primeira soma uma
dedução positiva, enquanto a segunda substitui o valor e aceita zero para remover a punição. Ambas verificam o
organizador antes de buscar a classificação e retornam
a dedução acumulada e o total de pontos após a dedução.

### Relações principais

| Origem | Relação | Destino |
|---|---|---|
| `Organizer` | Organiza | `Edition` |
| `League` | Agrupa | `Edition` |
| `Edition` | Recebe inscrições | `Registration` |
| `Team` | Participa por meio de | `Registration` |
| `Registration` aprovada | Tem classificação | `Standing` |
| `Edition` | Agrupa partidas | `Match` |
| `Match` | Referencia mandante e visitante | `Team` |

## Progresso de desenvolvimento

| Frente | Situação | Detalhes |
|---|---|---|
| Base do projeto | Concluída | Spring Boot, Gradle e configuração inicial |
| Domínio e persistência | Concluída | Entidades principais concluídas; migrations Flyway V1–V7 aplicadas |
| Classificação | Concluída | `Standing` e tabela criados na migration V6 |
| Partidas | Concluída | `Match` e tabela criados na migration V7 |
| Repositórios | Concluída | 7 interfaces Spring Data JPA reconhecidas pela aplicação, incluindo buscas por inscrição, classificação e jogos disputados |
| Regras de negócio | Concluída | Etapa 4; os 14 casos de uso estão implementados |
| API HTTP | Em andamento | Etapa 5 iniciada pela classificação das exceções; controllers e handler ainda pendentes |
| Testes | Em evolução | Estrutura de testes configurada com JUnit e Spring Boot Test |

**Próximo marco:** concluir as verificações de exceções e criar os controllers e handlers, começando por `POST /organizers`.

## Tecnologias e ferramentas

<div>

[![Java](https://img.shields.io/badge/Java-25-ED8B00?logo=openjdk&logoColor=white)](https://openjdk.org/)
[![Spring Boot](https://img.shields.io/badge/Spring_Boot-4.2-6DB33F?logo=springboot&logoColor=white)](https://spring.io/projects/spring-boot)
[![MySQL](https://img.shields.io/badge/MySQL-9.7-4479A1?logo=mysql&logoColor=white)](https://www.mysql.com/)
[![Hibernate](https://img.shields.io/badge/Hibernate-JPA-59666C?logo=hibernate&logoColor=white)](https://hibernate.org/)
[![Flyway](https://img.shields.io/badge/Flyway-Migrations-CC0200?logo=flyway&logoColor=white)](https://flywaydb.org/)
[![Gradle](https://img.shields.io/badge/Gradle-Build-02303A?logo=gradle&logoColor=white)](https://gradle.org/)
[![Docker Compose](https://img.shields.io/badge/Docker_Compose-Database-2496ED?logo=docker&logoColor=white)](https://docs.docker.com/compose/)

</div>

| Tecnologia | Uso no projeto |
|---|---|
| Java 25 | Linguagem e runtime |
| Spring Boot 4.2 | Configuração e inicialização da aplicação |
| Spring Data JPA / Hibernate | Persistência e mapeamento objeto-relacional |
| MySQL 9.7 | Banco de dados relacional de desenvolvimento |
| Flyway | Versionamento das alterações do esquema |
| Gradle | Build e execução dos testes |
| Docker Compose | Inicialização local do MySQL |

## Executar localmente

### Pré-requisitos

- JDK 25
- Docker com Docker Compose

### Aplicação

Na raiz do repositório, inicie a aplicação:

```bash
./gradlew bootRun
```

O suporte a Docker Compose do Spring Boot inicia o MySQL definido em `compose.yml`. A aplicação se conecta ao banco
local na porta `3307`; o Flyway aplica as migrations disponíveis durante a inicialização.

No Windows, use `gradlew.bat bootRun`.

### Testes

```bash
./gradlew test
```

## Documentação de desenvolvimento

Os registros de desenvolvimento documentam as decisões de modelagem, os aprendizados e os próximos passos.

<details>
<summary><strong>Semana 1 — planejamento e início do projeto</strong></summary>

- [Jogo e regras do MVP — dia 1](docs/semana-1/dia-1/jogo-e-regras-do-mvp.md)
- [Relacionamentos, inscrição e classificação — dia 2](docs/semana-1/dia-2/relacionamentos-inscricao-classificacao.md)
- [Entidades e relacionamentos da edição — dia 3](docs/semana-1/dia-3/entidades-edicao-e-relacionamentos.md)
- [Regras de inscrição e classificação — dia 3](docs/semana-1/dia-3/regras-de-inscricao-e-classificacao.md)
- [Decisões de modelagem da edição — dia 3](docs/semana-1/dia-3/decisoes-de-modelagem-da-edicao.md)
- [Modelo completo e revisão — dia 4](docs/semana-1/dia-4/modelo-completo-e-revisao.md)
- [Criação do projeto e estrutura de pacotes — dia 5](docs/semana-1/dia-5/criacao-do-projeto-e-estrutura-de-pacotes.md)
- [Persistência, Flyway e primeira entidade — dia 6](docs/semana-1/dia-6/fim-da-etapa-2-persistencia-flyway-primeira-entidade.md)
- [Validação de `name` na Organizer — dia 7](docs/semana-1/dia-7/validacao-do-name-na-organizer.md)

</details>

<details>
<summary><strong>Semana 2 — persistência e entidades</strong></summary>

- [Tabela, equals/hashCode e migration da Organizer — dia 8](docs/semana-2/dia-8/tabela-equals-hashcode-migration-da-organizer.md)
- [Nomes em inglês, FKs e ordem das migrations — dia 9](docs/semana-2/dia-9/nomes-em-ingles-fks-e-ordem-das-migrations.md)
- [League, Team, Edition e migrations V2 a V4 — dia 10](docs/semana-2/dia-10/league-team-edition-migrations-v2-v4.md)
- [Registration e migration V5 — dia 11](docs/semana-2/dia-11/registration-e-migration-v5.md)
- [Standing, Match e migrations V6 e V7 — dia 12](docs/semana-2/dia-12/standing-match-migrations-v6-v7.md)
- [Repositórios, planejamento da etapa 4 e cadastro de Organizer — dia 13](docs/semana-2/dia-13/repositorios-planejamento-etapa-4.md)
- [Casos de uso da etapa 4: Organizer, League, Edition e Team — dia 14](docs/semana-2/dia-14/casos-de-uso-etapa-4-organizer-league-edition-team.md)

</details>

<details>
<summary><strong>Semana 3 — regras de negócio</strong></summary>

- [Inscrição, aprovação e rejeição — dia 15](docs/semana-3/dia-15/inscricao-aprovacao-e-rejeicao.md)
- [Verificações da geração do calendário — dia 16](docs/semana-3/dia-16/verificacoes-geracao-calendario.md)
- [Geração do calendário em turno único — dia 17](docs/semana-3/dia-17/geracao-calendario-turno-unico.md)
- [Datas do calendário e validações do `generateCalendar` — dia 18](docs/semana-3/dia-18/datas-calendario-validacoes-generate-calendar.md)
- [Datas, transação e salvamento dos jogos do calendário — dia 19](docs/semana-3/dia-19/datas-transacao-e-salvamento-dos-jogos-do-calendario.md)
- [Registrar placar — dia 20](docs/semana-3/dia-20/registrar-placar.md)
- [Corrigir placar, DTOs próprios e ordem das verificações — dia 21](docs/semana-3/dia-21/corrigir-placar-dtos-e-ordem-das-verificacoes.md)

</details>

<details>
<summary><strong>Semana 4 — recalculo e consultas</strong></summary>

- [Recalculo da classificação e consulta dos jogos — dia 22](docs/semana-4/dia-22/recalculo-da-classificacao-e-consulta-dos-jogos.md)
- [Recalculo completo da classificação — dia 23](docs/semana-4/dia-23/recalculo-completo-da-classificacao.md)
- [Aplicar e corrigir dedução de pontos — dia 24](docs/semana-4/dia-24/aplicar-e-corrigir-deducao-de-pontos.md)
- [Consulta da classificação (desenho) — dia 25](docs/semana-4/dia-25/consulta-da-classificacao-desenho.md)
- [Consultas da edição (itens 12, 13 e 14) — dia 26](docs/semana-4/dia-26/consultas-da-edicao-itens-12-13-14.md)
- [Exceções de domínio e início da etapa 5 — dia 27](docs/semana-4/dia-27/excecoes-de-dominio-e-inicio-da-etapa-5.md)
- [Classificação das exceções e desenho das respostas de erro — dia 28](docs/semana-4/dia-28/classificacao-das-excecoes-e-desenho-das-respostas-de-erro.md)

</details>

<details>
<summary><strong>Semana 5 — início em 27/12/2026</strong></summary>

- [Handler de erros e primeiro controller — dia 29](docs/semana-5/dia-29/handler-de-erros-e-primeiro-controller.md)
- [Endpoints e erros de requisição — dia 30](docs/semana-5/dia-30/endpoints-e-erros-de-requisicao.md)
- [Aprovar e rejeitar inscrição — dia 31](docs/semana-5/dia-31/aprovar-e-rejeitar-inscricao.md)
- [Calendário, placar e dedução de pontos na API — dia 32](docs/semana-5/dia-32/calendario-placar-e-deducao-de-pontos-na-api.md)
- [Consultas da edição na API — dia 33](docs/semana-5/dia-33/consultas-da-edicao-na-api.md)
- [Planejamento da segurança — dia 34](docs/semana-5/dia-34/planejamento-da-seguranca-jwt-e-perfis.md)

</details>

---

<div align="center">

Feito para aprender, modelar e construir — uma edição de cada vez. 🏆

</div>
