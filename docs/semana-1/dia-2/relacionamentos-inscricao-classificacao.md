# Relacionamentos, inscrição e classificação

> Registro dos avanços na modelagem do domínio, das regras de inscrição e dos critérios da classificação.
> Sessão: 29/11/2026 (dia 2)

## 1. Escopo atualizado

### Fora do MVP (versões futuras)

- Mata-mata e fase de grupos (e, com eles, a disputa de pênaltis)
- Estádio como entidade própria
- Cartões vermelhos e amarelos como critério de desempate
- Confronto direto como critério de desempate
- Sorteio como critério de desempate

## 2. Entidades e relacionamentos

| Entidade | Situação |
|---|---|
| Jogo | Modelada em [Jogo e regras do MVP](../dia-1/jogo-e-regras-do-mvp.md) |
| Inscrição | Relacionamentos, status e regras modelados; campos restantes a definir |
| Classificação | Modelada (seção 4) |
| Campeonato | Relacionamentos definidos; atributos a modelar |
| Time | A modelar |
| Organizador | A modelar |

Calendário não é entidade. Rodada e data são características do Jogo, então o calendário é só uma visão: os jogos de um campeonato ordenados por rodada. "Gerar o calendário" é um comportamento do Service, que cria vários jogos de uma vez.

### Diagrama

```mermaid
erDiagram
    ORGANIZADOR ||--o{ CAMPEONATO : organiza
    CAMPEONATO ||--o{ INSCRICAO : recebe
    TIME ||--o{ INSCRICAO : faz
    INSCRICAO ||--o| CLASSIFICACAO : "gera, quando aprovada"
    CAMPEONATO ||--o{ JOGO : tem
    TIME ||--o{ JOGO : "joga (mandante ou visitante)"
```

| Relação | Cardinalidade | Observação |
|---|---|---|
| Campeonato → Organizador | N para 1 | Um campeonato tem um organizador; um organizador pode ter vários campeonatos |
| Campeonato ↔ Time | N para N | Resolvida pela entidade Inscrição, porque a ligação tem dado próprio (status) |
| Inscrição → Classificação | 1 para 1 | A classificação só existe se a inscrição for aprovada |
| Jogo → Time | N para 1 (duas vezes) | Um campo para o mandante e outro para o visitante |
| Jogo → Campeonato | N para 1 | |

## 3. Entidade Inscrição

A inscrição liga um time a um campeonato e guarda o status do pedido.

| Campo | Tipo | Observações |
|---|---|---|
| `id` | `UUID` | Mesmo padrão das outras entidades |
| `campeonato` | `Campeonato` | Para qual campeonato o time quer entrar |
| `time` | `Time` | Qual time está pedindo |
| `status` | enum `StatusInscricao` | Pendente, aprovado ou recusado |

Outros campos (por exemplo, data do pedido) ainda não foram decididos.

## 4. Entidade Classificação

Cada time aprovado tem **uma linha** de classificação, criada **zerada** no momento da aprovação da inscrição. A linha aponta para a Inscrição, que já carrega campeonato e time.

| Grupo | Campos |
|---|---|
| Guardados e escritos por alguém | Referência à Inscrição; punição de pontos (valor próprio, por exemplo −3) |
| Guardados e recalculados a cada resultado | `pontos` (só os que vêm dos jogos), `vitorias`, `empates`, `derrotas`, `jogos`, `golsPro`, `golsSofridos` |
| Calculados na hora, sem guardar | `saldo` (gols pró − gols sofridos) e o total de pontos efetivos (pontos dos jogos − dedução) |

### Pontuação

| Resultado | Pontos |
|---|---|
| Vitória | 3 |
| Empate | 1 |
| Derrota | 0 |

### Ordem da tabela

1. Pontos totais (pontos dos jogos − dedução)
2. Maior número de vitórias
3. Maior saldo de gols
4. Maior número de gols pró
5. Ordem alfabética do nome do time (critério final, para a tabela ser sempre estável)

## 5. Regras de negócio

As regras de negócio ficam na camada de Service, para serem aplicadas independentemente do caminho que aciona a operação (Controller, jobs ou testes).

### Inscrição

1. Um time com inscrição **recusada** fica barrado: não pode se inscrever de novo no mesmo campeonato.
2. Uma inscrição já aprovada ou recusada **não pode ser decidida de novo**; o sistema avisa.
3. O organizador só pode aprovar inscrições do **campeonato ao qual está associado**.
4. Criar a inscrição (o time pede) e aprovar a inscrição (o organizador decide) são operações separadas.
5. Aprovar a inscrição e criar a linha de classificação acontecem juntas: ou as duas gravações são feitas, ou nenhuma.

