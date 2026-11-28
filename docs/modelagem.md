# Modelagem — championship-league

> Documento vivo. Registra as entidades, as regras de negócio e as decisões de design do projeto, com o motivo de cada uma.
> Última atualização: 28/11/2026 (dia 1)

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

## 2. Entidades

| Entidade | Situação |
|---|---|
| Jogo | Modelada (seção 3) |
| Campeonato | A modelar |
| Time | A modelar |
| Organizador | A modelar |
| Classificação | A decidir: guardada ou calculada |

**Calendário não é entidade.** Rodada e data são características do `Jogo`, então o calendário é só uma visão: os jogos de um campeonato ordenados por rodada. "Gerar o calendário" é um comportamento do Service, que cria vários jogos de uma vez.

## 3. Entidade Jogo

| Campo | Tipo | Observações |
|---|---|---|
| `id` | `UUID` | `@Id` com `@GeneratedValue(strategy = GenerationType.UUID)` |
| `timeMandante` | `Time` | `@ManyToOne`, `@JoinColumn(name = "mandante_id", nullable = false)` |
| `timeVisitante` | `Time` | `@ManyToOne`, `@JoinColumn(name = "visitante_id", nullable = false)` |
| `rodada` | `int` | Deve ser maior ou igual a 1 (validado no Service) |
| `data` | `LocalDateTime` | `@Column(nullable = false)`; guarda dia e horário |
| `placarMandante` | `Integer` | `null` = jogo ainda não disputado |
| `placarVisitante` | `Integer` | `null` = jogo ainda não disputado |
| `campeonato` | `Campeonato` | `@ManyToOne`, `@JoinColumn(name = "campeonato_id", nullable = false)` |

Tabela: `jogos`.

### Relacionamentos

- Muitos jogos para um time mandante (`@ManyToOne`).
- Muitos jogos para um time visitante (`@ManyToOne`).
- Muitos jogos para um campeonato (`@ManyToOne`).
- Guardar a lista de jogos dentro de `Time` e `Campeonato` (`@OneToMany`) é opcional no MVP. Os jogos de um time ou de um campeonato podem ser buscados no banco.

## 4. Regras de negócio

Todas ficam na camada de **Service**, que é o ponto que todos os caminhos atravessam (Controller, jobs, testes). Validar só no Controller deixaria passar qualquer caminho que não use o Controller.

- Mandante e visitante devem ser times diferentes. Vale em dois momentos: ao criar um jogo e ao gerar o calendário.
- A rodada deve ser maior ou igual a 1.
- O placar é registrado de uma vez, com os dois valores juntos, em um método único como `registrarResultado(jogo, placarMandante, placarVisitante)`. Assim o jogo nunca fica com só um placar preenchido.

## 5. Decisões de design e motivos

### Resultado dentro do Jogo, sem entidade separada
Todo jogo tem no máximo um resultado, que nasce e morre junto com ele (mesmo ciclo de vida, relação 1 para 1). Entidade separada não daria nada a mais. A prorrogação só atualiza o placar. Os pênaltis só existem em mata-mata, que está fora do MVP, e podem entrar depois como dois atributos opcionais no `Jogo`.

### Placar com `Integer` e `null`
`Integer` aceita `null` e `int` não. `null` significa "ainda não existe placar", o que é diferente de 0x0 ("terminou sem gols"). O `null` aqui serve para o dado ser honesto.

### Dois campos numéricos para o placar, e não texto
Texto como `"2x1"` exigiria cortar a string e tratar formatos diferentes (`"2 x 1"`, `"2-1"`), o que é frágil. Com dois números, o código só compara um com o outro para saber quem venceu, e a classificação consegue somar gols sem conversão.

### Mandante e visitante em campos separados
O jogo sempre tem um time em casa e um fora. Dois campos deixam claro o papel de cada um e evitam ambiguidade sobre de quem é cada placar.

### Referências a `Time` e `Campeonato`, e não texto
Texto cria identidades frágeis: `"Cruzeiro"` e `"cruzeiro"` seriam times diferentes, dois campeonatos com o mesmo nome se confundiriam, e uma mudança de nome exigiria corrigir todos os jogos. Com `@ManyToOne` o jogo aponta para o time ou campeonato específico.

### `LocalDateTime` para a data
Texto é ordenado letra por letra: `"05/01/2027"` apareceria antes de `"28/11/2026"`. `LocalDateTime` ordena corretamente e guarda o horário, que o jogo precisa ter.

### `UUID` como identificador
O identificador não vem de dados de negócio (como mandante + visitante + data), porque esses dados podem mudar, por exemplo se o jogo for adiado. Um identificador sem significado nunca precisa mudar. `UUID` foi escolhido por já ser o padrão usado em outros projetos e por não ser previsível na URL, ao contrário de um `Long` sequencial. Custo: ocupa mais espaço e é menos legível na depuração.

### Nome das colunas de relacionamento
`@JoinColumn` com nomes `mandante_id`, `visitante_id` e `campeonato_id`. O sufixo `_id` indica que a coluna guarda a referência (a identificação) do time ou campeonato, e não o nome.

### `rodada` como `int`, validada no Service
Um `int` nunca é `null`, então uma rodada esquecida viraria 0. A validação "maior ou igual a 1" no Service pega o esquecimento e também valores negativos. Limitação: protege só os caminhos que passam pelo Service. Uma restrição `CHECK` no banco pode entrar depois como segunda camada.

### Estádio adiado para a v2
Como texto, o estádio traria de volta os problemas de nome e exigiria corrigir os jogos já gravados quando virasse entidade. Como entidade, seria melhor a longo prazo (o nome muda em um lugar só), mas custa mais uma tabela e um cadastro agora. Como nenhuma função do MVP depende dele, o `Jogo` não terá campo de estádio por enquanto. Na v2, bastará adicionar uma referência ao `Jogo` com uma migration.

## 6. Pendências

- Modelar `Campeonato` (atributos, situação, formato com ida e volta), `Time` e `Organizador`.
- Decidir se a `Classificação` é guardada ou calculada a partir dos resultados.
- Definir como o time se inscreve em um campeonato e se o mesmo time pode participar de vários.
- Anotações restantes da classe `Jogo` (por exemplo `@Entity`, `@Table`, construtor e getters/setters) ficam para a hora de escrever o código.
