# Modelagem — Dia 4 (01/12/2026)

> Etapa 1 do projeto: **Planejamento** (requisitos, regras e modelo de dados).
>
> Neste dia: fechamos o **Organizador**, ajustamos a ligação com a **Edição** e fizemos a **revisão completa** do modelo.

## 1. O que foi decidido hoje

### 1.1 Organizador

- Campos: `id` (UUID) e `nome`.
- O nome pode se repetir (duas pessoas com o mesmo nome), então quem identifica o organizador é o **id**.
- Regra: o organizador só aprova ou recusa inscrições da **edição pela qual é responsável**.
- A comparação "é o mesmo organizador?" deve ser feita pelo **id** (e não pelo nome nem pela instância do objeto).

### 1.2 Ligação Organizador ↔ Edição (mudança em relação ao dia 2)

- **Organizador 1 para N Edição**: um organizador pode ser responsável por várias edições; cada edição tem **um** organizador.
- A chave estrangeira fica na **Edição** (`organizador_id`).
- A ligação antiga **Campeonato → Organizador foi removida**. Motivos:
  - Quem aprova inscrição é o organizador da **edição**, não o do campeonato.
  - Manter as duas ligações criaria dois organizadores para a mesma coisa, com risco de contradição (ex.: o campeonato aponta para a Maria, mas a edição 2027 é do João).
  - Listar os campeonatos de um organizador passa a ser possível pelo caminho Organizador → Edições → Campeonatos.

### 1.3 Reafirmações da revisão

- A unicidade da **Classificação por Inscrição** precisa ser garantida **também no banco**, não só no Service. Cenário que justifica: duas requisições simultâneas aprovando a mesma inscrição passariam pela verificação do Service ao mesmo tempo e criariam duas classificações.
- Os **pontos efetivos** (pontos dos jogos − dedução) não são guardados: são calculados na hora, no mesmo grupo do saldo de gols.
- O N para N entre **Time e Edição** é concretizado pela própria **Inscrição** (não existe ligação direta nem tabela de ligação extra).

## 2. Modelo completo (7 entidades)

### Campeonato

| Campo | Observação |
|---|---|
| `id` | UUID |
| `nome` | Igual em todas as edições |

Relação: **1 para N** com Edição.

### Edição

O que muda a cada edição do campeonato.

| Campo | Observação |
|---|---|
| `id` | UUID |
| `campeonato` | FK → Campeonato |
| `organizador` | FK → Organizador |
| início das inscrições | Data |
| fim das inscrições | Data |
| limite de vagas | Inteiro |

Regras:

- Vagas ocupadas **não são guardadas**: contam-se as inscrições **aprovadas** e compara-se com o limite (pendentes não contam).
- A fase do campeonato **não é guardada**, é deduzida (ver "Campeonato terminou" abaixo).

### Organizador

| Campo | Observação |
|---|---|
| `id` | UUID |
| `nome` | Pode se repetir |

Relação: **1 para N** com Edição.

### Time

| Campo | Observação |
|---|---|
| `id` | UUID |
| `nome` | |

Relações:

- **1 para N** com Inscrição.
- **1 para N** com Jogo como mandante e **1 para N** com Jogo como visitante (duas ligações, FK no Jogo).
- Time ↔ Edição (N para N) existe apenas por meio da Inscrição.

### Inscrição

| Campo | Observação |
|---|---|
| `id` | UUID |
| `time` | FK → Time |
| `edicao` | FK → Edição |
| `status` | enum `StatusInscricao` (`PENDENTE`, `APROVADO`, `RECUSADO`) |

Regras:

- O par **(time, edição) é único**: um time não pode ter mais de uma inscrição na mesma edição (pendente ou aprovada). Garantido no **Service** (mensagem clara) e no **banco** (última barreira).
- Time com inscrição **recusada** fica barrado **só naquela edição**; pode se inscrever na seguinte.
- Inscrição já aprovada ou recusada **não pode ser decidida de novo** (avisar).
- Só o **organizador da edição** aprova ou recusa.
- Ao aprovar, a **Classificação** do time nasce zerada, na mesma transação (`@Transactional`): salva tudo ou nada.

