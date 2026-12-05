# Dia 8 (05/12/2026) — Tabela, equals/hashCode e migration da Organizer

**Etapa:** 3 — Entidades e persistência (JPA, repositórios, migrations)
**Projeto:** championship-league
**Resumo em uma frase:** a entidade `Organizer` ficou completa e agora tem uma tabela de verdade no MySQL, criada por uma migration do Flyway e conferida pelo Hibernate na hora de subir a aplicação.

---

## 1. O que foi feito hoje

1. Decidiu o nome da tabela da `Organizer` e o escreveu de forma explícita com `@Table(name = "organizers")`.
2. Escreveu o `equals` da `Organizer` comparando o `id`, com uma regra especial para quando o `id` ainda é `null`.
3. Escreveu o `hashCode` da `Organizer` com um valor que nunca muda, `Organizer.class.hashCode()`.
4. Escolheu `BINARY(16)` para guardar o UUID no MySQL.
5. Criou a primeira migration, `V1__create_organizers_table.sql`, em `src/main/resources/db/migration`.
6. Ligou `spring.jpa.hibernate.ddl-auto=validate` no `application.properties`.
7. Subiu a aplicação e conferiu, pelo painel Database do IntelliJ, que as tabelas `organizers` e `flyway_schema_history` existem.

---

## 2. Decisões do dia

| Decisão | Escolha | Motivo |
|---|---|---|
| Nome da tabela | `organizers` (plural), escrito com `@Table` | Cada linha é um organizador e a tabela guarda vários; o nome fica explícito e igual na entidade e na migration, sem depender de uma estratégia automática |
| Como o `equals` compara | Pelo `id`, com `getId()` e `instanceof` | O nome pode se repetir; `instanceof` e `getId()` funcionam com proxies LAZY do Hibernate |
| Regra do `id` nulo no `equals` | Mesmo objeto é igual a si mesmo; se algum `id` é `null`, objetos diferentes não são iguais | Dois organizadores novos (ainda sem `id`) não podem ser tratados como a mesma pessoa |
| `hashCode` | `Organizer.class.hashCode()` | Não depende de campo nenhum, então não muda quando o `id` passa de `null` para um UUID |
| Tipo do `id` no MySQL | `BINARY(16)` | É o padrão do Hibernate para `UUID` no MySQL e ocupa 16 bytes em vez de 36 |
| `ddl-auto` | `validate` | O Flyway manda no esquema; o Hibernate só confere se a entidade bate com o banco |

---

## 3. O código como ficou

### 3.1 A entidade

```java
@Entity
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Getter
@Table(name = "organizers")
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

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof Organizer other)) return false;
        if (this.getId() == null || other.getId() == null) return false;
        return this.getId().equals(other.getId());
    }

    @Override
    public int hashCode() {
        return Organizer.class.hashCode();
    }
}
```

### 3.2 A migration

Arquivo: `src/main/resources/db/migration/V1__create_organizers_table.sql`

```sql
CREATE TABLE organizers (
    id BINARY(16) NOT NULL,
    name VARCHAR(255) NOT NULL,
    PRIMARY KEY (id)
);
```

### 3.3 A configuração

```properties
spring.jpa.hibernate.ddl-auto=validate
```

---

## 4. Como as peças se encaixam

```
  Organizer.java (entidade)            V1__create_organizers_table.sql (migration)
  @Table(name = "organizers")   <-->   CREATE TABLE organizers (...)
  @Id UUID id                   <-->   id BINARY(16) NOT NULL, PRIMARY KEY (id)
  @Column(nullable=false) name  <-->   name VARCHAR(255) NOT NULL

        ^                                            |
        |   ddl-auto=validate                        |  Flyway executa a migration
        |   (Hibernate confere)                      v   ao subir a aplicação
        +-------------------- MySQL (banco championship_league) --------------------+
                              tabelas: organizers, flyway_schema_history
```

A ordem na hora de subir a aplicação é: o **Flyway** roda as migrations pendentes, o **Hibernate** confere se as entidades batem com as tabelas, e só então o **Tomcat** começa a atender.

---

## 5. O que o `validate` confere (e o que não confere)

O `validate` confere a **estrutura**: se a tabela existe, se cada coluna que a entidade mapeia existe e se o tipo da coluna é compatível com o tipo do campo. Ele **não** confere o tamanho da coluna nem se ela aceita `NULL`.

