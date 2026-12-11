# Regras de inscrição, edição e classificação

> Regras de negócio definidas durante a etapa de modelagem (sem código).
> Sessão: 30/11/2026 (dia 3).
> Todas as regras abaixo ficam na camada **Service**, com a barreira final no banco quando indicado.

## 1. Inscrições

- Uma Inscricao nasce com status **PENDENTE**.
- Um time só pode ter **uma** Inscricao por Edicao, seja qual for o status. Isso vale para a recusa também: um time com inscrição recusada não pode se inscrever de novo **na mesma edição**, mas pode se inscrever na edição seguinte.
- Garantia em duas camadas:
  - **Service:** verifica antes de gravar e devolve uma mensagem clara.
  - **Banco:** restrição de unicidade sobre (time, edição), para o caso de duas requisições simultâneas passarem juntas pelo Service.
- As inscrições só são aceitas dentro do período da edição e enquanto houver vagas (ver seção 2).

## 2. Vagas e fechamento das inscrições

- As inscrições de uma edição fecham por **prazo** (passou a data de fim) ou por **vagas preenchidas**.
- Só inscrições **APROVADAS** ocupam vaga (as pendentes podem ou não ser aprovadas).
- As vagas ocupadas **não são guardadas** na Edicao: o sistema conta as inscrições aprovadas da edição e compara com o limite de vagas. Assim não existem duas fontes para a mesma informação, e não há risco de uma ficar desatualizada.

## 3. Aprovar inscrição

- Só o **organizador dono do campeonato** pode aprovar (caminho: inscricao → edicao → campeonato → organizador).
- Uma inscrição já aprovada ou recusada **não pode ser decidida de novo** (deve avisar).
- Ao aprovar: define o status como APROVADO, salva a Inscricao e **cria a Classificacao zerada** do time.
- As duas gravações acontecem na mesma transação: ou salva tudo ou nada (`@Transactional`).
- Fluxo: Controller → Service → Repository. Criar inscrição e aprovar inscrição são métodos separados no `InscricaoService`.

## 4. Erros (exceções → HTTP)

| Situação | Status |
|---|---|
| Não encontrado | 404 |
| Sem permissão | 403 |
| Conflito com o estado atual | 409 |

- As exceções herdam de `RuntimeException`.
- Um `@ExceptionHandler` transforma cada uma em resposta HTTP com mensagem clara para o front-end.
- Uma violação de unicidade do banco também vira **409**.

## 5. Fase da edição (deduzida, nunca guardada)

- **Inscrições abertas:** antes do fim do período de inscrição (e com vagas).
- **Terminou** quando **todas** estas condições são verdadeiras:
  1. a data de fim das inscrições já passou;
  2. nenhum Jogo da edição tem placar nulo;
  3. todos os times jogaram o mesmo número de rodadas;
  4. o número de jogos disputados é **diferente de zero**.
- A condição 4 existe para uma edição recém-criada, sem Jogos gerados, não ser confundida com uma edição terminada (sem nenhum Jogo, "nenhum placar nulo" seria verdade).
- A última rodada é a maior `rodada` entre os Jogos da edição; o Campeonato não guarda número de rodadas.

## 6. Jogos

- Placar de mandante e visitante: **os dois preenchidos ou os dois nulos**. A regra fica num único método do Service que recebe os dois números.
- Placar nulo = jogo não disputado.
- Mandante e visitante têm de ser **times diferentes**.
- `rodada` deve ser maior ou igual a 1.

## 7. Recálculo da Classificacao

A cada resultado lançado ou corrigido, refazer a conta a partir dos jogos do time, em vez de ajustar só a diferença. O trabalho é do computador e o resultado final não depende de quantas correções já aconteceram.

Para cada um dos **dois times** do Jogo:

1. Buscar os Jogos da **edição** em que o time aparece (como mandante **ou** visitante) e com **placar preenchido**.
2. Para cada Jogo, descobrir o lado comparando o **id do time** com o id do `timeMandante`. Se for igual, é o mandante. Se não, é o visitante (o Jogo já foi filtrado para conter o time).
3. Definir os gols:
   - time mandante: gols pró = `placarMandante`, sofridos = `placarVisitante`;
   - time visitante: gols pró = `placarVisitante`, sofridos = `placarMandante`.
4. Contar o resultado, igual para os dois lados: **vitória** se pró > sofridos, **empate** se pró = sofridos, **derrota** se pró < sofridos.
5. Calcular os pontos dos jogos: vitória = 3, empate = 1, derrota = 0.
6. **Sobrescrever** na Classificacao: pontos, vitórias, empates, derrotas, jogos, golsPro e golsSofridos.
7. **Nunca mexer** na punição de pontos nem na referência à Inscricao.

Por que a punição fica de fora do recálculo: ela vem de uma decisão do organizador, não de um jogo. Se fosse sobrescrita pela conta dos jogos, **sumiria**; se fosse somada de novo a cada recálculo, **se repetiria**. Guardada à parte, ela vale uma vez só.

## 8. Ordem da tabela de classificação (MVP)

1. Pontos totais (pontos dos jogos − dedução)
2. Vitórias
3. Saldo de gols (gols pró menos gols sofridos)
4. Gols pró
5. Ordem alfabética
