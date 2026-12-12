# Dia 15 (12/12/2026): inscrição, aprovação e rejeição

**Etapa 4 (regras de negócio), itens 5 e 6.**

## 1. O que fizemos hoje, em uma frase

Agora um time pode **pedir inscrição** em uma edição, e o **organizador** dessa edição pode **aprovar** ou **rejeitar** o pedido.

Pense em um campeonato de bairro:

1. O time entrega a ficha. Ela fica na pilha de **pendentes** (`PENDING`).
2. O organizador olha a ficha.
3. Se aprovar, o time entra na **tabela de classificação**, com tudo zerado.
4. Se rejeitar, o time fica de fora daquela edição.

## 2. O caminho do código

| Camada | O que faz | Comparação |
|---|---|---|
| `dto/input` | Dados que **chegam** | A ficha preenchida |
| `service` | Aplica as regras, em ordem | O atendente |
| `domain` | Entidades e regras do próprio objeto | O regulamento |
| `Repository` | Conversa com o banco | O arquivo |
| `dto/output` | Dados que **saem** | O comprovante |

## 3. Os DTOs

**DTO** (*Data Transfer Object*) é um objeto que só carrega dados de um lado para o outro. **record** é uma classe curta e imutável do Java, que já vem com construtor e métodos de leitura.

| Record | Campos | Uso |
|---|---|---|
| `RegistrationRequest` | `editionId`, `teamId` | Pedir inscrição |
| `RegistrationResponse` | `id`, `editionId`, `teamId`, `status` | Resposta dos três casos de uso |
| `HandleRegistrationRequest` | `registrationId`, `organizerId` | Aprovar ou rejeitar |

- O `status` **não entra** no pedido. Se entrasse, o time poderia se aprovar sozinho.
- O `id` **sai** na resposta para o organizador apontar qual inscrição quer aprovar.
- `UUID` é um identificador longo e praticamente impossível de repetir.

## 4. O método na `Edition`

```java
public boolean isRegistrationOpen(LocalDateTime moment) {
    return !moment.isBefore(startOfRegistration) && !moment.isAfter(endOfRegistration);
}
```

| Trecho | Significado |
|---|---|
| `public` | Outras classes podem chamar |
| `boolean` | A resposta é `true` ou `false` |
| `isRegistrationOpen` | "As inscrições estão abertas?" |
| `LocalDateTime moment` | Data e hora que queremos testar, recebida por parâmetro |
| `!moment.isBefore(...)` | O momento **não é antes** do início |
| `&&` | "E": as duas condições precisam ser verdadeiras |
| `!moment.isAfter(...)` | O momento **não é depois** do fim |

Com inscrições de 10/12 a 20/12:

| Momento | Não é antes? | Não é depois? | Resultado |
|---|---|---|---|
| 05/12 | `false` | `true` | `false` |
| 15/12 | `true` | `true` | `true` |
| 25/12 | `true` | `false` | `false` |

O instante exato do início e o do fim **contam** como dentro. A regra mora na `Edition` para existir em um lugar só.

## 5. As consultas do `RegistrationRepository`

```java
boolean existsByEditionIdAndTeamId(UUID editionId, UUID teamId);

long countByEditionIdAndStatus(UUID editionId, RegistrationStatus status);
```

Você não escreve SQL: o Spring Data **lê o nome do método** e monta a consulta.

| Parte | Significado |
|---|---|
| `existsBy` | "Existe?" (devolve `boolean`) |
| `countBy` | "Quantos?" (devolve `long`, um inteiro grande) |
| `EditionId` | Filtra pelo `id` da `edition` |
| `And` | Junta dois filtros |
| `TeamId` / `Status` | Segundo filtro |

A contagem **não** usa o `teamId`: com ele, o resultado seria no máximo 1, e queremos saber se a edição inteira lotou.

## 6. A classe `RegistrationService`

```java
@Service
public class RegistrationService {
```

- `@Service`: pede ao Spring para criar e guardar um objeto dessa classe (um **bean**).

Os atributos `private final` são os repositórios de `Registration`, `Edition`, `Team` e `Standing`. `final` quer dizer que não mudam depois de definidos. O Spring entrega os quatro pelo construtor, o que se chama **injeção de dependência**.

## 7. Inscrever um time, linha a linha

```java
public RegistrationResponse registerTeamInEdition(RegistrationRequest registrationRequest) {
```
Recebe o pedido e devolve a resposta.

```java
    Edition edition = editionRepository.findById(registrationRequest.editionId())
            .orElseThrow(() -> new ResourceNotFoundException("Edition not found"));
```
- `findById` devolve um `Optional`, uma "caixa" que pode estar vazia.
- `orElseThrow` abre a caixa ou, se estiver vazia, lança a exceção (**404**).
- `() -> ...` é uma **lambda**: a exceção só é criada se for necessária.

```java
    Team team = teamRepository.findById(registrationRequest.teamId())
            .orElseThrow(() -> new ResourceNotFoundException("Team not found"));
```
O mesmo para o time.

```java
    if (!edition.isRegistrationOpen(LocalDateTime.now())) {
        throw new IllegalStateException("Registration is closed for this edition.");
    }
```
- `LocalDateTime.now()`: o momento atual.
- `!`: se **não** estiver aberto, lança a exceção e o método para (**409**).

