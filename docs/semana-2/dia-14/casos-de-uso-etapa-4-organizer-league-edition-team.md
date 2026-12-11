# Dia 14 (11/12/2026) — Casos de uso da etapa 4: Organizer, League, Edition e Team

## 1. Onde estamos

A etapa 3 (entidades e persistência) terminou no dia 13. Hoje começamos a **etapa 4, regras de negócio**, escrevendo os primeiros **casos de uso** da lista que combinamos:

| # | Caso de uso | Situação |
|---|-------------|----------|
| 1 | Cadastrar Organizer | pronto |
| 2 | Criar League | pronto |
| 3 | Criar Edition | pronto |
| 4 | Cadastrar Team | pronto |
| 5 | Criar Registration | começa amanhã |

Nenhum caso de uso tem controller ainda. O controller só entra na etapa 5, como combinado.

---

## 2. Termos técnicos usados hoje

**Caso de uso.** Uma ação que o sistema oferece, descrita do ponto de vista de quem usa. Exemplo: "cadastrar um organizador". Cada caso de uso vira um método de um Service.

**Service (camada de aplicação).** Classe que orquestra um caso de uso: recebe os dados de entrada, chama as entidades e os repositórios, e devolve o resultado. Ela fica em `application/service`. A regra que depende só de um objeto fica na entidade. O que precisa de dados de fora (buscar no banco, comparar com outros objetos) fica no Service.

**`@Service`.** Anotação do Spring que diz: "esta classe é um componente do tipo serviço, crie e gerencie um objeto dela". Sem a anotação, o Spring não sabe que a classe existe, e quando outra classe pedir um `EditionService`, a aplicação não sobe.

**DTO (Data Transfer Object).** Objeto simples que só carrega dados entre camadas. Ele existe para que o mundo de fora (o JSON de uma requisição, por exemplo) não precise conhecer as entidades do domínio. Usamos dois tipos:
- **Request:** o que entra (`OrganizerRequest`, `EditionRequest`...), em `application/dto/input`.
- **Response:** o que sai (`OrganizerResponse`...), em `application/dto/output`.

**`record`.** Forma curta do Java de declarar uma classe imutável que só carrega dados. Ao escrever `record OrganizerRequest(String name)`, o Java gera sozinho o construtor, o acesso aos campos (`request.name()`, sem o prefixo `get`), `equals`, `hashCode` e `toString`. Imutável quer dizer que, depois de criado, o objeto não muda.

**Injeção de dependência por construtor.** Quando uma classe precisa de outra para funcionar (o Service precisa do repositório), ela declara a dependência como campo `private final` e a recebe como parâmetro do construtor. O Spring percebe isso e entrega o objeto pronto. Você nunca escreve `new OrganizerRepository()`.

**`private final`.** `private` esconde o campo de outras classes. `final` garante que ele é atribuído uma única vez (no construtor) e nunca mais muda.

**`Optional`.** Caixa que pode ter um valor dentro ou estar vazia. O `findById` do repositório devolve `Optional<Entidade>`, porque o id pedido pode não existir. Isso obriga o código a decidir o que fazer quando não achar.

**`orElseThrow`.** Método do `Optional`. Se tiver valor, entrega o valor. Se estiver vazio, executa a função que você passou e lança a exceção que ela cria. Na forma `() -> new ResourceNotFoundException("...")`, o `() ->` é uma **função lambda** sem parâmetros: um pedaço de código que só roda se for necessário.

**Exceção e `RuntimeException`.** Exceção é o jeito de o Java interromper o fluxo normal quando algo dá errado. `RuntimeException` é a família de exceções que não obriga cada método a declarar `throws`. Por isso ela é a base das nossas exceções de negócio.

**`super(message)`.** Chama o construtor da classe mãe. Na nossa exceção, passa a mensagem para a `RuntimeException`, que a guarda e a mostra quando a exceção é lançada.

**Constante (`private static final`).** `static` quer dizer que o valor pertence à classe, não a cada objeto. `final` quer dizer que não muda. Por convenção, o nome é em MAIÚSCULAS com `_`: `MAX_NAME_LENGTH`. Serve para que um número (o 255) apareça escrito em um único lugar do arquivo.

