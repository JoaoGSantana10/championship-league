# Decisões de modelagem da edição

> Registro das decisões tomadas durante a etapa de modelagem, com os motivos para lembrar por que o modelo ficou assim.
> Sessão: 30/11/2026 (dia 3). Etapa: **modelagem** (sem código).

## 1. A fase do campeonato é deduzida, não guardada

- **Decisão:** a edição não tem campo de status. "Terminou" é calculado a partir da data de fim das inscrições e dos Jogos.
- **Por quê:** um status guardado pode ficar desatualizado se alguém esquecer de atualizar. Foi o mesmo raciocínio do saldo de gols.
- **Cuidado descoberto no teste:** "nenhum placar nulo" é verdade também quando não existe Jogo nenhum, então a regra exige jogos disputados diferente de zero.

## 2. As vagas ocupadas são contadas, não guardadas

- **Decisão:** a Edicao guarda só o limite de vagas; o sistema conta as inscrições aprovadas.
- **Por quê:** guardar um contador ou lista no Campeonato criaria duas fontes para a mesma informação. Se uma ficasse desatualizada, o sistema aceitaria time a mais ou bloquearia um que ainda cabia.

## 3. Nova entidade Edicao (Campeonato 1 para N Edicao)

- **Decisão:** o que muda a cada ano (datas de inscrição e número de vagas) vai para a Edicao. O Campeonato fica só com o que é igual (o nome) e o Organizador.
- **Por quê:** limpar a tabela a cada nova edição apagaria o histórico (quem foi o campeão de 2026?). Com a Edicao, as edições convivem, cada uma com suas inscrições, jogos e classificação.
- **Descartado:** distinguir edições pelo nome do campeonato. O nome é igual todo ano e é texto livre.

## 4. Inscricao e Jogo apontam para a Edicao

- **Decisão:** deixam de apontar direto para o Campeonato.
- **Por quê:** a Edicao é quem diz de qual ano é a inscrição e em qual edição o jogo aconteceu.

## 5. Barreira de inscrição por edição

- **Decisão:** time recusado fica barrado só na edição em que foi recusado.
- **Por quê:** barrar para sempre seria injusto, porque cada edição é uma chance nova.
- **Generalização:** um time só pode ter **uma** Inscricao por edição (qualquer status). Duas inscrições do mesmo time contariam duas vezes nas vagas e criariam duas linhas de Classificacao.

## 6. Última barreira no banco (restrição de unicidade)

- **Decisão:** unicidade de (time, edição) na Inscricao e de inscrição na Classificacao (1 para 1).
- **Por quê:** a verificação do Service sozinha não impede duas requisições simultâneas, porque as duas veem "não existe" ao mesmo tempo. Só o banco enxerga as duas juntas. O Service continua útil para dar a mensagem clara.

## 7. Time enxuto: só id e nome

- **Decisão:** vitórias, derrotas, gols, saldo, calendário e status não ficam no Time.
- **Por quê:** o Time existe em várias edições. O status mora na Inscricao, o calendário é a busca dos Jogos em que ele aparece, e os números moram na Classificacao.

## 8. Recálculo da Classificacao: refazer a conta

- **Decisão:** a cada resultado lançado ou corrigido, o Service refaz a conta dos dois times a partir dos jogos (e não soma só a diferença).
- **Por quê:** numa correção (2 x 1 virando 1 x 1), uma soma deixaria a vitória antiga contada. Refazer a conta torna o resultado independente do histórico de correções.

## 9. Convenção do placar e regra de resultado

- **Decisão:** mandante = lado esquerdo do placar; visitante = lado direito. O lado do time só serve para escolher qual placar é pró e qual é sofrido; depois disso vitória, empate e derrota dependem só de pró x sofridos.
- **Por quê:** uma regra única vale para os dois lados e evita repetir a lógica.

## 10. Punição de pontos guardada à parte

- **Decisão:** a dedução é um valor positivo próprio da Classificacao (ex.: 3), fora do recálculo. Pontos efetivos = pontos dos jogos − dedução.
- **Por quê:** ela vem de uma decisão do organizador, não de um jogo. Dentro do recálculo, ela sumiria ou se repetiria.

## Pendências para o dia 4

- Modelar o **Organizador** (campos).
- Definir os nomes das exceções do `aprovarInscricao`.
- Decidir o `equals` do Organizador.