### Classificação

| Campo | Grupo |
|---|---|
| `id` | Identificação |
| `inscricao` | Escrito por alguém (FK → Inscrição, relação **1 para 1**, FK na Classificação) |
| punição de pontos | Escrito por alguém (ex.: -3), sobrevive ao recálculo |
| pontos (só dos jogos), vitórias, empates, derrotas, jogos, golsPro, golsSofridos | Guardados e **recalculados** a cada resultado a partir dos jogos |
| saldo de gols | **Calculado na hora** (golsPro − golsSofridos) |
| pontos efetivos | **Calculado na hora** (pontos dos jogos − dedução) |

Regras:

- Uma Inscrição tem no máximo **uma** Classificação; garantido no Service **e** no banco.
- Pontuação (regra de negócio, no Service): vitória 3, empate 1, derrota 0; jogos = vitórias + empates + derrotas.
- Ao registrar ou corrigir um resultado, o Service **refaz a conta** da Classificação dos dois times a partir dos jogos da edição com placar preenchido, sobrescrevendo só os valores vindos dos jogos (não mexe na punição nem na referência à Inscrição).
- **Ordem da tabela (MVP):** pontos efetivos → vitórias → saldo de gols → gols pró → ordem alfabética.

### Jogo

| Campo | Observação |
|---|---|
| `id` | UUID |
| `edicao` | FK → Edição (N para 1) |
| `timeMandante` | FK → Time (N para 1) |
| `timeVisitante` | FK → Time (N para 1) |
| `rodada` | `int` |
| `data` | `LocalDateTime` |
| `placarMandante` | `Integer` (`null` = não disputado) |
| `placarVisitante` | `Integer` (`null` = não disputado) |

Regras de validação (no **Service**):

- `rodada` maior ou igual a 1.
- Mandante e visitante **não podem ter o mesmo id** (compara-se o id, pois nomes podem se repetir).
- Os dois placares **juntos ou nenhum**: `null x null` (não disputado) e `2 x 1` (disputado) são válidos; `2 x null` e `null x 1` são inválidos. Um **único método** recebe os dois números.

Convenção do placar: mandante no lado esquerdo, visitante no direito.

- Para o time em questão, se ele é o mandante: gols pró = `placarMandante`, sofridos = `placarVisitante`; caso contrário, o contrário.
- Resultado: vitória se gols pró > sofridos, empate se iguais, derrota se menor.

## 3. Diagrama de relacionamentos

```mermaid
erDiagram
    CAMPEONATO ||--o{ EDICAO : "tem"
    ORGANIZADOR ||--o{ EDICAO : "é responsável por"
    EDICAO ||--o{ INSCRICAO : "recebe"
    TIME ||--o{ INSCRICAO : "faz"
    INSCRICAO ||--o| CLASSIFICACAO : "gera"
    EDICAO ||--o{ JOGO : "contém"
    TIME ||--o{ JOGO : "mandante"
    TIME ||--o{ JOGO : "visitante"
```

## 4. Regra "campeonato terminou" (deduzida, não guardada)

Uma edição terminou quando: passou a data de fim das inscrições, **nenhum** jogo tem placar `null`, todos os times têm o mesmo número de jogos disputados e a quantidade de jogos disputados é diferente de zero (evita "terminou" numa edição sem jogos gerados).

## 5. Fica para a etapa de implementação

- Nomes das classes de exceção e herança de `RuntimeException` (cada problema mapeia para um status HTTP: não encontrado 404, sem permissão 403, conflito com o estado atual 409; tratamento com `@ExceptionHandler`).
- `equals` e `hashCode` do Organizador (baseados no id).
- Anotações do JPA e restrições de unicidade no banco.

## 6. Fica para a segunda versão (fora do MVP)

- Estádio como entidade própria.
- Critérios de desempate: confronto direto, cartões vermelhos e amarelos, sorteio.
- Mata-mata e fase de grupos.

## 7. Próxima etapa

**Etapa 2 — Criar o projeto:** Spring Initializr, dependências e estrutura de pacotes.
