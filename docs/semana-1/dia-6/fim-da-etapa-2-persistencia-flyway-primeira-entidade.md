# Dia 6 (03/12/2026): fim da etapa 2, persistência, Flyway e a primeira entidade

> Projeto: **championship-league**
> Etapas trabalhadas: **2 (Criar o projeto)** concluída e **3 (Entidades e persistência)** em andamento.

Este documento registra o que foi feito no dia 6, explica os termos técnicos que apareceram e deixa claro o que ficou em aberto para o dia 7.

---

## 1. Resumo do dia

- Fechou a etapa 2: a aplicação agora sobe e **fica de pé** (o starter web mantém o servidor ativo).
- Começou a etapa 3: adicionou **JPA** e o **driver do MySQL**, subiu um MySQL com **Docker Compose** e configurou a conexão.
- Descobriu, por experimento, **quem manda na conexão** quando o suporte ao Docker Compose está ativo.
- Estudou duas fontes de configuração externas (**variáveis de ambiente** e **configtree**) e decidiu **adiar** a remoção da senha do `application.properties` para a etapa 6.
- Adicionou o **Flyway** (migrations) e decidiu que o `ddl-auto` será `validate`.
- Adicionou o **Lombok** e escreveu a primeira entidade: **`Organizer`**.
- Decidiu manter **`UUID` simples** como identificador (e não um record de id próprio).
- Decidiu escrever o código em **inglês** (classes e atributos).

---

## 2. Etapa 2 concluída: a aplicação que fica de pé

### O que aconteceu
A aplicação compilava e terminava logo em seguida. Isso é normal: sem nenhuma dependência que mantenha um processo ativo, o Spring Boot inicia, executa e encerra.

### A decisão
Adicionar o starter web para fechar a etapa 2 com uma aplicação que sobe e permanece no ar.

```groovy
implementation 'org.springframework.boot:spring-boot-starter-webmvc'
```

Ao rodar, o Tomcat subiu na porta 8080 e o navegador respondeu **404**. Isso confirma que o servidor está de pé; o 404 só significa que ainda não existe nenhum controller.

### Termos
- **Starter**: um pacote de dependências do Spring Boot que já traz tudo o que uma funcionalidade precisa e a configuração automática dela.
- **Servidor embutido (Tomcat)**: o servidor web vem dentro da aplicação. É ele que mantém o processo ativo, esperando requisições.
- **404**: resposta HTTP "não encontrado". Aqui é o resultado esperado, pois nenhuma rota foi criada.
- **Commit `build:`**: convenção escolhida para commits que mexem só em dependências do `build.gradle`, por não serem funcionalidade (`feat:`) nem manutenção geral (`chore:`).

---

## 3. Etapa 3: a camada de persistência

### 3.1. JPA, Hibernate e o driver

```groovy
implementation 'org.springframework.boot:spring-boot-starter-data-jpa'
runtimeOnly 'com.mysql:mysql-connector-j'
```

Rodando sem configuração, a aplicação **falhou** por não ter URL de banco: o Spring Boot percebeu que havia JPA e tentou criar a conexão, mas não sabia com qual banco falar.

| Termo | O que é |
|---|---|
| **ORM** | Técnica que mapeia classes Java para tabelas do banco, para você trabalhar com objetos em vez de escrever SQL à mão. |
| **JPA** | A **especificação** (o contrato) de ORM em Java. Define anotações como `@Entity` e `@Id`. Sozinha não executa nada. |
| **Hibernate** | A **implementação** do JPA que o Spring Boot usa. É ele que de fato lê as anotações e gera/executa o SQL. |
| **JDBC** | API padrão do Java para conversar com bancos de dados. |
| **Driver** | A implementação do JDBC para um banco específico. Aqui, o `mysql-connector-j`. |
| **`runtimeOnly`** | A dependência não é necessária para compilar o seu código, só para executar. |
| **Dialect (`MySQLDialect`)** | A "tradução" que o Hibernate usa para gerar o SQL no sabor correto do banco. |

### 3.2. O banco com Docker Compose

Foi criado o `compose.yml` na raiz do projeto, com um serviço `database`:

- imagem `mysql:9.7`;
- banco `championship_league`, usuário e senha `app`;
- porta `3307:3306` (a porta 3307 do seu computador aponta para a 3306 do container);
- volume `championship_league_data`;
- `healthcheck` com `mysqladmin ping`.

