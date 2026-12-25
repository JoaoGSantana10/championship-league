# Dia 27 (24/12/2026): exceções de domínio e início da etapa 5

A sessão começou em 24/12 e terminou na madrugada de 25/12.

## 1. Objetivo do dia

Os casos de uso 1 a 14 estavam fechados. Começamos a expor o sistema pela API (`infrastructure/http`) e, antes dos controllers, organizamos as exceções para que o futuro handler devolva o status correto. Ainda não há controller nem handler, portanto nenhum status HTTP mudou na prática.

## 2. Desenho do primeiro endpoint

Criar um organizador:

| Item | Decisão | Motivo |
|---|---|---|
| Método e caminho | `POST /organizers` | cria um recurso na coleção `organizers` |
| Corpo | só `name` | o `id` é gerado pela aplicação |
| Sucesso | `201 Created` com `id` e `name` | o cliente ainda não conhece o `id` |
| Nome em branco | `400 Bad Request` | dado de entrada inválido |

## 3. O problema da IllegalArgumentException

As entidades lançavam `IllegalArgumentException`, que é do Java. Havia duas saídas ruins:

- O handler capturar essa exceção como 400: um bug seu, ou de uma biblioteca, seria devolvido como erro do cliente.
- A entidade lançar `BadRequestException`: o `domain` passaria a depender de `application`, o que a arquitetura não permite.

A solução foi criar exceções do próprio domínio, em `domain/exception`:

```java
public class InvalidDataException extends RuntimeException {
    public InvalidDataException(String message) {
        super(message);
    }
}
```

A `InvalidStateException` segue o mesmo modelo.

Por que `extends RuntimeException`: um handler de `InvalidDataException` não captura uma `IllegalArgumentException` comum. Além disso, nenhum `catch (IllegalArgumentException e)` mistura validação com bug.

## 4. Como classificar um erro

Pergunta: qual é o primeiro lugar que recusa o valor ruim, e o cliente consegue chegar até ele?

| Grupo | Significado | Exceção | Status esperado |
|---|---|---|---|
| Dado | o valor enviado é inválido | `InvalidDataException` | 400 |
| Estado | a ação não cabe na situação atual | `InvalidStateException` ou `ConflictException` | 409 |
| Bug | só acontece se o código errar | exceção do Java | 500 |

## 5. O que foi alterado

- `Organizer`, `League`, `Team`: validações de nome (vazio e tamanho máximo) usam `InvalidDataException`.
- `Edition`: `seatLimit` usa `InvalidDataException`.
- `Edition`, datas: classificadas como dado. **Conferir se os dois `throw` foram trocados.**
- `Registration.ensurePending()`: `IllegalStateException` virou `InvalidStateException`. Vale para `approve()` e `reject()`.
- `EditionService.registerEdition`: verificação de `organizerId` e `leagueId` nulos, com `BadRequestException`, antes dos `findById`.
- `RegistrationService.registerTeamInEdition`: verificação de `editionId` e `teamId` nulos.

Sem essas verificações, `findById(null)` estoura dentro do Spring Data e o cliente receberia 500 por um erro dele.

## 6. O que continua igual, por ser bug

- `Edition`: `organizer` e `league` nulos.
- `Registration`: `edition` e `team` nulos.
- `Standing`: inscrição nula ou não aprovada (o `approve()` roda antes de `new Standing(...)`).
- `Standing`, linha 140: o service já recusa zero e negativo. Confirmar que é a única chamada.

## 7. Termos

- **Endpoint:** combinação de método HTTP e caminho que a API atende.
- **Recurso:** aquilo que a API expõe, como um organizador.
- **Handler de exceção:** código que transforma uma exceção em resposta HTTP.
- **Exceção não verificada:** filha de `RuntimeException`; o compilador não obriga a tratar nem declarar.
- **Herança de exceções:** capturar o tipo pai captura as filhas; capturar a filha não captura o pai.
- **400:** requisição com dado inválido. **403:** sem permissão. **404:** não encontrado. **409:** conflito com o estado atual. **500:** falha do servidor.

## 8. Ponto de partida

1. `Standing`, linha 78 (`cannot be negative`): achar o valor digitado pelo cliente que passa sem verificação no service.
2. `Match`: classificar as ocorrências e confirmar onde um placar `-1` é recusado primeiro.
3. Conferir verificação de id nulo nos outros services.
4. `CalendarService`: conferir a troca de `IllegalStateException` por `ConflictException`.
5. Compilar (`Ctrl+F9`), subir a aplicação e fazer o commit.
6. Depois: controllers e handlers, começando por `POST /organizers`.
