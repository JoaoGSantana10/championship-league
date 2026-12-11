# Dia 13 (10/12/2026) — Repositórios e planejamento da etapa 4

**Etapa:** 3 concluída; etapa 4 iniciada

Hoje a etapa 3 (entidades e persistência) foi fechada e a etapa 4 (regras de negócio) começou a ser planejada.

## 1. O que ficou pronto

| Item | Situação |
|---|---|
| Migration V7 (`matches`) | Aplicada; tabela criada e aplicação iniciada |
| Repositórios do domínio | 7 interfaces prontas e reconhecidas pelo Spring Data |
| Commit dos repositórios | Criado com prefixo `feat` |
| Consultas futuras | Localização definida por tabela lida |
| Casos de uso da etapa 4 | 14 itens organizados pela ordem de dependência |
| Item 1 — cadastrar Organizer | Entrada, saída e validações definidas; passos ficaram para o dia 14 |

## 2. Estado das entidades e da persistência

| Camada | Situação |
|---|---|
| Entidades (`domain`) | 7 prontas: Organizer, League, Edition, Team, Registration, Standing e Match |
| Migrations (Flyway) | V1 a V7 aplicadas |
| Repositórios (`domain`) | 7 prontos com corpo vazio |
| Services e casos de uso (`application`) | Ainda não existem |
| Controllers (`infrastructure/http`) | Ainda não existem |

## 3. Repositórios

Um repositório conversa com o banco para uma entidade. Os casos de uso não escrevem SQL diretamente: chamam o
repositório para salvar, buscar, listar ou apagar dados.

Todos os repositórios seguem o formato da interface `OrganizerRepository`:

```java
package com.github.joaogsantana10.championshipleague.domain;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface OrganizerRepository extends JpaRepository<Organizer, UUID> {
}
```

Os demais repositórios têm o mesmo formato, alterando o nome da interface e o tipo da entidade:
`LeagueRepository`, `EditionRepository`, `TeamRepository`, `RegistrationRepository`, `StandingRepository` e
`MatchRepository`. O segundo tipo é sempre `UUID`, porque todas as entidades usam UUID como identificador.

`JpaRepository` já fornece métodos como `save`, `findById`, `findAll`, `existsById` e `deleteById`. Por isso os
corpos ficam vazios por enquanto.

O aviso `no usages` no IntelliJ é normal: os repositórios ainda não são usados por casos de uso. Ele deixará de
aparecer quando a etapa 4 passar a injetá-los.

Na subida da aplicação, o Spring Data encontrou 7 interfaces de repositório. Como `ddl-auto=validate` está ativo,
o Hibernate também confirmou que as entidades correspondem às tabelas do Flyway. Esse teste não prova ainda que
dados podem ser salvos e recuperados de verdade; isso será coberto pelos casos de uso.

## 4. Onde as consultas futuras vão morar

O método fica no repositório da tabela que a consulta lê:

| Regra | Tabela lida | Repositório |
|---|---|---|
| Contar vagas ocupadas (inscrições `APPROVED`) | `registrations` | `RegistrationRepository` |
| Barrar inscrição duplicada | `registrations` | `RegistrationRepository` |
| Recalcular classificação a partir dos jogos preenchidos | `matches` | `MatchRepository` |

Esses métodos serão escritos na implementação dos casos de uso correspondentes.

## 5. Planejamento da etapa 4

```text
Organizer ──► League ──► Edition ──┐
                                  ├──► Registration ──► Standing
Team (independente) ──────────────┘
                                  Edition + Team ──► Match
```

### Regras consolidadas

- Uma inscrição nasce `PENDING`.
- A aprovação ou rejeição cabe ao `Organizer` responsável pela liga da edição.
- O `seatLimit` é conferido na aprovação, contando somente inscrições `APPROVED`.
- A duplicidade é conferida na criação e considera qualquer status.
- Uma inscrição `REJECTED` bloqueia nova inscrição no mesmo par edição + time.
- A `Standing` nasce zerada quando a inscrição é aprovada.
- Na tabela `matches`, somente os placares aceitam `NULL`.
- A dedução é armazenada como valor positivo; os pontos efetivos são **pontos dos jogos − dedução**.

### 14 casos de uso

**Cadastros**

1. Cadastrar `Organizer`
2. Criar `League`
3. Criar `Edition`
4. Cadastrar `Team`

**Inscrições**

5. Criar `Registration`
6. Aprovar ou rejeitar `Registration`

**Competição**

7. Gerar calendário
8. Registrar placar
9. Corrigir placar
10. Atualizar classificação
11. Aplicar dedução de pontos

**Consultas**

12. Consultar classificação
13. Listar jogos
14. Listar inscrições

## 6. Cadastrar Organizer

### Entrada e saída

- Entrada: somente `name`.
- Saída: `id` e `name`.
- O `id` volta ao cliente porque é necessário para criar uma `League`.

### Validação do nome

`Organizer.validatedName` deve continuar sendo a barreira principal. Ela já rejeita `null` e texto em branco.
Hoje foi decidida a adição do limite de 255 caracteres:

1. conferir `null` ou branco;
2. conferir o tamanho máximo;
3. atribuir o nome somente depois das validações.

A validação precisa ser feita antes de `name.length()` para não gerar `NullPointerException`.

O limite aparecerá no Java e na migration. Os valores precisam ser mantidos iguais pelas duas camadas.

### Decisões em aberto

- Usar `record` ou `class` nos DTOs.
- Nome definitivo dos DTOs de entrada e saída.
- Nome da classe do caso de uso.
- Onde declarar a constante de 255 caracteres.
- Nomes definitivos das exceções.
- Configuração do dialeto SQL no IntelliJ.
- Transação da aprovação de inscrição.
- Condição exata para gerar o calendário.
- Como representar o organizador sem autenticação no MVP.

## 7. Próximo passo

No dia 14, implementar os passos do caso de uso de cadastrar `Organizer`: entrada, criação da entidade, gravação pelo
repositório e saída em DTO.