| Termo | O que é |
|---|---|
| **Docker Compose** | Ferramenta que descreve e sobe um ou mais containers a partir de um arquivo (`compose.yml`). |
| **Container** | Um processo isolado, empacotado com tudo o que precisa (aqui, o MySQL). |
| **Mapeamento de porta `3307:3306`** | `porta-do-seu-computador:porta-dentro-do-container`. Usar 3307 evita conflito com um MySQL instalado localmente na 3306. |
| **Volume** | Armazenamento que sobrevive à remoção do container. Sem ele, os dados do banco somem quando o container é recriado. |
| **Healthcheck** | Um teste periódico que informa se o serviço está realmente pronto. O `mysqladmin ping` pergunta ao MySQL se ele responde. |

### 3.3. A conexão no `application.properties`

```properties
spring.datasource.url=jdbc:mysql://localhost:3307/championship_league
spring.datasource.username=app
spring.datasource.password=app
spring.datasource.driver-class-name=com.mysql.cj.jdbc.Driver
```

Um erro corrigido no caminho: o prefixo estava `championship_league.datasource`, e o IntelliJ marcou avisos. O prefixo correto é `spring.datasource`. Moral: propriedades do Spring têm **nomes fixos**; um prefixo errado é simplesmente ignorado.

Os logs confirmaram a conexão real:
- **HikariPool**: o *connection pool*. Em vez de abrir e fechar uma conexão a cada consulta (caro), a aplicação mantém um conjunto de conexões prontas e as reutiliza.
- **MySQLDialect** e versão `9.7.4`: o Hibernate reconheceu o banco.

### 3.4. O experimento: quem manda na conexão?

A dependência do Docker Compose estava com o nome errado. O correto é:

```groovy
developmentOnly 'org.springframework.boot:spring-boot-docker-compose'
```

(sem a palavra `starter`). Em seguida você testou colocando uma **porta errada (3999)** no `application.properties`. Resultado: a aplicação subiu normalmente usando a **3307**, e o log mostrou `DockerComposeLifecycleManager` lendo o `compose.yml`.

**Conclusão:** com o suporte ao Docker Compose ativo, as informações de conexão vêm **do `compose.yml`** e tomam o lugar das linhas `spring.datasource.*`.

| Termo | O que é |
|---|---|
| **`developmentOnly`** | A dependência só existe ao rodar em desenvolvimento, e não entra no pacote final. |
| **Suporte ao Docker Compose do Spring Boot** | Ao iniciar a aplicação, o Spring Boot lê o `compose.yml`, usa os serviços dele e descobre sozinho os dados de conexão. |

> Atenção: isso significa que as linhas de `spring.datasource.*` hoje ficam como **reserva** (por exemplo, para rodar sem o suporte ao Compose). Vale lembrar disso quando alguém "mudar a porta" e nada acontecer.

---

## 4. Segredos e configuração externa (e por que adiamos)

### 4.1. O problema
O `application.properties` tem `usuário=app` e `senha=app` escritos em texto e vai para o GitHub. Para este momento, **não é um segredo real**: protege só um MySQL local, num container, sem dados reais.

### 4.2. As duas fontes estudadas

**Variáveis de ambiente.** O Spring converte o nome da propriedade em nome de variável pelo *relaxed binding*: pontos viram `_` e tudo fica em maiúsculas. Então `spring.datasource.password` vira `SPRING_DATASOURCE_PASSWORD`.
Pela **ordem de precedência** do Spring Boot, uma variável de ambiente vence o valor escrito no `application.properties`.
Limitação: o ambiente de um processo pode ser exposto (ferramentas de inspeção de processo, `docker inspect`, logs de depuração).

**Configtree.** O Spring lê um **diretório**: cada **arquivo** vira uma propriedade. O **nome do arquivo** é o nome da propriedade; o **conteúdo** é o valor (só o valor, sem `chave=`).
- `/run/secrets/spring.datasource.password` (com `app` dentro) vira `spring.datasource.password`.
- Subdiretórios também funcionam: `/run/secrets/spring/datasource/password` dá o mesmo resultado, pois as barras viram pontos.
- O Docker monta cada segredo como um arquivo direto em `/run/secrets/`, então o formato com pontos no nome é o que casa com ele.

```properties
spring.config.import=optional:configtree:/run/secrets/
```

