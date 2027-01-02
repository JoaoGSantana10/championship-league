# Dia 34 (01/01/2027): planejamento da segurança

**Etapa 6 de 9 (Segurança: JWT e perfis).** Hoje foi só planejamento, sem código.

## 1. O problema

A API identifica quem faz a requisição por um header que o próprio cliente preenche:

- `X-Organizer-Id` nas ações do organizador;
- `teamId` em header na inscrição (`POST /editions/{editionId}/registrations`).

Nada impede alguém de enviar o id de outra pessoa. O header é só uma declaração, sem prova.

**Na inscrição**, alguém pode inscrever o time de outro em edições e ligas. Se essa inscrição for rejeitada, o time verdadeiro fica de fora daquela edição, porque rejeitado não volta.

**O id não é segredo.** As consultas públicas de jogos devolvem `homeTeamId` e `awayTeamId`. Um id identifica, mas não prova nada.

## 2. Autenticação e autorização

| Conceito | Pergunta | Erro |
|---|---|---|
| Autenticação | Quem é você? | 401 Unauthorized |
| Autorização | Você pode fazer isso? | 403 Forbidden |

A API já faz parte da autorização (403 para quem não é o organizador da edição), mas em cima de uma identidade que pode ser falsa.

## 3. Quem precisa de login

- O organizador, para gerenciar as suas edições.
- A pessoa responsável por um time, para agir em nome dele.
- As consultas continuam públicas, **exceto a de inscrições**.

## 4. Quando nasce o responsável pelo time

**Na criação do time.** Quem cria passa a ser o responsável.

Se fosse na inscrição: a Ana cria os "Tigres", o Bruno inscreve o time antes dela e vira o responsável. Definindo na criação, esse intervalo não existe.

Consequências:
- `POST /teams` passa a exigir login.
- Na inscrição, a API precisará conferir se o usuário logado é o responsável pelo time.

## 5. Por que um token

Um header como `X-User-Id` repetiria a falha, só com outro nome. A saída é: a pessoa faz login, a API confere e-mail e senha e **devolve um token**, que é enviado nas próximas requisições.

## 6. Como o JWT funciona

| Parte | Conteúdo |
|---|---|
| header | tipo do token e algoritmo |
| payload | dados, como o id do usuário e a expiração (`exp`) |
| signature | resultado de um cálculo sobre header e payload com a chave secreta |

No JWT assinado comum, qualquer um **lê** o payload. A assinatura não esconde os dados, ela impede que sejam alterados sem ser percebido. Por isso a senha nunca vai no payload.

**No login:** `signature = conta(header, payload, chave secreta)`

**Em cada requisição:**
1. A API pega o header e o payload recebidos.
2. Recalcula a assinatura com a chave secreta.
3. Compara com a **signature que veio no token**.
4. Confere se o token não expirou.

A API não guarda os tokens emitidos. Ela guarda a chave.

### Exemplo de brinquedo

Regra: `signature = id + chave`, com chave 7. Um JWT real usa um cálculo que não deixa descobrir a chave.

- Bruno tem id 20, então a signature dele é 27.
- Ele troca o id do payload para 10 (Ana) e mantém 27.
- A API calcula 10 + 7 = 17, compara com 27 e recusa (401).
- Para forjar, ele precisaria da chave secreta. Se ela vazar, qualquer um se passa por qualquer usuário.

## 7. Token roubado e expiração

Se o Bruno copiar o token inteiro da Ana, sem mudar nada, a assinatura bate e a API o trata como a Ana. A expiração limita por quanto tempo isso funciona.

Se ele mudar o `exp` para o ano que vem, o payload muda, a assinatura deixa de bater e o token é recusado.

**Decisão: o token expira em 2 horas**, com o valor em configuração.
- Muito longo (48h, 1 ano): o roubo dura demais.
- Muito curto (30 s): a pessoa teria que fazer login o tempo todo.
- *Refresh token* fica fora da primeira versão.

## 8. Modelagem do usuário

E-mail e senha ficam em uma entidade separada (`User`). Colocá-los em `Organizer` e `Team` duplicaria os dados, e a mesma pessoa pode ter os dois papéis.

| Relação | Cardinalidade | Leitura |
|---|---|---|
| User e Organizer | 1 para 1 | um usuário tem um perfil de organizador, e o perfil é de um usuário |
| User e Team | 1 para N | um usuário pode ter vários times, e cada time tem um responsável |

Uma organização com vários administradores fica fora da primeira versão.

## 9. Em aberto

1. Onde fica a chave estrangeira em User e Team? Por quê?
2. Onde fica em User e Organizer, e o que o banco precisa garantir para ser 1 para 1?
3. Quais perfis existirão e quem pode chamar `POST /organizers` e `POST /leagues`?
4. Como a senha será guardada?
5. Confirmar os commits dos casos 9, 11 e 12 a 14.
