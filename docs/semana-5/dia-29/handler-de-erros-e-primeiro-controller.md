# Dia 29 (27/12/2026): handler de erros e primeiro controller

Etapa 5 do championship-league.

## 1. Resumo do dia
1. Escolha do `ProblemDetail` como corpo de erro.
2. Criação do `GlobalExceptionHandler`.
3. Troca de `IllegalStateException` por `ConflictException` no `RegistrationService` e no `CalendarService`.
4. Criação do `OrganizerController` (`POST /organizers`).
5. Teste das requisições e correção do `instance`.

## 2. A decisão: ProblemDetail ou record próprio
- **Record próprio:** liberdade total nos nomes, mas o formato só existe na sua API.
- **ProblemDetail:** classe do Spring para o formato padronizado de erro HTTP (RFC 9457). Aceita campos extras.

Você escolheu o `ProblemDetail` por ser completo e permitir extensão.

| O que você queria | Onde ficou |
|---|---|
| status | `status` |
| message | `detail` |
| timestamp | campo extra, com `setProperty` |
| path | `instance` |

Os campos `type` e `title` têm valores padrão (no 400, o `title` veio "Bad Request").

## 3. Qual exceção vira qual status

| Exceção | Status | Significado |
|---|---|---|
| `BadRequestException`, `InvalidDataException` | 400 | o dado enviado é inválido |
| `NotAllowedException` | 403 | quem pediu não tem permissão |
| `ResourceNotFoundException` | 404 | o recurso não existe |
| `ConflictException`, `InvalidStateException` | 409 | o estado atual não permite a operação |
| `InternalServerErrorException`, `IllegalArgumentException` | 500 | falha do próprio sistema |

**Por que o 500 é diferente:** no 409 a mensagem ajuda o organizador a agir. No 500 o cliente não tem o que corrigir, e a mensagem interna poderia expor nomes de classes, tabelas e regras. O cliente recebe um texto genérico e a exceção original vai para o log.

## 4. O código do handler

```java
package com.github.joaogsantana10.championshipleague.infrastructure.http;

import com.github.joaogsantana10.championshipleague.application.exception.*;
import com.github.joaogsantana10.championshipleague.domain.exception.*;
import jakarta.servlet.http.HttpServletRequest;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.*;

import java.net.URI;
import java.time.Instant;

@RestControllerAdvice
public class GlobalExceptionHandler {

    private static final Logger logger = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    private ProblemDetail createProblemDetail(HttpStatus status, String detail, HttpServletRequest request) {
        ProblemDetail problemDetail = ProblemDetail.forStatusAndDetail(status, detail);
        problemDetail.setProperty("timestamp", Instant.now());
        problemDetail.setInstance(URI.create(request.getRequestURI()));
        return problemDetail;
    }

    @ExceptionHandler({BadRequestException.class, InvalidDataException.class})
    public ProblemDetail handleBadRequestExceptions(Exception exception, HttpServletRequest request) {
        return createProblemDetail(HttpStatus.BAD_REQUEST, exception.getMessage(), request);
    }

    @ExceptionHandler(NotAllowedException.class)
    public ProblemDetail handleNotAllowedException(NotAllowedException exception, HttpServletRequest request) {
        return createProblemDetail(HttpStatus.FORBIDDEN, exception.getMessage(), request);
    }

    @ExceptionHandler(ResourceNotFoundException.class)
    public ProblemDetail handleResourceNotFoundException(ResourceNotFoundException exception, HttpServletRequest request) {
        return createProblemDetail(HttpStatus.NOT_FOUND, exception.getMessage(), request);
    }

    @ExceptionHandler({ConflictException.class, InvalidStateException.class})
    public ProblemDetail handleConflictExceptions(Exception exception, HttpServletRequest request) {
        return createProblemDetail(HttpStatus.CONFLICT, exception.getMessage(), request);
    }

    @ExceptionHandler({InternalServerErrorException.class, IllegalArgumentException.class})
    public ProblemDetail handleInternalServerErrorExceptions(Exception exception, HttpServletRequest request) {
        logger.error("Internal Server Error", exception);
        return createProblemDetail(HttpStatus.INTERNAL_SERVER_ERROR, "An internal server error occurred.", request);
    }
}
```

### Termo por termo
- **`@RestControllerAdvice`:** a classe trata exceções de todos os controllers. O retorno vira o corpo da resposta.
- **`@ExceptionHandler`:** diz quais exceções o método trata. Aceita várias, entre chaves.
- **`Exception exception`:** tipo comum às classes do grupo, por isso um método atende duas.
- **`HttpServletRequest`:** a requisição atual, entregue pelo Spring como parâmetro.
- **`forStatusAndDetail`:** método estático que cria o `ProblemDetail` com status e detalhe.
- **`setProperty`:** acrescenta um campo que o formato não tem.
- **`Instant`:** um momento exato em UTC (o `Z` no fim do JSON). `LocalDateTime` não informa fuso.
- **`setInstance` e `URI.create`:** guardam o caminho que causou o erro. O método pede uma `URI`, não uma `String`.
- **`createProblemDetail`:** método privado que concentra o que é comum a todos os handlers.
- **`logger.error(..., exception)`:** passando a exceção como último argumento, o log mostra o stack trace (onde quebrou).

## 5. O controller

```java
@RestController
@RequestMapping("/organizers")
public class OrganizerController {

    private final OrganizerService organizerService;

    public OrganizerController(OrganizerService organizerService) {
        this.organizerService = organizerService;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public OrganizerResponse registerOrganizer(@RequestBody OrganizerRequest request) {
        return organizerService.registerOrganizer(request);
    }
}
```

O controller recebe, repassa e devolve. A validação do nome fica na entidade.

## 6. O caminho do erro com nome em branco

```
POST /organizers
  -> OrganizerController
  -> OrganizerService
  -> Organizer lança InvalidDataException
  <- sobe sem ser capturada
  -> handleBadRequestExceptions
  <- 400 com ProblemDetail
```

## 7. Testes feitos

```http
POST http://localhost:8080/organizers
Content-Type: application/json

{ "name": "João" }

###
POST http://localhost:8080/organizers
Content-Type: application/json

{ "name": "   " }
```

- Nome válido: **201**, com `id` e `name`.
- Nome em branco: **400**, com `title`, `status`, `detail` e `timestamp`.

## 8. Problemas do caminho e o que ensinam
- **`instance` ausente:** a orientação inicial era que o Spring preencheria sozinho, mas no teste ele não apareceu. Passou a ser preenchido no código.
- **`null` no lugar do `request`:** chamar `request.getRequestURI()` em `null` lança `NullPointerException`, e o erro tratado não seria montado. A solução foi receber o `HttpServletRequest` em cada handler.

## 9. Ponto de partida
- Confirmar o commit das mudanças de hoje.
- Desenhar o `POST /leagues` (corpo, resposta, status e erros), olhando o `LeagueService`. Sem código antes do desenho.
- Ainda não testados: respostas 403, 404, 409 e 500.
