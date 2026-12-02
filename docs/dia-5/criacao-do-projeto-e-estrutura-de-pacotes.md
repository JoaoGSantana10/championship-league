# Criação do projeto e estrutura de pacotes — Dia 5 (02/12/2026)

> Etapa 2 do projeto: **Criar o projeto** (Spring Initializr, dependências e estrutura de pacotes).
> A etapa 1 (planejamento e modelagem) foi concluída no dia 4. Hoje não foram implementadas regras de negócio; o foco
> foi a configuração do projeto e as decisões de arquitetura.

## 1. Configuração do projeto

| Campo | Valor | Observação |
|---|---|---|
| Build | Gradle - Groovy | O wrapper do repositório usa Gradle 9.9.3, dentro da faixa aceita pelo Spring Boot 4.2 (8.14 ou superior e qualquer 9.x) |
| Linguagem | Java | |
| Java | 25 (Amazon Corretto 25.0.4) | |
| Spring Boot | 4.2.0 | Versão final, lançada em 19/11/2026 |
| Packaging | Jar | Adequado para distribuição; o servidor embutido será incluído ao adicionar Spring Web |
| Configuration | Properties | `application.properties` |
| Group | `com.github.joaogsantana10` | Domínio invertido: `github.com/JoaoGSantana10`, em minúsculas |
| Artifact | `championship-league` | Identificador do build e nome do `.jar` |
| Name | `championship-league` | Nome de exibição, igual ao Artifact |
| Package name | `com.github.joaogsantana10.championshipleague` | O hífen é removido |

### O que cada campo significa

- **Group:** identifica o dono do projeto; por convenção, é um domínio ao contrário.
- **Artifact:** identificador do build e nome do `.jar` gerado.
- **Name:** nome de exibição, normalmente igual ao Artifact.
- **Package name:** pacote raiz do código Java, montado a partir do Group e do Artifact.

### Por que o Package name não tem hífen

Em Java, o hífen é o operador de subtração, então `championship-league` não é um identificador válido. Por isso, o
Package name fica todo junto. Pacotes Java usam letras minúsculas por convenção: `championshipleague`, não
`championship_league`.

### Onde o projeto foi criado

O IntelliJ monta a pasta final como **Location + / + Name**. Para o projeto nascer direto dentro do repositório
existente, o Location ficou em `~/Documentos/GitHub` e o Name em `championship-league`, resultando em
`~/Documentos/GitHub/championship-league`, sem uma pasta repetida no final.

- **Create Git repository** ficou desmarcada, porque o repositório já existia.
- O aviso de "pasta não está vazia" era esperado: o repositório já tinha documentação e o README.
- Não houve conflito com o README; o Initializr gera um `HELP.md`, não um README.

## 2. Dependências

Nenhuma dependência funcional adicional (como Web ou JPA) foi selecionada no Initializr. O build gerado ainda inclui o
starter básico do Spring Boot e as dependências de teste, conforme `build.gradle`. A decisão é adicionar as dependências
de cada funcionalidade conforme a etapa exigir.

Isso mantém o build enxuto e dá um motivo para cada dependência. O custo é lembrar de incluir o necessário em cada etapa;
uma dependência esquecida aparece como erro de compilação ou inicialização.

**Planejado para a etapa 3 (Entidades e persistência):**

- `spring-boot-starter-data-jpa`, que traz Hibernate, Spring Data JPA (`JpaRepository`) e suporte a `@Transactional`.
  As anotações de mapeamento (`@Entity`, `@Id`, `@ManyToOne`) vêm do **Jakarta Persistence**, não do Spring.
- Driver do banco com `runtimeOnly`, pois o código não precisa dele para compilar, mas a aplicação precisa dele para
  conectar ao banco.

**Banco escolhido: MySQL.** Ele garante as regras de unicidade do modelo (par time + edição na inscrição e inscrição
única na classificação) e já é familiar. Com UUID como identificador, o Hibernate costuma armazená-lo como `BINARY(16)`
no MySQL, então a consulta direta à tabela pode exibir os bytes.

**Planejado para etapas seguintes:** segurança (etapa 6), testes e documentação (etapa 7), conforme as etapas definidas.

## 3. Arquitetura: Clean Architecture em versão pragmática

### Pastas principais

Dentro do pacote raiz, o código se divide em `domain`, `application` e `infrastructure`:

```text
domain  <--  application  <--  infrastructure
(centro)                          (borda)
```

**Regra de dependência:** as setas apontam para dentro. `infrastructure` pode importar de `application` e `domain`, e
`application` pode importar de `domain`, mas nunca o contrário. Assim, as regras de negócio não precisam conhecer MySQL,
Spring Web ou HTTP.

### Decisão: versão pragmática (anotações do JPA no domínio)

Foram comparadas duas formas de lidar com a persistência:

- **Padrão puro:** classe de domínio sem anotações, entidade JPA separada e mapper. Para sete entidades, isso criaria
  cerca de 28 classes e faria cada mudança no modelo passar por três lugares. O mapeamento dos relacionamentos (por
  exemplo, `Jogo` com `Edicao` e dois `Time`) seria a parte mais trabalhosa.
- **Padrão pragmático (escolhido):** as anotações do JPA ficam diretamente na classe de domínio. Uma classe por entidade
  (sete), sem mapper, mantendo as três pastas da Clean Architecture.

O objetivo é praticar Spring Boot ao longo de 100 dias, e o padrão puro já foi usado em projetos anteriores. Se uma
regra complexa exigir isolamento no futuro, é possível extrair apenas aquela entidade para um modelo separado. Fazer o
inverso — começar com o padrão puro e simplificar depois — desperdiçaria mais trabalho.

