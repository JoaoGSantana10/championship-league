# Dia 16 (13/12/2026): verificações da geração do calendário

Etapa 4 (regras de negócio), item 7: gerar o calendário de pontos corridos.

## 1. Resumo

| Feito hoje | Onde |
|---|---|
| Regra: calendário só depois do fim das inscrições | decisão de negócio |
| Consulta `existsByEditionId` | `MatchRepository` |
| Bloqueio de aprovação depois do calendário | `RegistrationService` |
| DTO `CalendarGenerationRequest` | `application/dto/input` |
| Método `isRegistrationClosed` | `Edition` |
| `generateCalendar` com cinco verificações | `CalendarService` |

Os confrontos e as rodadas **ainda não** são gerados.

## 2. Decisões e motivos

**Só gerar depois das inscrições.** Se o calendário saísse antes, um time aprovado depois ficaria sem jogos.

**Não aprovar depois do calendário.** O prazo encerrado não basta: pode sobrar uma inscrição `PENDING`, aprovada depois que os jogos já existem.

**Rejeitar continua permitido.** Um time rejeitado não deveria ter jogos, então nada fica inconsistente.

**Não criar um campo "calendário gerado".** Se existe algum `Match` da edição, o calendário foi gerado. A informação sai dos próprios dados.

## 3. O código

### 3.1 MatchRepository

```java
boolean existsByEditionId(UUID editionId);
```

O Spring Data monta a consulta a partir do **nome** do método:

- `existsBy`: a resposta é sim ou não (`boolean`);
- `EditionId`: filtra pelo id da edição do jogo.

Não precisa dizer "Match" no nome, porque o repositório já é de `Match`. O `matchDay` ficou de fora porque a pergunta é se existe jogo em **qualquer** rodada.

### 3.2 Bloqueio no approveRegistration

```java
boolean hasMatches = matchRepository.existsByEditionId(registration.getEdition().getId());
if (hasMatches) {
    throw new IllegalStateException("Cannot approve registration with existing matches.");
}
```

- `registration.getEdition().getId()`: parte da inscrição já carregada, chega na edição e pega o id.
- A checagem vem **antes** do `approve()` e do `save` da `Standing`, para nada mudar quando a aprovação é recusada.

### 3.3 CalendarGenerationRequest

```java
public record CalendarGenerationRequest(UUID organizerId, UUID editionId) {
}
```

`organizerId` diz quem pede (ainda não há login) e `editionId` diz para qual edição. Não existe `matchId`, porque os jogos ainda não foram criados.

### 3.4 isRegistrationClosed

```java
public boolean isRegistrationClosed(LocalDateTime moment) {
    return moment.isAfter(endOfRegistration);
}
```

"Não está aberta" e "está encerrada" são coisas diferentes:

| Momento | `isRegistrationOpen` | `isRegistrationClosed` |
|---|---|---|
| Antes do início | `false` | `false` |
| Durante | `true` | `false` |
| Depois do fim | `false` | `true` |

No instante exato do fim, a inscrição ainda está aberta. O `moment` vem de fora, o que permite testar qualquer data.

### 3.5 CalendarService

```java
public void generateCalendar(CalendarGenerationRequest calendarGenerationRequest) {
    Edition edition = editionRepository.findById(calendarGenerationRequest.editionId())
            .orElseThrow(() -> new ResourceNotFoundException("Edition not found"));

    if (!edition.getOrganizer().getId().equals(calendarGenerationRequest.organizerId())) {
        throw new NotAllowedException("Organizer not authorized for this edition.");
    }
    if (!edition.isRegistrationClosed(LocalDateTime.now())) {
        throw new IllegalStateException("Cannot generate calendar while registration is still open.");
    }
    boolean hasMatches = matchRepository.existsByEditionId(edition.getId());
    if (hasMatches) {
        throw new IllegalStateException("Calendar has already been generated for this edition.");
    }
    long approvedTeams = registrationRepository.countByEditionIdAndStatus(edition.getId(),
            RegistrationStatus.APPROVED);
    if (approvedTeams < 2) {
        throw new IllegalStateException("At least two approved teams are required to generate the calendar.");
    }
}
```

| Verificação | Erro |
|---|---|
| A edição existe | 404 |
| Quem pede é o organizador dela | 403 |
| As inscrições encerraram | 409 |
| A edição ainda não tem jogos | 409 |
| Há pelo menos 2 times aprovados | 409 |

A primeira vem antes porque as outras dependem da edição. A mensagem do período diz "still open", mas essa checagem também barra antes do início; vale ajustar o texto.

São três repositórios: edição, jogos e inscrições. O de organizador não é necessário, porque a `Edition` já carrega o seu.

## 4. Termos técnicos

- **Caso de uso:** uma ação que o sistema oferece, como gerar o calendário.
- **Service:** classe que executa o caso de uso, buscando dados e aplicando regras. `@Service` faz o Spring criar e gerenciar o objeto.
- **Repository:** interface que conversa com o banco.
- **Consulta derivada:** consulta que o Spring Data cria pelo nome do método.
- **DTO:** objeto que só transporta dados de entrada ou saída.
- **record:** tipo do Java para dados imutáveis, com construtor e acessores prontos.
- **Injeção de dependência:** o Spring entrega os repositórios pelo construtor do service.
- **`final`:** o atributo recebe valor uma vez e não é trocado.
- **`Optional` e `orElseThrow`:** o resultado pode vir vazio; nesse caso, lança a exceção.
- **Exceção:** interrompe o método, e o que vem depois não executa.
- **404, 403, 409:** não encontrado, sem permissão e conflito com o estado atual. A conversão das exceções em códigos HTTP ainda será feita.
- **`@Transactional`:** as gravações do método acontecem todas ou nenhuma.

## 5. Pendências

- Confirmar que a aplicação sobe e fazer o commit (`feat`).
- Ao salvar os jogos, pensar na transação do `generateCalendar`.
- Definir os nomes das exceções de 409.

## 6. Ponto de partida do dia 17

Resolver no papel, em turno único, sem repetir time na rodada:

| Rodada | Jogo 1 | Jogo 2 |
|---|---|---|
| 1 | A x B | ? |
| 2 | ? | ? |
| 3 | ? | ? |

Depois: achar o padrão, decidir a data dos jogos e escrever a geração dos `Match`.