**`import` com `*`.** `import ...domain.*;` importa todas as classes do pacote de uma vez. Funciona igual ao import por classe. A diferença é só de clareza (ver onde cada classe vem) e de possível conflito de nomes quando dois pacotes têm classes com o mesmo nome. Decisão do projeto: manter o `*`.

**Migration e `MODIFY COLUMN` (exercício).** Uma migration é um arquivo SQL versionado que o Flyway aplica uma vez. O Flyway guarda um **checksum** (uma "impressão digital") de cada migration já aplicada, então editar uma migration antiga causa erro. Para mudar o banco, cria-se uma migration **nova** no fim da fila. O comando `MODIFY COLUMN` redefine a coluna inteira, por isso precisa repetir o `NOT NULL`.

---

## 3. Item 1 — Cadastrar Organizer

**Desenho.** Entrada: só o `name`. Saída: `id` e `name` (o id será usado depois para criar a League e a Edition).

```java
public record OrganizerRequest(String name) {}
public record OrganizerResponse(UUID id, String name) {}
```

**Fluxo do `registerOrganizer`:**

1. Cria o `Organizer` pelo construtor (as validações da entidade rodam aqui).
2. Chama `organizerRepository.save(organizer)`.
3. Converte a entidade salva em `OrganizerResponse` e devolve.

```java
public OrganizerResponse registerOrganizer(OrganizerRequest organizerRequest) {
    Organizer organizer = new Organizer(organizerRequest.name());
    Organizer savedOrganizer = organizerRepository.save(organizer);
    return new OrganizerResponse(savedOrganizer.getId(), savedOrganizer.getName());
}
```

**Por que usar a entidade salva e não a original?** O `save` devolve a entidade já persistida, com o `id` preenchido pelo banco/JPA.

**Validação do `name` na entidade.** A ordem importa:

```java
private String validatedName(String name) {
    if (name == null || name.isBlank()) {
        throw new IllegalArgumentException("Name cannot be null or blank");
    }
    if (name.length() > MAX_NAME_LENGTH) {
        throw new IllegalArgumentException("Name cannot exceed " + MAX_NAME_LENGTH + " characters");
    }
    return name;
}
```

Se a checagem de tamanho viesse antes da de null, um `name` nulo causaria `NullPointerException` ao chamar `name.length()`. A constante `MAX_NAME_LENGTH = 255` aparece no `if` e na mensagem.

**Ligação com o banco.** O 255 também existe no SQL (`VARCHAR(255)` na migration V1). O Java e o SQL precisam ser mantidos iguais na mão. Se o limite mudasse, o banco mudaria primeiro, por uma migration nova (V8), nunca editando a V1.

---

## 4. Item 2 — Criar League

A `League` só tem `id` e `name`; a ligação com o organizador está na `Edition`. Por isso o caso de uso tem a mesma forma do Organizer.

- `LeagueRequest(String name)` e `LeagueResponse(UUID id, String name)`.
- `LeagueService.registerLeague` segue os mesmos três passos.
- A validação do `name` foi adicionada na `League` (a entidade ainda não tinha), com `MAX_NAME_LENGTH` e a mesma ordem das checagens.

**Aprendizado:** a regra do `name` precisa estar na entidade, não só no Service. Assim, qualquer caminho que crie uma `League` passa pela mesma validação.

---

## 5. Item 3 — Criar Edition

É o primeiro caso de uso que não repete o padrão, porque a `Edition` se liga a duas outras entidades (`League` e `Organizer`).

**`EditionRequest`.** Carrega só os **ids** das entidades relacionadas, não as entidades inteiras:

```java
public record EditionRequest(
        UUID leagueId,
        UUID organizerId,
        LocalDateTime startOfRegistration,
        LocalDateTime endOfRegistration,
        int seatLimit
) {}
```

**`EditionResponse`.** Devolve `id`, `organizerId`, `leagueId`, as duas datas e o `seatLimit`. O `id` da edição será necessário para criar inscrições.

**Cuidado com a ordem dos parâmetros.** `leagueId` e `organizerId` são ambos `UUID`. Se a ordem for diferente entre o Request e o Response, ou se você trocar a ordem ao chamar um construtor, o compilador não reclama e os ids ficam trocados em silêncio. Vale manter a mesma ordem sempre que possível e conferir ao montar objetos.

**Onde ficam as validações.** Só na entidade `Edition` (`seatLimit > 0`, início estritamente antes do fim). O `EditionRequest` só carrega dados. Assim a `Edition` se protege sozinha, qualquer que seja o código que a crie.

