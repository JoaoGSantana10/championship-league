# Modelagem — championship-league

> Documento vivo. Registra as entidades, as regras de negócio e as decisões de design do projeto, com o motivo de cada uma.
>
> Última atualização: 29/11/2026 (dia 2)

## 1. Visão geral

Uma plataforma de liga onde organizadores criam campeonatos, times se inscrevem, gera o calendário, lança resultados e vê a classificação.

### Escopo do MVP

- Criar campeonato
- Inscrever times
- Gerar calendário de pontos corridos
- Lançar resultados
- Ver a classificação

### Fora do MVP (versões futuras)

- Mata-mata e fase de grupos (e, com eles, a disputa de pênaltis)
- Estádio como entidade própria
- Cartões vermelhos e amarelos como critério de desempate
- Confronto direto como critério de desempate
- Sorteio como critério de desempate

## 2. Entidades

| Entidade | Situação |
|---|---|
| Jogo | Modelada (seção 3) |
| Inscrição | Relacionamentos, status e regras modelados (seção 4); campos restantes a definir |
| Classificação | Modelada (seção 5) |
| Campeonato | Relacionamentos definidos; atributos a modelar |
| Time | A modelar |
| Organizador | A modelar |

Calendário não é entidade. Rodada e data são características do Jogo, então o calendário é só uma visão: os jogos de um campeonato ordenados por rodada. "Gerar o calendário" é um comportamento do Service, que cria vários jogos de uma vez.

### Relacionamentos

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

## 3. Entidade Jogo

| Campo | Tipo | Observações |
|---|---|---|
| id | UUID | `@Id` com `@GeneratedValue(strategy = GenerationType.UUID)` |
| timeMandante | Time | `@ManyToOne`, `@JoinColumn(name = "mandante_id", nullable = false)` |
| timeVisitante | Time | `@ManyToOne`, `@JoinColumn(name = "visitante_id", nullable = false)` |
| rodada | int | Deve ser maior ou igual a 1 (validado no Service) |
| data | LocalDateTime | `@Column(nullable = false)`; guarda dia e horário |
| placarMandante | Integer | null = jogo ainda não disputado |
| placarVisitante | Integer | null = jogo ainda não disputado |
| campeonato | Campeonato | `@ManyToOne`, `@JoinColumn(name = "campeonato_id", nullable = false)` |

Tabela: `jogos`.

### Relacionamentos

- Muitos jogos para um time mandante (`@ManyToOne`).
- Muitos jogos para um time visitante (`@ManyToOne`).
- Muitos jogos para um campeonato (`@ManyToOne`).
- Guardar a lista de jogos dentro de Time e Campeonato (`@OneToMany`) é opcional no MVP. Os jogos de um time ou de um campeonato podem ser buscados no banco.

## 4. Entidade Inscrição

A inscrição liga um time a um campeonato e guarda o status do pedido.

| Campo | Tipo | Observações |
|---|---|---|
| id | UUID | Mesmo padrão das outras entidades |
| campeonato | Campeonato | Para qual campeonato o time quer entrar |
| time | Time | Qual time está pedindo |
| status | enum `StatusInscricao` | Pendente, aprovado ou recusado |

Outros campos (por exemplo, data do pedido) ainda não foram decididos.

## 5. Entidade Classificação

Cada time aprovado tem **uma linha** de classificação, criada **zerada** no momento da aprovação da inscrição. A linha aponta para a Inscrição, que já carrega campeonato e time.

| Grupo | Campos |
|---|---|
| Guardados e escritos por alguém | Referência à Inscrição; punição de pontos (valor próprio, por exemplo −3) |
| Guardados e recalculados a cada resultado | `pontos` (só os que vêm dos jogos), `vitorias`, `empates`, `derrotas`, `jogos`, `golsPro`, `golsSofridos` |
| Calculados na hora, sem guardar | `saldo` (gols pró − gols sofridos) e o total de pontos (pontos dos jogos + punição) |

### Pontuação

| Resultado | Pontos |
|---|---|
| Vitória | 3 |
| Empate | 1 |
| Derrota | 0 |

### Ordem da tabela

1. Pontos totais (pontos dos jogos + punição)
2. Maior número de vitórias
3. Maior saldo de gols
4. Maior número de gols pró
5. Ordem alfabética do nome do time (critério final, para a tabela ser sempre estável)

## 6. Regras de negócio

Todas ficam na camada de Service, que é o ponto que todos os caminhos atravessam (Controller, jobs, testes). Validar só no Controller deixaria passar qualquer caminho que não use o Controller.

### Jogo

1. Mandante e visitante devem ser times diferentes. Vale em dois momentos: ao criar um jogo e ao gerar o calendário.
2. A rodada deve ser maior ou igual a 1.
3. O placar é registrado de uma vez, com os dois valores juntos, em um método único como `registrarResultado(jogo, placarMandante, placarVisitante)`. Assim o jogo nunca fica com só um placar preenchido.

### Inscrição

