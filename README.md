# championship-league

Uma plataforma para organizar campeonatos e ligas esportivas. A proposta é permitir que organizadores configurem
edições, que times se inscrevam e que os resultados e a classificação do campeonato possam ser acompanhados em um só
lugar.

> **Status:** em desenvolvimento. O projeto está na etapa de construção do domínio e da persistência; os fluxos da
> aplicação ainda estão sendo implementados.

## Objetivo do MVP

O modelo do produto está sendo construído em torno de uma liga e de suas edições. Uma edição tem um organizador, um
período de inscrição e um limite de vagas. Os times podem se inscrever, e a evolução planejada inclui partidas,
resultados e classificação.

O domínio está sendo dividido nas seguintes entidades:

| Entidade | Responsabilidade |
|---|---|
| `Organizer` | Organiza uma ou mais edições |
| `League` | Representa a liga ou campeonato |
| `Edition` | Representa uma edição da liga, com período de inscrição e limite de vagas |
| `Team` | Representa um time que pode participar de edições |
| `Registration` | Liga um time a uma edição e acompanha o status da inscrição |
| `Standing` | Representa a posição e os números de um time na classificação |
| `Match` | Representa uma partida entre dois times de uma edição |

As entidades restantes e os fluxos de negócio serão implementados nas próximas etapas.

## Arquitetura

O projeto segue uma versão pragmática da Clean Architecture, mantendo as dependências direcionadas ao domínio:

- `domain`: entidades e interfaces de repositório.
- `application`: serviços, casos de uso, exceções e DTOs de entrada e saída.
- `infrastructure/http`: controllers e tratamento de exceções HTTP.

O mapeamento JPA fica diretamente nas entidades de domínio. O Flyway controla as alterações do esquema do banco, e o
Hibernate usa `ddl-auto=validate` para conferir o mapeamento sem criar tabelas automaticamente.

## Progresso do desenvolvimento

| Etapa | Situação | Resultado |
|---|---|---|
| 1 — Planejamento e modelagem | Concluída (dias 1–4) | Regras do MVP, relacionamentos e modelo inicial |
| 2 — Criação do projeto | Concluída (dia 5) | Estrutura inicial da aplicação e dos pacotes |
| 3 — Entidades e persistência | Em andamento (dias 6–11) | `Organizer`, `League`, `Team`, `Edition` e `Registration`; migrations V1 a V5 aplicadas |
| 4 — Regras de negócio | Próxima | Serviços e regras que dependem de consultas ao banco |

**Próximo passo:** implementar `Standing` (V6) e `Match` (V7). Depois de concluir essas entidades, começa a etapa 4;
as regras que dependem de consultas ao banco, como validar o limite de vagas, serão tratadas nos serviços.

## Tecnologias e ferramentas

- Java e Spring Boot
- JPA/Hibernate para o mapeamento objeto-relacional
- MySQL como banco de dados
- Flyway para versionamento das migrations
- Gradle para build e execução dos testes

## Documentação de desenvolvimento

Os registros diários incluem decisões de modelagem, aprendizados, correções e próximos passos.

### Semana 1

- [Jogo e regras do MVP — dia 1](docs/semana-1/dia-1/jogo-e-regras-do-mvp.md)
- [Relacionamentos, inscrição e classificação — dia 2](docs/semana-1/dia-2/relacionamentos-inscricao-classificacao.md)
- [Entidades e relacionamentos da edição — dia 3](docs/semana-1/dia-3/entidades-edicao-e-relacionamentos.md)
- [Regras de inscrição e classificação — dia 3](docs/semana-1/dia-3/regras-de-inscricao-e-classificacao.md)
- [Decisões de modelagem da edição — dia 3](docs/semana-1/dia-3/decisoes-de-modelagem-da-edicao.md)
- [Modelo completo e revisão — dia 4](docs/semana-1/dia-4/modelo-completo-e-revisao.md)
- [Criação do projeto e estrutura de pacotes — dia 5](docs/semana-1/dia-5/criacao-do-projeto-e-estrutura-de-pacotes.md)
- [Persistência, Flyway e primeira entidade — dia 6](docs/semana-1/dia-6/fim-da-etapa-2-persistencia-flyway-primeira-entidade.md)
- [Validação de `name` na Organizer — dia 7](docs/semana-1/dia-7/validacao-do-name-na-organizer.md)

### Semana 2

- [Tabela, equals/hashCode e migration da Organizer — dia 8](docs/semana-2/dia-8/tabela-equals-hashcode-migration-da-organizer.md)
- [Nomes em inglês, FKs e ordem das migrations — dia 9](docs/semana-2/dia-9/nomes-em-ingles-fks-e-ordem-das-migrations.md)
- [League, Team, Edition e migrations V2 a V4 — dia 10](docs/semana-2/dia-10/league-team-edition-migrations-v2-v4.md)
- [Registration e migration V5 — dia 11](docs/semana-2/dia-11/registration-e-migration-v5.md)

## Executar os testes

Na raiz do projeto, execute:

```bash
./gradlew test
```