Custo aceito: `domain` passa a depender do Jakarta Persistence.

### O que fica em cada pasta

| Pasta | Conteúdo |
|---|---|
| `domain` | As sete entidades (`Jogo`, `Campeonato`, `Time`, `Organizador`, `Classificacao`, `Inscricao` e `Edicao`) e as interfaces dos repositórios |
| `application` | Serviços e casos de uso (como `InscricaoService`), exceções (não encontrado, sem permissão e conflito) e DTOs de entrada e saída |
| `infrastructure` | Controllers e `@ExceptionHandler`, na subpasta `http` |

### Raciocínio por trás de cada decisão

**Interfaces dos repositórios no `domain`.** O `InscricaoService` (em `application`) recebe o `ClassificacaoRepository`
por construtor. Se o repositório ficasse em `infrastructure`, `application` importaria algo de fora, quebrando a regra
de dependência. Com a interface em `domain`, `application` importa de dentro. Isso é inversão de dependência.

**Repositórios estendendo `JpaRepository` (opção A).** Duas opções foram avaliadas:

- **A (escolhida):** a interface do repositório em `domain` estende `JpaRepository`. Não gera nenhuma classe a mais, mas
  `domain` importa o Spring Data.
- **B:** `domain` tem uma interface simples, sem Spring; `infrastructure` tem o `JpaRepository` e uma classe que liga os
  dois. É mais limpa, porém gera mais classes.

A opção A é coerente com a decisão pragmática: aceita-se um import do framework em `domain` para evitar classes extras.
O motivo é o pragmatismo — não o fato de as anotações JPA virem do Spring: `@Entity` e similares são do Jakarta
Persistence, enquanto `JpaRepository` é do Spring Data.

**Exceções em `application`.** São lançadas pelos serviços, então ficam junto deles.

**`@ExceptionHandler` em `infrastructure/http`.** Ele transforma exceções em respostas HTTP (404, 403 e 409, com
mensagem), usando tipos do Spring Web. Importa as exceções de `application` (de fora para dentro), e as exceções não
conhecem o handler. Assim, `application` não precisa saber que HTTP existe.

**DTOs em `application`, em `dto/input` e `dto/output`** (por exemplo, `InscricaoInput` e `InscricaoOutput`). O
controller em `infrastructure` importa os DTOs de `application`. Um benefício dos DTOs de saída é devolver o Output em
vez da entidade JPA, evitando expor campos indesejados e problemas com relacionamentos carregados do banco.

**Controllers em `infrastructure/http`.** Lidam com HTTP, então ficam na borda.

## 4. Estrutura de pastas criada

```text
src/main/java/com/github/joaogsantana10/championshipleague/
├── ChampionshipLeagueApplication.java
├── application/
│   ├── dto/
│   │   ├── input/        (.gitkeep)
│   │   └── output/       (.gitkeep)
│   ├── exceptions/       (.gitkeep)
│   ├── service/          (.gitkeep)
│   └── usecase/          (.gitkeep)
├── domain/               (.gitkeep)
└── infrastructure/
    └── http/             (.gitkeep)
```

- `ChampionshipLeagueApplication`, gerada pelo Initializr, fica no pacote raiz.
- A pasta `DTOs` foi renomeada para `dto`, porque pacotes Java usam letras minúsculas. O recurso *Rename* do IntelliJ
  (`Shift+F6`) atualizou as referências.
- O IntelliJ mostra `infrastructure.http` numa linha só porque `infrastructure` tem um único filho; na prática, `http`
  fica dentro de `infrastructure`.
- Os arquivos `.gitkeep` mantêm as pastas vazias no Git. Quando a primeira classe real chegar em cada pasta, o `.gitkeep`
  correspondente pode ser apagado.

## 5. Pontos de atenção para o commit do dia 5

- O `.gitignore` gerado ignora `build/`, `.gradle/` e `.idea/`, que não devem ser commitados.
- Os `.gitkeep` são arquivos novos necessários para o Git rastrear pastas ainda vazias.
- O `.gitignore` também ignora `HELP.md`. Embora o Initializr o gere, ele não faz parte dos arquivos commitados.
- Antes do commit, conferir o `git status` e verificar se só entram os arquivos esperados: esqueleto do projeto
  (`build.gradle`, `gradlew`, `gradlew.bat`, `gradle/`, `settings.gradle`, `src/`, `.gitignore`, `.gitattributes`),
  `.gitkeep` e este documento em `docs/dia-5`.

## 6. Decisões do dia 5 (resumo)

1. Gradle - Groovy, Java 25, Spring Boot 4.2.0, Jar e Properties.
2. Group `com.github.joaogsantana10`; Artifact `championship-league`; Package name sem hífen e em minúsculas.
3. Projeto criado direto na pasta do repositório, sem criar um novo repositório Git.
4. Nenhuma dependência funcional adicional foi selecionada no Initializr; o starter básico e as dependências de teste
   permanecem no build gerado.
5. Banco: MySQL. Starter JPA e driver entram na etapa 3.
6. Estrutura em `domain`, `application` e `infrastructure` (Clean Architecture).
7. Versão pragmática: anotações do JPA nas classes de domínio, sem entidade JPA separada nem mapper.
8. Interfaces dos repositórios em `domain`, estendendo `JpaRepository` (opção A).
9. Serviços, casos de uso, exceções e DTOs em `application`; controllers e `@ExceptionHandler` em
   `infrastructure/http`.
10. `.gitkeep` nas pastas vazias para o Git rastreá-las.

## 7. Próximos passos

- Etapa 3: **Entidades e persistência** (JPA, repositórios e migrations), começando pela adição do starter JPA e do
  driver do MySQL ao `build.gradle`.