Consequências:

- Com `VARCHAR(100)` na migration e `String` sem `length` na entidade, a aplicação sobe, mas um nome com mais de 100 caracteres só falharia na hora do `INSERT`.
- Sem o `NOT NULL` na migration, a aplicação também sobe.
- Por isso, **manter tamanho e `NOT NULL` iguais nos dois lados é responsabilidade do desenvolvedor**. A migration é quem define de verdade o que o banco aceita.

> Experimento opcional: tirar o `NOT NULL` do `name` numa cópia, subir a aplicação e ver que ela sobe, para confirmar na prática.

---

## 6. Aprendizados e correções do dia

- **`validate` não cria tabela.** A ideia inicial era que o Hibernate "criaria uma tabela com nome padrão". Com `validate` ele só confere; quem cria é a migration.
- **`equals` com `id` nulo.** Comparar dois `null` com `Objects.equals` devolve `true`, o que tornaria dois organizadores novos "iguais". A regra foi corrigida para devolver `false` quando algum `id` é `null`, mantendo a exceção do mesmo objeto (propriedade reflexiva).
- **`hashCode` com o `id`.** Se o `hashCode` usasse o `id`, ele mudaria no `save` e o objeto ficaria "perdido" dentro de um `HashSet`.
- **`getClass()` e proxy.** Com `getClass()`, o objeto real e o proxy do mesmo organizador teriam classes diferentes; o literal `Organizer.class` evita isso.
- **Editar migration já aplicada dá erro.** Isso já tinha acontecido no projeto JDBC; a explicação é o checksum guardado na `flyway_schema_history`.

---

## 7. Glossário técnico do dia

### 7.1 Persistência e mapeamento

**JPA (Jakarta Persistence API)**
Especificação do Java que define como classes são ligadas a tabelas: as anotações (`@Entity`, `@Id`, `@Table`, `@Column`) e as regras. Ela só descreve; quem executa é outra ferramenta. O nome mudou de *Java Persistence API* para *Jakarta Persistence* quando o Java EE passou para a Eclipse Foundation, por isso os imports começam com `jakarta.persistence`.

**Hibernate**
A implementação do JPA usada pelo Spring Boot. É ele que lê as anotações, gera o SQL, conversa com o banco e cria os proxies.

**ORM (Object-Relational Mapping)**
Técnica de mapear objetos (classes Java) para linhas de tabelas relacionais. O JPA e o Hibernate são um ORM.

**Entidade (`@Entity`)**
Uma classe Java que representa uma tabela. Cada objeto da classe representa uma linha. No projeto, `Organizer` é uma entidade.

**`@Table(name = "organizers")`**
Anotação que diz o nome da tabela da entidade. Sem ela, o nome seria deduzido pela estratégia de nomes. O `@Table` correto vem de `jakarta.persistence` (existe outro com o mesmo nome em `org.hibernate.annotations`, que não é o certo para este caso).

**`@Id`**
Marca o campo que é a chave primária da entidade.

**`@GeneratedValue(strategy = GenerationType.UUID)`**
Diz que o valor do `id` não é informado por você: é gerado automaticamente. Com `GenerationType.UUID`, a aplicação gera um UUID quando o objeto é salvo. Por isso a migration não tem `AUTO_INCREMENT` nem `DEFAULT` no `id`.

**`@Column(nullable = false)`**
Configura a coluna. Com `nullable = false`, o Hibernate entende que a coluna não aceita `NULL`. Atenção: ele só barra `null`; um texto vazio (`""`) passa, e por isso existe também o `@NotBlank`.

**`@NotBlank`**
Anotação de validação (Jakarta Validation) que rejeita `null`, texto vazio e texto só com espaços. É conferida ao salvar a entidade.

**`@NoArgsConstructor(access = AccessLevel.PROTECTED)` (Lombok)**
Gera um construtor sem argumentos com visibilidade `protected`. O Hibernate precisa dele para criar o objeto ao carregar do banco. A especificação exige `public` ou `protected`; `private` quebra os proxies LAZY.

**`@Getter` (Lombok)**
Gera os métodos `getId()` e `getName()` em tempo de compilação.

**Lombok**
Biblioteca que gera código repetitivo (getters, construtores) por anotações, durante a compilação.

