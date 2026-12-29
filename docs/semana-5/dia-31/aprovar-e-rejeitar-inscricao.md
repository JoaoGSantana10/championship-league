# Dia 31 (29/12/2026): aprovar e rejeitar inscrição

Etapa 5, caso de uso 6: expor por HTTP a decisão do organizador sobre uma inscrição.

## 1. Desenho

```
PATCH /editions/{editionId}/registrations/{registrationId}
X-Organizer-Id: <UUID do organizador>

{ "status": "APPROVED" }
```

Resposta **200**:

```json
{ "id": "...", "editionId": "...", "teamId": "...", "status": "APPROVED" }
```

### Por que cada escolha

- **PATCH:** altera só uma parte (o status) de um recurso que já existe.
- **Um endpoint só:** o recurso é a inscrição; aprovar e rejeitar são dois valores novos do mesmo campo.
- **Status no corpo:** o path identifica o recurso; o corpo leva o valor novo.
- **Rota aninhada:** lê-se do "dono" para o que está dentro (edição, depois inscrição), como no `POST` de inscrição.
- **Header `X-Organizer-Id`:** diz quem age. É temporário, até a etapa 6 (JWT).
- **200 e não 201:** para o cliente nada foi criado. A `Standing` que nasce na aprovação é efeito interno.

## 2. Erros

| Status | Situação |
|---|---|
| 400 | header ausente ou inválido |
| 400 | JSON quebrado ou valor fora do enum (`"BANANA"`) |
| 400 | corpo `{}` (status nulo) |
| 400 | `status` igual a `PENDING` |
| 400 | ids nulos (proteção do service) |
| 403 | organizador não é o da edição |
| 404 | inscrição não existe |
| 404 | inscrição é de outra edição |
| 409 | inscrição já aprovada ou rejeitada |
| 409 | aprovar quando a edição já tem partidas |
| 409 | aprovar quando as vagas estão cheias |

**400 ou 409?** Se o pedido está errado não importa o que há no banco (`PENDING`), é 400. Se o pedido é válido, mas o estado atual não permite (aprovar uma rejeitada), é 409.

As regras de partidas e vagas valem só para **aprovar**. A rejeição não as verifica.

## 3. DTOs

| Record | Papel | Campos |
|---|---|---|
| `UpdateRegistrationStatusBody` | corpo HTTP | `status` |
| `HandleRegistrationRequest` | entrada do service | `registrationId`, `organizerId`, `editionId`, `status` |
| `RegistrationResponse` | resposta (reaproveitado) | `id`, `editionId`, `teamId`, `status` |

O `RegistrationResponse` foi reaproveitado porque a forma é igual e é improvável que divirja.

## 4. Service

### A checagem "a inscrição é desta edição?"

```java
if (!registration.getEdition().getId().equals(editionId)) {
    throw new ResourceNotFoundException("Registration does not belong to the specified edition.");
}
```

O caso que ela barra: o organizador é dono das edições A e B e manda o id de A com uma inscrição de B. O organizador confere, então sem esse `if` a inscrição de B seria alterada por uma URL que fala de A.

A primeira tentativa buscava a edição no `editionRepository`. Isso só responde "a edição existe?". A pergunta certa é "a inscrição **pertence** a ela?", e a própria `registration` já sabe a resposta. Uma edição inexistente também cai no `if`, porque os ids serão diferentes.

Ordem em `findRegistrationForOrganizer`: ids nulos (400), inscrição existe (404), é da edição (404), é o organizador (403).

### O método de entrada

```java
@Transactional
public RegistrationResponse changeStatus(HandleRegistrationRequest request) {
    if (request.status() == null) {
        throw new BadRequestException("Status cannot be null.");
    }
    return switch (request.status()) {
        case APPROVED -> approveRegistration(request);
        case REJECTED -> rejectRegistration(request);
        case PENDING -> throw new BadRequestException("Status must be APPROVED or REJECTED.");
    };
}
```

- **A decisão fica no service:** é uma regra sobre inscrição, não sobre HTTP. No controller, teria de ser repetida por qualquer outro chamador.
- **`null` antes do `switch`:** `switch` sobre `null` lança `NullPointerException`, que viraria 500.
- **Sem `default`:** se surgir um status novo e ele não for tratado, o código não compila.
- **`approveRegistration` e `rejectRegistration` privados:** há uma única porta de entrada.

Como `null` e `PENDING` são barrados antes de qualquer busca, esses pedidos dão 400 mesmo com um id inexistente.

Na aprovação, partidas e vagas são conferidas antes do `approve()`, que é quem verifica se ainda está `PENDING`. Assim, reaprovar numa edição cheia responde 409 com a mensagem de vagas.

### A transação

O Spring aplica `@Transactional` por um **proxy**, um intermediário na frente do service:

```
Controller -> proxy (abre a transação) -> RegistrationService
```

Uma chamada de um método para outro da mesma classe (**self-invocation**) não passa pelo proxy. Por isso a anotação fica em `changeStatus`.

A rejeição não chama `save`. Dentro da transação, o Hibernate percebe que a entidade mudou e grava no commit (**dirty checking**). Sem transação, a resposta poderia ser 200 com `REJECTED` e o banco continuar `PENDING`.

## 5. Controller

