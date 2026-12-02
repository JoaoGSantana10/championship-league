# championship-league

Plataforma de ligas esportivas para organizadores criarem campeonatos, times se inscreverem, gerar calendários,
registrar resultados e acompanhar classificações.

## Arquitetura

O projeto segue uma versão pragmática da Clean Architecture, com dependências apontando para o domínio:

- `domain`: entidades e interfaces de repositório.
- `application`: serviços, casos de uso, exceções e DTOs de entrada e saída.
- `infrastructure/http`: controllers e tratamento de exceções HTTP.

O mapeamento JPA ficará diretamente nas entidades de domínio. A implementação ainda está no estágio de estrutura; as
regras de negócio e a persistência serão desenvolvidas nas próximas etapas.

## Progresso

- **Etapa 1 — Planejamento e modelagem:** concluída nos dias 1 a 4.
- **Etapa 2 — Criação do projeto:** concluída no dia 5.
- **Próxima etapa:** entidades e persistência com JPA e MySQL.

## Documentação

- [Modelagem inicial e regras do MVP — dia 1](docs/dia-1/jogo-e-regras-do-mvp.md)
- [Relacionamentos, inscrição e classificação — dia 2](docs/dia-2/relacionamentos-inscricao-classificacao.md)
- [Entidades e relacionamentos da edição — dia 3](docs/dia-3/entidades-edicao-e-relacionamentos.md)
- [Regras de inscrição e classificação — dia 3](docs/dia-3/regras-de-inscricao-e-classificacao.md)
- [Decisões de modelagem da edição — dia 3](docs/dia-3/decisoes-de-modelagem-da-edicao.md)
- [Modelo completo e revisão — dia 4](docs/dia-4/modelo-completo-e-revisao.md)
- [Criação do projeto e estrutura de pacotes — dia 5](docs/dia-5/criacao-do-projeto-e-estrutura-de-pacotes.md)

## Testes

Execute os testes com:

```bash
./gradlew test
```