**Field access**
O Hibernate lê e escreve diretamente nos campos (porque o `@Id` está no campo, e não no getter). Por isso ele não precisa de setters, e por isso o `validatedName` não roda quando o Hibernate carrega o objeto do banco.

**Estratégia de nomes (naming strategy)**
Regra que converte nomes de classes e atributos em nomes de tabelas e colunas. O Spring Boot usa a `CamelCaseToUnderscoresNamingStrategy`: converte `camelCase` em `snake_case` e deixa tudo em minúsculas (`ChampionshipEdition` vira `championship_edition`). No MySQL em Linux, nomes de tabela diferenciam maiúsculas de minúsculas, então escrever `Championship_Edition` na migration não casaria com o que o Hibernate procura.

**`spring.jpa.hibernate.ddl-auto`**
Propriedade que diz o que o Hibernate faz com o esquema ao subir:

| Valor | O que faz |
|---|---|
| `none` | Não faz nada (padrão com banco real) |
| `validate` | Confere se as entidades batem com as tabelas e derruba a aplicação se não baterem |
| `update` | Altera o esquema para acomodar as entidades (arriscado) |
| `create` | Apaga e recria o esquema toda vez |
| `create-drop` | Cria ao subir e apaga ao encerrar |

**`validate`**
O modo escolhido para o projeto. Confere a estrutura (tabela, colunas e tipos), mas não o tamanho nem o `NOT NULL`.

**Proxy LAZY**
Quando o Hibernate carrega um objeto de forma preguiçosa (LAZY), ele pode entregar um "objeto casca": uma subclasse gerada em tempo de execução, com os campos vazios, que só busca os dados no banco quando alguém usa o objeto. Isso explica duas decisões: `instanceof` (e não `getClass()`) no `equals`, e `getId()` (e não `other.id`) para ler o id do outro objeto.

**Estados de uma entidade (transient e persistent)**
Um objeto recém-criado com `new` ainda não existe no banco (transient) e seu `id` é `null`. Depois de salvo (persistent), ele tem `id`. Essa mudança de `null` para UUID é a raiz dos cuidados com `equals` e `hashCode`.

### 7.2 Banco de dados e migrations

**Migration**
Um arquivo que descreve uma mudança no banco (por exemplo, criar uma tabela). As migrations ficam versionadas no repositório e rodam em ordem, de modo que qualquer pessoa (ou servidor) chega ao mesmo esquema.

**Flyway**
Ferramenta que executa as migrations e registra quais já rodaram. Na subida da aplicação, ele aplica as que ainda estão pendentes.

**Padrão de nome do Flyway: `V<VERSÃO>__<DESCRIÇÃO>.sql`**
`V` maiúsculo, o número da versão, **dois** underscores e a descrição com palavras separadas por underscore. Exemplo: `V1__create_organizers_table.sql`. Um nome fora do padrão é ignorado em silêncio. A pasta padrão no Spring Boot é `src/main/resources/db/migration`.

**`flyway_schema_history`**
Tabela criada pelo próprio Flyway para registrar cada migration aplicada: versão, descrição, quando rodou, se deu certo e o checksum.

**Checksum**
Um número calculado a partir do conteúdo do arquivo da migration. O Flyway guarda o checksum de cada migration aplicada e o compara com o arquivo atual. Se você editar uma migration já aplicada, o checksum muda e a aplicação não sobe.

**Regra de ouro das migrations**
Não edite uma migration depois de aplicada. A correção vai numa nova versão (`V2__...`). Em desenvolvimento, se não importar perder os dados, também dá para recriar o banco do zero.

**SQL (`CREATE TABLE`)**
Comando que cria uma tabela com suas colunas e restrições.

**`BINARY(16)`**
Tipo que guarda exatamente 16 bytes. Um UUID tem 128 bits, ou seja, 16 bytes. É o tipo que o Hibernate espera por padrão para `UUID` no MySQL.

**`VARCHAR(255)`**
Texto de tamanho variável com no máximo 255 caracteres. É o tamanho que o Hibernate assume para um `String` sem `length` declarado.

**`NOT NULL`**
Restrição que impede a coluna de aceitar `NULL`.

**`PRIMARY KEY`**
Restrição que identifica cada linha de forma única (e implica `NOT NULL`).

**UUID**
Identificador universal de 128 bits, normalmente escrito como texto de 36 caracteres (por exemplo, `550e8400-e29b-41d4-a716-446655440000`). Pode ser guardado como texto (36 caracteres) ou como binário (16 bytes). A forma binária ocupa menos espaço, mas exige conversão para ler a olho nu.