- A **barra no final** do caminho é obrigatória.
- Sem o `optional:`, a aplicação **falha** se o diretório não existir (o que é o caso na sua máquina hoje).
- Com o `optional:`, ela segue sem o diretório. É cômodo em desenvolvimento, mas **em produção pode esconder** uma falha na montagem dos segredos: o erro só aparece depois, como falha de autenticação no banco.

### 4.3. A decisão: como vai mudar na etapa 6 (e na 9)

- **Agora (etapa 3):** manter `app/app` no `application.properties` e no `compose.yml`. É dado de desenvolvimento local.
- **Etapa 6 (Segurança):** aparece o primeiro segredo de verdade, a **chave de assinatura do JWT**. Nessa etapa:
  - a senha do banco e a chave do JWT saem do código e passam a vir de **variáveis de ambiente** (`SPRING_DATASOURCE_PASSWORD`, e uma variável para a chave do JWT);
  - o `application.properties` fica só com configurações que não são segredo;
  - o `compose.yml` deixa de ter a senha escrita: ele passa a ler os valores de um arquivo `.env` **que entra no `.gitignore`**, com um `.env.example` (sem valores reais) versionado para documentar.
- **Etapa 9 (Deploy):** o projeto roda em container, com um banco de produção. Aí entra o **configtree com segredos do Docker**, montados em `/run/secrets/`, e o `optional:` deve ser reavaliado (sem ele, falhar cedo se o segredo não for montado).

Condição que mantém tudo isso seguro: **a senha `app` nunca pode ser reaproveitada em nenhum ambiente real**.

---

## 5. Flyway: migrations e a regra do esquema

```groovy
implementation 'org.springframework.boot:spring-boot-starter-flyway'
implementation 'org.flywaydb:flyway-mysql'
```

Sem versão fixa de propósito: o Spring Boot gerencia a versão (BOM) e evita descompasso entre os módulos. No Spring Boot 4 existe um starter próprio para o Flyway.

| Termo | O que é |
|---|---|
| **Migration** | Script versionado (por exemplo, em `src/main/resources/db/migration`) que descreve uma mudança no banco, aplicada na ordem. |
| **Flyway** | Ferramenta que executa as migrations e guarda o histórico do que já rodou. |
| **`flyway_schema_history`** | Tabela que o Flyway cria no banco para registrar as migrations executadas. Ela foi criada mesmo sem nenhuma migration. |
| **Checksum** | "Impressão digital" do conteúdo de cada migration, guardada nessa tabela. Serve para detectar se um arquivo já aplicado foi **editado**. |
| **`flyway-mysql`** | Módulo com o suporte específico ao MySQL. |

**Regra de ouro:** nunca edite uma migration já aplicada. O checksum deixa de bater e o Flyway se recusa a continuar. Para mudar algo, crie uma **nova** migration.

### Teste feito
Subiu a aplicação com o Flyway e **sem nenhuma migration**: ela ficou de pé, com avisos nos logs dizendo que não havia migrations, e criou a `flyway_schema_history`.

### `ddl-auto = validate`
O Hibernate pode criar ou alterar tabelas sozinho, controlado por `spring.jpa.hibernate.ddl-auto`. Se não for definido, o Spring Boot usa um padrão que depende do banco (`none` para bancos como o MySQL, `create-drop` para bancos embutidos). **Decisão:** definir explicitamente `validate`, para não depender do padrão.

- **`validate`**: na inicialização, o Hibernate **confere** se as tabelas existentes batem com as entidades e **não altera nada**.
- Quem manda no esquema do banco são as **migrations**; o Hibernate só confere.
- O `validate` olha em **uma direção**: entidade sem tabela faz a aplicação falhar; tabela sem entidade não faz nada.

### Ordem de trabalho escolhida
Começar pelas **entidades**, e tratar **cada entidade e a migration dela como um par**, uma de cada vez. O erro do `validate` serve de lembrete para escrever a migration. Começar pela entidade sem dependências: **`Organizer`** (também poderiam ser Campeonato e Time).

---

## 6. A primeira entidade: `Organizer`

### 6.1. Lombok

```groovy
id 'io.freefair.lombok' version '9.8.3'
```

O **Lombok** gera código repetitivo (construtores, getters, setters) por **anotações** processadas durante a compilação. O plugin `io.freefair.lombok` configura sozinho as duas peças que o Lombok costuma exigir no Gradle: `compileOnly` (para compilar) e `annotationProcessor` (para processar as anotações). No Gradle com **Groovy**, o plugin se declara com aspas simples e sem parênteses.

### 6.2. O estado atual da classe