### Classificação

1. A regra de pontuação (3, 1 e 0) é regra de negócio e fica no Service.
2. A cada resultado registrado ou corrigido, a linha dos times envolvidos é **recalculada a partir dos jogos**.

## 6. Decisões de design e motivos

### Campeonato → Organizador como N para 1

Um campeonato tem um único organizador, mas um organizador pode ter vários campeonatos. Em banco, isso vira uma coluna no campeonato apontando para o organizador.

### Campeonato e Time: N para N resolvido com a entidade Inscrição

Vários times podem estar em vários campeonatos. Uma tabela de ligação simples não bastaria, porque a ligação tem dado próprio: o status do pedido. Quando a ligação carrega dados, ela vira entidade. Custo: mais uma tabela e mais uma entidade para manter.

### Inscrição e Classificação como entidades separadas

Se fossem uma só, um time recusado teria uma linha de classificação zerada, o que não faz sentido. Os dois têm ciclos de vida diferentes: a inscrição existe desde o pedido, e a classificação só passa a existir quando o time é aceito.

### Classificação aponta para a Inscrição

A inscrição já carrega campeonato e time. Se a classificação também guardasse o campeonato, a mesma informação ficaria em dois lugares, e eles poderiam divergir. Para descobrir o campeonato de uma classificação, basta seguir o caminho: classificação → inscrição → campeonato.

### Classificação como tabela, com linha zerada na aprovação

Com a linha criada na aprovação, o time já aparece na tabela com tudo zerado, antes de jogar. Alternativa descartada: montar a classificação só como consulta, a partir dos jogos. Ela exigiria outra fonte para a lista de times e não teria onde guardar a punição.

### Os jogos são a fonte da verdade, e a linha é recalculada

Ao corrigir um resultado (por exemplo, de 3 x 1 para 1 x 1), mudam pontos, vitórias, empates, derrotas e gols dos dois times. Ajustar só a diferença exige desfazer exatamente o que o resultado antigo somou, e um erro pela metade fica na tabela. Refazer a conta a partir dos jogos se corrige sozinho: se algo falhar uma vez, o próximo recálculo repõe tudo. Custo: o sistema refaz a soma de algumas dezenas de jogos por time a cada resultado, o que é pouco trabalho para o computador.

### Saldo de gols calculado, e não guardado

O saldo é gols pró menos gols sofridos. Guardado, ele poderia ficar errado se alguém atualizasse os gols e esquecesse o saldo. Calculado, ele é sempre coerente com os gols.

### Pontos dos jogos guardados

Ordenar a tabela é mais simples com um campo que já existe do que com um valor calculado para cada time. O risco de ficar desatualizado diminui porque a regra de pontuação fica concentrada num lugar só (o Service) e o recálculo refaz tudo a cada resultado.

### Punição de pontos como valor separado

Se só o total de pontos fosse guardado, o recálculo a partir dos jogos apagaria a punição, porque ela não vem de nenhuma partida. Guardando a dedução como um valor positivo separado (por exemplo, 3), o recálculo refaz só a parte dos jogos, e os pontos efetivos são "pontos dos jogos − dedução". Cancelar a dedução é zerar esse valor.

### Critérios de desempate e cortes do MVP

A ordem é pontos totais, vitórias, saldo, gols pró e ordem alfabética. Ficaram de fora:

- **Cartões:** exigiriam registrar cartões em cada jogo, e o Jogo não tem esses dados.
- **Confronto direto:** compara só os jogos entre os times empatados, o que complica a consulta quando há três ou mais times empatados.
- **Sorteio:** o resultado precisaria ser guardado, senão a tabela mudaria a cada consulta, e alguém teria de decidir quando sortear.

A ordem alfabética existe para a tabela ser sempre igual quando alguém a abre.

## 7. Pendências ao final do dia 2

- Modelar os campos de Campeonato (atributos, situação, formato com ida e volta), Time, Organizador e Inscrição.
- Decidir se o nome do time pode se repetir, e se a regra vale no sistema todo ou só dentro de um campeonato (o desempate alfabético depende disso).
- Decidir se a punição de pontos entra no MVP e quem a registra.
- Anotações restantes das classes (por exemplo `@Entity`, `@Table`, construtor e getters/setters) ficam para a hora de escrever o código.