### 7.3 `equals`, `hashCode` e coleções

**`equals`**
Método que responde "este objeto representa a mesma coisa que aquele?". Por padrão, o Java compara se são o mesmíssimo objeto na memória; sobrescrevemos para comparar pelo `id`.

**Contrato do `equals`**
O `equals` precisa ser: **reflexivo** (`x.equals(x)` é sempre `true`), **simétrico** (se `a.equals(b)` então `b.equals(a)`), **transitivo** (se `a` é igual a `b` e `b` a `c`, então `a` é igual a `c`), **consistente** (o resultado não muda sem mudança nos dados) e `x.equals(null)` é sempre `false`.

**`hashCode`**
Método que devolve um número (`int`) usado por coleções como `HashSet` e `HashMap` para decidir em qual "balde" guardar um objeto.

**Contrato do `hashCode`**
Se `a.equals(b)` é `true`, `a` e `b` precisam ter o mesmo `hashCode`. O contrário não é obrigatório: objetos diferentes podem ter o mesmo hash (isso se chama colisão).

**`HashSet`**
Coleção sem elementos repetidos que usa o `hashCode` para achar o balde certo e o `equals` para comparar dentro do balde.

**Balde (bucket) e colisão**
O `HashSet` organiza os elementos em baldes numerados pelo hash. Se muitos elementos têm o mesmo hash, todos caem no mesmo balde e a busca precisa comparar um por um (mais lenta). Com poucos organizadores, o custo é irrelevante.

**Por que o `hashCode` não usa o `id`**
O `id` muda de `null` para um UUID no `save`. Um objeto colocado num `HashSet` antes do `save` ficaria no balde do hash antigo e o `contains` o procuraria no balde novo, sem achá-lo.

**Literal de classe (`Organizer.class`)**
Forma de se referir à classe `Organizer` escrevendo o nome diretamente, sem precisar de um objeto. Ao contrário de `getClass()`, vale igual para o objeto real e para o proxy.

**`getClass()`**
Método que devolve a classe real do objeto. No proxy, devolve a subclasse gerada pelo Hibernate, que é diferente de `Organizer`.

**`instanceof` com pattern matching (`o instanceof Organizer other`)**
Testa se `o` é uma `Organizer` (ou subclasse) e, se for, já cria a variável `other` do tipo `Organizer`. Evita a conversão manual (cast).

### 7.4 Ambiente e ferramentas

**Docker Compose (`compose.yml`)**
Arquivo que descreve os serviços de apoio, no caso o MySQL em contêiner. Com `spring-boot-docker-compose`, a aplicação sobe o banco e se conecta a ele por conta própria.

**Painel Database do IntelliJ**
Janela do IntelliJ que se conecta ao banco e mostra tabelas, colunas e tipos. Foi usada para conferir que `organizers` tem `id binary(16)` e `name varchar(255)`.

**Aviso do Flyway no IntelliJ ("Create Flyway diff changes")**
O IntelliJ avisava que a tabela `organizers` não existia em nenhuma migration. O aviso é uma inspeção de banco, não um erro de compilação, e some depois que a migration existe.

**Tomcat / porta 8080**
O servidor web embutido que o `spring-boot-starter-webmvc` traz. Sobe na porta 8080, e é o que mantém a aplicação de pé.

**`spring.jpa.open-in-view` (para estudar)**
O log mostrou um `WARN` sobre essa propriedade. Por padrão, o Spring mantém a conexão do JPA aberta durante toda a requisição web, inclusive ao montar a resposta, o que pode esconder carregamentos LAZY e segurar conexões. Não é para mexer agora; é um assunto a retomar quando chegarem os controllers.

---

## 8. Pendências e próximos passos (etapa 3)

- **Item 4:** definir os nomes em inglês das outras 6 entidades (a `Organizer` já está em inglês) e o que isso muda nas tabelas e nas migrations.
- Definir a ordem das demais entidades e criar uma migration por entidade (`V2__...`, `V3__...`).
- Nomes das exceções (ficam para a etapa de regras de negócio).
- A etapa continua sendo a 3: sem adiantar para regras de negócio.

---

## 9. Sugestão de commit

```
feat: add Organizer table mapping, equals/hashCode and V1 migration
```