```java
@Entity
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Getter
public class Organizer {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Setter
    @Column(nullable = false)
    private String name;

    public Organizer(String name) {
        this.name = name;
    }
}
```

### 6.3. Decisões e o porquê

**Identificador `UUID` simples, gerado pelo Hibernate.**
Foi considerado um *record* de id próprio (`OrganizerId`) para o compilador impedir que o id de uma entidade seja usado no lugar do de outra. Foi descartado por ora: exigiria um tipo de id por entidade (7 ao todo), mapeamento extra no JPA e mudaria os repositórios. Fica como evolução futura. `@GeneratedValue(strategy = GenerationType.UUID)` faz o Hibernate gerar o `UUID` ao salvar, então o `id` de um objeto novo é `null` até ser salvo.

**Construtor sem argumentos `protected`.**
O JPA precisa criar o objeto sozinho ao ler do banco, então exige um construtor sem argumentos **`public` ou `protected`**. `private` não atende a especificação e quebra os **proxies `LAZY`**: para carregar dados sob demanda, o Hibernate cria uma **subclasse gerada em tempo de execução**, e uma subclasse não enxerga um construtor `private`. Com `protected`, o resto do código (em outros pacotes) não consegue criar um `Organizer` vazio. Observação: em Java, `protected` também libera o acesso a classes do **mesmo pacote** (aqui, o `domain`).

**Construtor público só com `name`.**
O `id` é gerado pelo banco, então quem chama não deve escolher o `id`. O `@AllArgsConstructor` foi removido por permitir isso.

**Getters nos dois campos, setter só no `name`.**
O `id` não deve poder ser trocado. O `name` pode ser corrigido (por exemplo, erro de digitação). O Hibernate **não depende de getters nem setters**: como o `@Id` está no **campo**, o Hibernate usa **field access** (lê e escreve direto nos campos). Se a anotação estivesse num método, seria *property access*. Os getters e setters existem só para o seu código.

**`@Column(nullable = false)`.**
Declara que a coluna `name` é obrigatória. É a última barreira, dentro do banco.

**Nomes em inglês.**
Classes e atributos em inglês (por exemplo, `Organizer`, `name`). Os nomes em inglês das outras seis entidades ainda precisam ser definidos (Campeonato, Time, Edição, Inscrição, Classificação, Jogo).

---

## 7. O que ficou em aberto (ponto de partida do dia 7)

1. **Onde validar o `name`** (não nulo, não vazio). Opções: só no Service, ou na própria entidade (no construtor **e** no setter). Argumento levantado: o construtor é público e o `setName` existe, então uma validação só no Service não protege o objeto em todos os caminhos. Para decidir, escolher um **critério** que separe o que vai na entidade (depende só dos dados do próprio objeto) do que vai no Service (precisa de contexto externo, como banco ou outras entidades). Se adotar a divisão, a regra `rodada >= 1` e a de mandante diferente de visitante do `Jogo` também mudariam de lugar, e os docs da etapa 1 precisam ser ajustados.
2. **Nome da tabela** do `Organizer` (seguindo o padrão do projeto, agora em inglês) e se vale definir com `@Table`.
3. **`equals` e `hashCode` por `id`.** Cuidado com o `id` nulo de um objeto ainda não salvo.
4. **Migration do `Organizer`**, e decidir como guardar o `UUID` no MySQL.
5. **Nomes em inglês** das outras seis entidades e a **ordem** em que serão criadas (cada uma com a sua migration).
6. Escrever `spring.jpa.hibernate.ddl-auto=validate` no `application.properties`.
7. Limpar o que sobrar antes do commit (por exemplo, imports não usados).

---

## 8. Glossário rápido

- **Anotação**: marca em Java (`@Entity`) que dá instruções a ferramentas.
- **BOM**: lista de versões compatíveis que o Spring Boot mantém; permite declarar dependências sem número de versão.
- **Connection pool**: conjunto de conexões reutilizáveis com o banco (HikariPool).
- **Field access / property access**: se o JPA lê os dados direto dos campos ou pelos getters e setters.
- **Precedência de configuração**: ordem que define qual fonte vence quando o mesmo valor aparece em mais de um lugar.
- **Proxy `LAZY`**: objeto "substituto" que só busca os dados no banco quando você realmente os usa.
- **Relaxed binding**: regra que liga nomes como `SPRING_DATASOURCE_PASSWORD` a propriedades como `spring.datasource.password`.