```java
@PatchMapping("{registrationId}")
public RegistrationResponse updateRegistrationStatus(@PathVariable UUID editionId,
                                                     @PathVariable UUID registrationId,
                                                     @RequestHeader("X-Organizer-Id") UUID organizerId,
                                                     @RequestBody UpdateRegistrationStatusBody body) {
    var request = new HandleRegistrationRequest(registrationId, organizerId, editionId, body.status());
    return registrationService.changeStatus(request);
}
```

**Bug corrigido:** havia `@PatchMapping` e `@RequestMapping("{registrationId}")` no mesmo método. O Spring usa só a primeira anotação e avisa no log, então o `{registrationId}` era ignorado. A solução é passar o caminho ao próprio `@PatchMapping`.

**Cuidado:** três parâmetros do record são `UUID`. Trocar a ordem compila e dá erro só na execução.

## 6. Casos de teste

Requisições no formato `.http` (HTTP Client do IntelliJ). Troque os valores entre `{{ }}` pelos ids do seu banco e ajuste a porta se não for a 8080. Cada caso parte de uma inscrição `PENDING`, salvo indicação.

### 6.1 Aprovar inscrição pendente

Esperado: 200; `APPROVED` no banco e linha zerada em `standings`

```http
PATCH http://localhost:8080/editions/{{editionId}}/registrations/{{registrationId}}
Content-Type: application/json
X-Organizer-Id: {{organizerId}}

{ "status": "APPROVED" }
```

### 6.2 Rejeitar inscrição pendente

Esperado: 200; `REJECTED` no banco e sem linha em `standings`

```http
PATCH http://localhost:8080/editions/{{editionId}}/registrations/{{registrationId}}
Content-Type: application/json
X-Organizer-Id: {{organizerId}}

{ "status": "REJECTED" }
```

### 6.3 Aprovar uma já aprovada

Esperado: 409

```http
PATCH http://localhost:8080/editions/{{editionId}}/registrations/{{registrationId}}
Content-Type: application/json
X-Organizer-Id: {{organizerId}}

{ "status": "APPROVED" }
```

### 6.4 Status `PENDING`

Esperado: 400

```http
PATCH http://localhost:8080/editions/{{editionId}}/registrations/{{registrationId}}
Content-Type: application/json
X-Organizer-Id: {{organizerId}}

{ "status": "PENDING" }
```

### 6.5 Status fora do enum

Esperado: 400

```http
PATCH http://localhost:8080/editions/{{editionId}}/registrations/{{registrationId}}
Content-Type: application/json
X-Organizer-Id: {{organizerId}}

{ "status": "BANANA" }
```

### 6.6 Corpo vazio

Esperado: 400

```http
PATCH http://localhost:8080/editions/{{editionId}}/registrations/{{registrationId}}
Content-Type: application/json
X-Organizer-Id: {{organizerId}}

{}
```

### 6.7 JSON quebrado

Esperado: 400

```http
PATCH http://localhost:8080/editions/{{editionId}}/registrations/{{registrationId}}
Content-Type: application/json
X-Organizer-Id: {{organizerId}}

{ "status":
```

### 6.8 Sem o header

Esperado: 400

```http
PATCH http://localhost:8080/editions/{{editionId}}/registrations/{{registrationId}}
Content-Type: application/json

{ "status": "APPROVED" }
```

### 6.9 Header inválido

Esperado: 400

```http
PATCH http://localhost:8080/editions/{{editionId}}/registrations/{{registrationId}}
Content-Type: application/json
X-Organizer-Id: abc

{ "status": "APPROVED" }
```

### 6.10 Inscrição inexistente

Esperado: 404

```http
PATCH http://localhost:8080/editions/{{editionId}}/registrations/00000000-0000-0000-0000-000000000000
Content-Type: application/json
X-Organizer-Id: {{organizerId}}

{ "status": "APPROVED" }
```

### 6.11 Inscrição de outra edição

Esperado: 404

```http
PATCH http://localhost:8080/editions/{{otherEditionId}}/registrations/{{registrationId}}
Content-Type: application/json
X-Organizer-Id: {{organizerId}}

{ "status": "APPROVED" }
```

### 6.12 Outro organizador

Esperado: 403

```http
PATCH http://localhost:8080/editions/{{editionId}}/registrations/{{registrationId}}
Content-Type: application/json
X-Organizer-Id: {{otherOrganizerId}}

{ "status": "APPROVED" }
```

### 6.13 Vagas cheias (edição com `seatLimit` 1 e uma já aprovada; usar outra inscrição pendente)

Esperado: 409

```http
PATCH http://localhost:8080/editions/{{editionId}}/registrations/{{registrationId}}
Content-Type: application/json
X-Organizer-Id: {{organizerId}}

{ "status": "APPROVED" }
```

### 6.14 Aprovar com partidas já geradas (confirmar este teste)

Esperado: 409

```http
PATCH http://localhost:8080/editions/{{editionId}}/registrations/{{registrationId}}
Content-Type: application/json
X-Organizer-Id: {{organizerId}}

{ "status": "APPROVED" }
```

## 7. Próximos passos

- Confirmar o commit: `feat: add endpoint to approve or reject registrations`.
- Conferir a linha zerada em `standings` após aprovar, se ainda não conferiu.
- O teste de aprovar com partidas já geradas não foi citado à parte; vale confirmar.
- Desenhar o endpoint de gerar calendário (caso 7).
- Pendência antiga: aprovações simultâneas podem passar do `seatLimit`.
