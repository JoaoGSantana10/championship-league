# Dia 7 — Validação do `name` na `Organizer`

**Data:** 04/12/2026
**Etapa do projeto:** 3 — Entidades e persistência (JPA, repositórios, migrations)

## Resumo do dia

O dia foi dedicado a uma única decisão de design: **onde validar o `name` da `Organizer`**. A conversa começou com uma decisão antiga (validar no Service) e terminou com um critério mais claro: regras que dependem só do próprio objeto ficam na entidade, e o Service fica com as regras que precisam de algo de fora.

O resultado foi uma `Organizer` com três camadas de proteção para o `name`, cada uma agindo num momento diferente.

## 1. Ponto de partida

No dia 6, a decisão tinha sido validar o `name` (não nulo e não vazio) no Service, onde ficam as regras de negócio. Ficaram pendentes: onde validar de fato, o nome da tabela e o `equals`/`hashCode` por id.

Também ficou a pergunta de se o `compose.yml` e o `application.properties` podem ser commitados. Podem: a senha `app` é uma credencial de desenvolvimento local, e já foi combinado que ela sai do código na etapa 6 (variáveis de ambiente). Só é preciso conferir que não há nenhuma credencial real nesses arquivos.

## 2. O critério: o que a regra precisa saber para ser conferida?

Separamos as regras do modelo em dois grupos, pela pergunta "o que o código precisa saber para conferir esta regra?":

| Regra | Precisa de | Grupo |
|---|---|---|
| `name` não vazio | só o próprio texto | só do objeto |
| `rodada >= 1` | só o próprio número | só do objeto |
| mandante diferente de visitante | só os dois campos do próprio `Jogo` | só do objeto |
| time recusado barrado na edição | inscrições guardadas no banco | precisa de algo de fora |

**Conclusão:** as regras do primeiro grupo podem ser garantidas pela própria entidade. As do segundo grupo exigem consultar o banco ou outras entidades e continuam no Service.

## 3. Descoberta: `nullable = false` não barra texto vazio

O campo tinha `@Column(nullable = false)`. Testamos o que o MySQL faz com `""` (texto vazio, que não é `null`): **ele aceita**. A restrição `NOT NULL` só barra `null`.

Consequência: o banco, do jeito que está hoje, não garante "nome não vazio". Isso fica anotado para a migration, onde dá para pensar em como o banco poderia barrar também o vazio (por exemplo, com uma restrição `CHECK`).

## 4. Os quatro momentos e as camadas

Para comparar as camadas, seguimos o caminho de um nome vazio por quatro momentos:

1. `new Organizer("")`
2. `organizer.setName("")`
3. `repository.save(organizer)`
4. o SQL chega ao MySQL

| Camada | Momento 1 | Momento 2 | Momento 3 | Momento 4 |
|---|---|---|---|---|
| Só o Service (código que não passou por ele) | não barra | não barra | não barra | não barra |
| `@NotBlank` | não barra | não barra | **barra** | não chega a acontecer (já barrou no 3) |
| Conferência no construtor e no setter | **barra** | **barra** | não roda no carregamento do Hibernate | sem relação com o banco |
| Banco (hoje, só `nullable = false`) | — | — | — | barra só `null`; `""` passa |

Lições da tabela:

- O Service só protege quando alguém passa por ele. Um teste ou outro Service que faça `new Organizer("")` não é barrado.
- O `@NotBlank` age pouco antes de o Hibernate enviar o SQL, ao persistir ou atualizar. Entre o momento 1 e o 3, o objeto vazio existe normalmente na memória.
- Nenhuma camada sozinha fecha todos os buracos.

## 5. Decisão: combinar camadas

Para o `name` da `Organizer`:

- **Construtor e setter** conferem na hora de criar e de alterar (momentos 1 e 2).
- **`@NotBlank`** (Bean Validation) confere ao salvar (momento 3).
- **Banco** como última barreira, a ser tratada na migration (momento 4).

Esse é o mesmo raciocínio já usado na inscrição duplicada (Service mais banco).

## 6. Implementação

Dependência adicionada ao `build.gradle`:

```groovy
implementation 'org.springframework.boot:spring-boot-starter-validation'
```

Classe `Organizer` ao fim do dia:

```java
@Entity
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Getter
public class Organizer {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @NotBlank
    @Column(nullable = false)
    private String name;

    public Organizer(String name) {
        this.name = validatedName(name);
    }

    public void setName(String name) {
        this.name = validatedName(name);
    }

    private String validatedName(String name) {
        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException("Name cannot be null or blank");
        }
        return name;
    }
}
```

Pontos da implementação:

- **A condição** `name == null || name.isBlank()` cobre `null`, vazio e só espaços (o mesmo que o `@NotBlank` considera inválido).
- **A exceção** é a `IllegalArgumentException`, a padrão do Java para argumento inválido, com mensagem que explica o problema.
- **Um só lugar:** o construtor e o `setName` chamam o mesmo método privado `validatedName`. Se a regra mudar, muda em um ponto só, sem o risco de os dois `if` ficarem diferentes.
- **Setter escrito à mão:** o `setName` gerado pelo Lombok (`@Setter` no campo) só faz `this.name = name;`, então `setName("")` passava sem ser barrado. Com o setter escrito à mão, o `@Setter` e o `import lombok.Setter` saíram da classe.
- **Conferir antes de atribuir:** no construtor, a exceção impede o objeto de existir. No setter, o objeto continua vivo depois da exceção. Conferindo antes da atribuição, o nome antigo continua intacto quando algo é recusado.
- **O aviso do IntelliJ** de que `setName` nunca é usado é esperado: o Service vai usá-lo quando precisar corrigir o nome de um organizador.

## 7. Como o Hibernate entra nessa história

Pesquisamos e confirmamos:

- O Hibernate cria a `Organizer` pelo **construtor sem argumentos** (o `protected`).
- Ele **escreve direto nos campos** (field access, porque o `@Id` está no campo), sem chamar `setName`.
- Por isso o `validatedName` **não roda** quando o Hibernate carrega uma linha do banco. Ele só roda nas atribuições feitas pelo nosso código.

O que isso significa para cada camada:

- O **`@NotBlank`** cobre o caso de um objeto chegar vazio ao `save` por um caminho que não passou pelo `validatedName` (por exemplo, um `name` nulo vindo do construtor sem argumentos).
- O **carregamento** (leitura de uma linha do banco) não é conferido por ninguém. Se existir uma linha com `""` no MySQL, a `Organizer` é carregada assim mesmo.
- O **banco** é a única camada que enxerga todos os caminhos. É o que a migration vai precisar tratar.

## 8. Pendências

Ainda a decidir na etapa 3:

1. **Nome da tabela da `Organizer`:** usar o nome padrão que o JPA/Spring escolhe ou fixar com `@Table(name = "...")`. Lembrar que a migration será escrita à mão e que o `ddl-auto=validate` vai comparar o esquema com o que a entidade espera.
2. **`equals`/`hashCode` por id** (já decidido no dia 4 que o `equals` compara o id; falta escrever).
3. **Migration da `Organizer`:** decidir como guardar o UUID no MySQL e como o banco pode barrar o `name` vazio.
4. **Nomes em inglês das outras 6 entidades** e a ordem em que serão criadas.
5. **`spring.jpa.hibernate.ddl-auto=validate`** no `application.properties`.

## 9. Próximo passo

Retomar pelo **nome da tabela da `Organizer`** e seguir para o `equals`/`hashCode`, ainda na etapa 3. Sem adiantar fases: testes (etapa 7) e segurança (etapa 6) continuam para depois.