```java
    if (registrationRepository.existsByEditionIdAndTeamId(registrationRequest.editionId(),
            registrationRequest.teamId())) {
        throw new IllegalStateException("Team is already registered for this edition.");
    }
```
Se já existe inscrição desse time nessa edição, em qualquer status, barra (**409**).

```java
    Registration registration = new Registration(edition, team);
    Registration savedRegistration = registrationRepository.save(registration);
```
Cria a inscrição, que nasce `PENDING`, e grava no banco.

```java
    return new RegistrationResponse(savedRegistration.getId(), savedRegistration.getEdition().getId(),
            savedRegistration.getTeam().getId(), savedRegistration.getStatus());
}
```
Converte a entidade em resposta, para não expor a entidade para fora.

## 8. O método privado, linha a linha

Aprovar e rejeitar começavam igual, então o trecho comum virou um método só.

```java
private Registration findRegistrationForOrganizer(UUID registrationId, UUID organizerId) {
```
`private`: só essa classe usa. Recebe os dois ids e devolve a inscrição já conferida.

```java
    Registration registration = registrationRepository.findById(registrationId)
            .orElseThrow(() -> new ResourceNotFoundException("Registration not found"));
```
Busca a inscrição (**404**).

```java
    Organizer organizer = registration.getEdition().getOrganizer();

    if (!organizer.getId().equals(organizerId)) {
        throw new NotAllowedException("Organizer not authorized for this registration.");
    }
    return registration;
}
```
- `equals` compara o **conteúdo** dos dois UUIDs. `==` e `!=` comparam se são o mesmo objeto na memória.
- Se o organizador não é o da edição, barra (**403**).

## 9. Aprovar, linha a linha

```java
@Transactional
public RegistrationResponse approveRegistration(HandleRegistrationRequest handleRegistrationRequest) {
```
`@Transactional`: **tudo ou nada**. Se uma `RuntimeException` acontecer no meio, o banco desfaz tudo (**rollback**). Se der certo, grava tudo (**commit**).

```java
    Registration registration = findRegistrationForOrganizer(handleRegistrationRequest.registrationId(),
            handleRegistrationRequest.organizerId());
```
Faz as duas primeiras conferências (404 e 403).

```java
    long approved = registrationRepository.countByEditionIdAndStatus(registration.getEdition().getId(),
            RegistrationStatus.APPROVED);
    if (approved >= registration.getEdition().getSeatLimit()) {
        throw new IllegalStateException("Seat limit reached for this edition.");
    }
```
Conta os aprovados. Com limite 8: se há 7, `7 >= 8` é falso e entra; se há 8, `8 >= 8` é verdadeiro e barra (**409**).

```java
    registration.approve();
```
Muda para `APPROVED`. O próprio método confere se estava `PENDING`. Não precisa de `save`: dentro da transação, o Hibernate percebe a mudança (**dirty checking**) e grava no commit.

```java
    standingRepository.save(new Standing(registration));
```
Cria a linha do time na classificação, zerada. Aqui o `save` é necessário, porque o objeto é **novo**.

```java
    return new RegistrationResponse(registration.getId(), registration.getEdition().getId(),
            registration.getTeam().getId(), registration.getStatus());
}
```
Devolve a inscrição já aprovada.

## 10. Rejeitar

```java
@Transactional
public RegistrationResponse rejectRegistration(HandleRegistrationRequest handleRegistrationRequest) {
    Registration registration = findRegistrationForOrganizer(handleRegistrationRequest.registrationId(),
            handleRegistrationRequest.organizerId());

    registration.reject();

    return new RegistrationResponse(registration.getId(), registration.getEdition().getId(),
            registration.getTeam().getId(), registration.getStatus());
}
```

Faz as mesmas conferências, muda para `REJECTED` e responde. **Não** conta vagas e **não** cria `Standing`.

## 11. Os erros

| Exceção | Quando | Código HTTP planejado |
|---|---|---|
| `ResourceNotFoundException` | Não encontrou | 404 |
| `NotAllowedException` (nova) | Sem permissão | 403 |
| `IllegalStateException` (provisória) | A situação atual não permite | 409 |

A tradução para os códigos HTTP só acontece na etapa 5, com o `@ExceptionHandler`.

## 12. Pendências

- **Segurança:** o sistema acredita no `organizerId` recebido. Quem souber o id consegue se passar pelo organizador. Resolve na etapa 6, com o token.
- **Aprovações simultâneas:** duas ao mesmo tempo podem contar 7 de 8 e ambas passarem.
- **Import do `@Transactional`:** o do `jakarta` funciona; o do Spring tem mais opções (troca opcional).
- **Desafio opcional:** a criação do `RegistrationResponse` se repete três vezes.
- Nome definitivo da exceção de conflito, dialeto SQL do IntelliJ e documentação antiga do total de pontos.
- Conferir se a aplicação sobe com o `countByEditionIdAndStatus` e fazer o commit do item 6.

## 13. Ponto de partida do dia 16

**Item 7: gerar o calendário de pontos corridos.** Primeiro confirmar: ele só pode ser gerado depois do fim das inscrições?
