# Entidades, edição e relacionamentos

> Modelagem das entidades do campeonato e seus relacionamentos.
> Etapa: **modelagem** (sem código). Sessão: 30/11/2026 (dia 3).
> Os nomes definitivos dos atributos serão decididos na implementação. Aqui vale o significado de cada um.

## Visão geral dos relacionamentos

```text
Organizador 1 ──── N Campeonato 1 ──── N Edicao 1 ──── N Inscricao N ──── 1 Time
                                          │                  │
                                          │                  └── 1 ──── 1 Classificacao
                                          │
                                          └── 1 ──── N Jogo (mandante N──1 Time, visitante N──1 Time)
```

- Um **Organizador** pode ter vários **Campeonatos**; cada Campeonato tem um Organizador.
- Um **Campeonato** pode ter várias **Edicoes** (ex.: Brasileirão 2026, Brasileirão 2027).
- Cada **Edicao** tem suas próprias **Inscricoes**, **Jogos** e classificação.
- **Time** e **Edicao** têm relação N para N, resolvida pela entidade **Inscricao**, que tem informação própria: o status.
- Cada **Inscricao** aprovada tem exatamente uma **Classificacao** (1 para 1).
- Caminho do dono de uma inscrição: inscricao → edicao → campeonato → organizador.

Todas as entidades usam **UUID** como identificador.

## Organizador

**A modelar** (próxima sessão).

## Campeonato

O que **fica igual** em todas as edições.

| Campo | Tipo | Observação |
|---|---|---|
| id | UUID | |
| nome | texto | Igual em todas as edições |
| organizador | referência (N para 1) | |

## Edicao

O que **muda a cada edição**.

| Campo | Tipo | Observação |
|---|---|---|
| id | UUID | |
| campeonato | referência (N para 1) | |
| início das inscrições | data | |
| fim das inscrições | data | Sustenta a regra do prazo |
| limite de vagas | inteiro | As vagas ocupadas **não** são guardadas (ver regras) |

A fase da edição (inscrições abertas, em andamento, terminada) **não é guardada**: é deduzida (ver regras).

## Time

| Campo | Tipo |
|---|---|
| id | UUID |
| nome | texto |

O Time não guarda estatísticas nem status: ele existe em várias edições, então esses dados moram na Inscricao, no Jogo e na Classificacao.

## Inscricao

| Campo | Tipo | Observação |
|---|---|---|
| id | UUID | |
| time | referência (N para 1) | |
| edicao | referência (N para 1) | |
| status | enum `StatusInscricao` | `PENDENTE`, `APROVADO`, `RECUSADO` |

**Restrição:** só pode existir **uma** Inscricao por par (time, edicao), seja qual for o status.

## Jogo

| Campo | Tipo | Observação |
|---|---|---|
| id | UUID | |
| edicao | referência (N para 1, obrigatória) | |
| timeMandante | referência (N para 1, obrigatória) | |
| timeVisitante | referência (N para 1, obrigatória) | |
| rodada | inteiro | Validado no Service (maior ou igual a 1) |
| data | data e hora | Obrigatória |
| placarMandante | inteiro (pode ser nulo) | Nulo = jogo não disputado |
| placarVisitante | inteiro (pode ser nulo) | Nulo = jogo não disputado |

Convenção do placar: o **mandante fica sempre com o lado esquerdo** e o visitante com o lado direito.
Tabela: `jogos`.

## Classificacao

Uma linha por inscrição aprovada, que **nasce zerada** no momento da aprovação.

| Campo | Tipo | Grupo |
|---|---|---|
| inscricao | referência (1 para 1, **única**) | Escrito por alguém |
| dedução de pontos | inteiro positivo (ex.: 3) | Escrito por alguém |
| pontos | inteiro | Recalculado a partir dos jogos (**só** os pontos dos jogos) |
| vitorias | inteiro | Recalculado |
| empates | inteiro | Recalculado |
| derrotas | inteiro | Recalculado |
| jogos | inteiro | Recalculado (vitórias + empates + derrotas) |
| golsPro | inteiro | Recalculado |
| golsSofridos | inteiro | Recalculado |
| saldo de gols | — | **Não é guardado**: calculado na hora (gols pró menos gols sofridos) |

**Total de pontos** exibido na tabela = pontos dos jogos − dedução.

## Fora do MVP (segunda versão)

- Estádio (provavelmente entidade própria)
- Cartões (vermelhos e amarelos) como critério de desempate
- Confronto direto como critério de desempate
- Sorteio como critério de desempate