**`seatLimit` como `int`.** Se a requisição vier sem o campo, o `int` vira `0`. Como a `Edition` recusa `seatLimit <= 0`, esse caso é barrado.

**A primeira exceção do projeto: `ResourceNotFoundException`.**

```java
public class ResourceNotFoundException extends RuntimeException {
    public ResourceNotFoundException(String message) {
        super(message);
    }
}
```

Decisão: **uma única classe** para todos os "não encontrado", com a mensagem dizendo qual entidade faltou. Motivo: na etapa 5, um único `@ExceptionHandler` mapeia a classe inteira para HTTP 404. Evitamos o nome `EntityNotFoundException` porque ele já existe no JPA e o IntelliJ poderia importar a classe errada.

**`EditionService.registerEdition`:**

```java
public EditionResponse registerEdition(EditionRequest editionRequest) {
    Organizer organizer = organizerRepository.findById(editionRequest.organizerId())
            .orElseThrow(() -> new ResourceNotFoundException("Organizer not found"));
    League league = leagueRepository.findById(editionRequest.leagueId())
            .orElseThrow(() -> new ResourceNotFoundException("League not found"));
    Edition edition = new Edition(editionRequest.startOfRegistration(),
            editionRequest.endOfRegistration(),
            editionRequest.seatLimit(), organizer, league);
    Edition savedEdition = editionRepository.save(edition);
    return new EditionResponse(savedEdition.getId(), savedEdition.getOrganizer().getId(),
            savedEdition.getLeague().getId(), savedEdition.getStartOfRegistration(),
            savedEdition.getEndOfRegistration(), savedEdition.getSeatLimit());
}
```

O service injeta **três** repositórios (`Edition`, `Organizer` e `League`). A busca vem antes de criar a `Edition` porque o construtor recebe os **objetos**, não os ids.

---

## 6. Item 4 — Cadastrar Team

Mesma forma do `League`: `TeamRequest(String name)`, `TeamResponse(UUID id, String name)` e `TeamService.registerTeam` com os três passos, escritos sem ajuda. A validação do `name` na `Team` deve seguir o mesmo padrão da `League` (conferir amanhã).

---

## 7. Decisões do dia

| Decisão | Motivo |
|---------|--------|
| DTOs como `record` | Imutáveis, sem código repetitivo |
| Nomes `XRequest` / `XResponse`, métodos `registerX` | Padrão único para todos os casos de uso |
| Validação só na entidade | A entidade se protege sozinha |
| Constante `MAX_NAME_LENGTH` | O 255 fica escrito uma vez por classe |
| Uma única `ResourceNotFoundException` | Um único `@ExceptionHandler` para 404 |
| Manter `import ...domain.*` | Menos imports, arquivo mais limpo |
| Mudança de limite no banco por migration nova | A V1 já foi aplicada, o Flyway guarda o checksum |

---

## 8. Pendências

- Nomes das exceções para 403 (sem permissão) e 409 (conflito de estado). O 404 já tem a `ResourceNotFoundException`.
- Conferir se a `Team` tem a validação do `name` igual à da `League`.
- Dialeto SQL do IntelliJ.
- Transação do item 6 (aprovar inscrição e criar a `Standing` juntos).
- Regra do calendário só depois do fim das inscrições (confirmar).
- Ajustar na documentação antiga que o total de pontos passou a ser pontos dos jogos menos a dedução.

## 9. Ponto de partida do dia 15

**Etapa 4, item 5: criar Registration.** Antes de escrever código, fechar o desenho respondendo:

1. O que carrega o `RegistrationRequest`? E o `RegistrationResponse`? O status nasce `PENDING` e não vem de fora.
2. A checagem de que a inscrição está dentro do período depende de um dado de fora (a data de agora). Ela fica na entidade ou no service?
3. Qual consulta o `RegistrationRepository` precisa para responder "já existe inscrição desse time nessa edição?" (qualquer status)? O banco já tem a barreira `uq_registrations_edition_team`; o service checa antes para devolver um erro claro.

Depois seguem os itens 6 a 14 da lista, um por vez.

## 10. Commits sugeridos do dia

- `feat: add organizer registration use case`
- `feat: add league registration use case`
- `feat: add edition creation use case and ResourceNotFoundException`
- `feat: add team registration use case`