1. Um time com inscrição **recusada** fica barrado: não pode se inscrever de novo no mesmo campeonato.
2. Uma inscrição já aprovada ou recusada **não pode ser decidida de novo**; o sistema avisa.
3. O organizador só pode aprovar inscrições do **campeonato ao qual está associado**.
4. Criar a inscrição (o time pede) e aprovar a inscrição (o organizador decide) são operações separadas.
5. Aprovar a inscrição e criar a linha de classificação acontecem juntas: ou as duas gravações são feitas, ou nenhuma.

### Classificação

1. A regra de pontuação (3, 1 e 0) é regra de negócio e fica no Service.
2. A cada resultado registrado ou corrigido, a linha dos times envolvidos é **recalculada a partir dos jogos**.

## 7. Decisões de design e motivos

### Resultado dentro do Jogo, sem entidade separada

Todo jogo tem no máximo um resultado, que nasce e morre junto com ele (mesmo ciclo de vida, relação 1 para 1). Entidade separada não daria nada a mais. A prorrogação só atualiza o placar. Os pênaltis só existem em mata-mata, que está fora do MVP, e podem entrar depois como dois atributos opcionais no Jogo.

### Placar com Integer e null

`Integer` aceita null e `int` não. null significa "ainda não existe placar", o que é diferente de 0x0 ("terminou sem gols"). O null aqui serve para o dado ser honesto.

### Dois campos numéricos para o placar, e não texto

Texto como "2x1" exigiria cortar a string e tratar formatos diferentes ("2 x 2", "2-1"), o que é frágil. Com dois números, o código só compara um com o outro para saber quem venceu, e a classificação consegue somar gols sem conversão.

### Mandante e visitante em campos separados

O jogo sempre tem um time em casa e um fora. Dois campos deixam claro o papel de cada um e evitam ambiguidade sobre de quem é cada placar.

### Referências a Time e Campeonato, e não texto

Texto cria identidades frágeis: "Cruzeiro" e "cruzeiro" seriam times diferentes, dois campeonatos com o mesmo nome se confundiriam, e uma mudança de nome exigiria corrigir todos os jogos. Com `@ManyToOne` o jogo aponta para o time ou campeonato específico.

### LocalDateTime para a data

Texto é ordenado letra por letra: "05/01/2027" apareceria antes de "28/11/2026". `LocalDateTime` ordena corretamente e guarda o horário, que o jogo precisa ter.

### UUID como identificador

O identificador não vem de dados de negócio (como mandante + visitante + data), porque esses dados podem mudar, por exemplo se o jogo for adiado. Um identificador sem significado nunca precisa mudar. UUID foi escolhido por já ser o padrão usado em outros projetos e por não ser previsível na URL, ao contrário de um Long sequencial. Custo: ocupa mais espaço e é menos legível na depuração.

### Nome das colunas de relacionamento

`@JoinColumn` com nomes `mandante_id`, `visitante_id` e `campeonato_id`. O sufixo `_id` indica que a coluna guarda a referência (a identificação) do time ou campeonato, e não o nome.

### rodada como int, validada no Service

Um `int` nunca é null, então uma rodada esquecida viraria 0. A validação "maior ou igual a 1" no Service pega o esquecimento e também valores negativos. Limitação: protege só os caminhos que passam pelo Service. Uma restrição CHECK no banco pode entrar depois como segunda camada.

### Estádio adiado para a v2

Como texto, o estádio traria de volta os problemas de nome e exigiria corrigir os jogos já gravados quando virasse entidade. Como entidade, seria melhor a longo prazo (o nome muda em um lugar só), mas custa mais uma tabela e um cadastro agora. Como nenhuma função do MVP depende dele, o Jogo não terá campo de estádio por enquanto. Na v2, bastará adicionar uma referência ao Jogo com uma migration.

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

Se só o total de pontos fosse guardado, o recálculo a partir dos jogos apagaria a punição, porque ela não vem de nenhuma partida. Guardando a punição como valor próprio (por exemplo, −3), o recálculo refaz só a parte dos jogos, e o total é "pontos dos jogos + punição". Cancelar a punição é zerar esse valor.

### Critérios de desempate e cortes do MVP

A ordem é pontos totais, vitórias, saldo, gols pró e ordem alfabética. Ficaram de fora:

- **Cartões:** exigiriam registrar cartões em cada jogo, e o Jogo não tem esses dados.
- **Confronto direto:** compara só os jogos entre os times empatados, o que complica a consulta quando há três ou mais times empatados.
- **Sorteio:** o resultado precisaria ser guardado, senão a tabela mudaria a cada consulta, e alguém teria de decidir quando sortear.

A ordem alfabética existe para a tabela ser sempre igual quando alguém a abre.

## 8. Pendências

- Modelar os campos de Campeonato (atributos, situação, formato com ida e volta), Time, Organizador e Inscrição.
- Decidir se o nome do time pode se repetir, e se a regra vale no sistema todo ou só dentro de um campeonato (o desempate alfabético depende disso).
- Decidir se a punição de pontos entra no MVP e quem a registra.
- Anotações restantes das classes (por exemplo `@Entity`, `@Table`, construtor e getters/setters) ficam para a hora de escrever o código.
