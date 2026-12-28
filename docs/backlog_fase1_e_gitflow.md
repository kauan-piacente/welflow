# Welflow — Guia de Gitflow e Backlog da Fase 1 (Issues)

Este documento organiza o fluxo profissional de **Git & GitHub** do **Welflow** e quebra a **Fase 1 (MVP)** em 11 Issues incrementais, prontas para cadastrar no GitHub e desenvolver uma branch por vez (inclusive usando o Antigravity / Gemini 4 Neon no VS Code).

---

## 1. Fluxo de Trabalho (Gitflow + Boas Práticas)

### Branches Principais (Protegidas no GitHub)
* `main` — sempre estável e pronta para produção (recebe merge apenas de `release/*` ou `hotfix/*`, com tag `v0.1.0`, `v1.0.0`, etc.).
* `develop` — branch de integração contínua da fase atual (recebe Pull Requests das branches `feature/*` e `fix/*`).

### Branches de Trabalho
* `feature/<numero-issue>-descricao-curta` (sai de `develop` → PR de volta para `develop`)
* `fix/<numero-issue>-descricao-curta` (sai de `develop` → PR de volta para `develop`)
* `release/v0.1.0` (sai de `develop` → testa e faz merge em `main` e `develop`)

### Padrão de Commits (Conventional Commits)
```text
feat(accounts): add account creation and calculated balance endpoint
fix(ingestion): handle BRL currency formatting with comma from iOS webhook
docs(api): add iOS Shortcuts setup guide
test(ledger): add integration tests for atomic transfer pairs
ci(github): configure backend and frontend test workflow
chore(infra): add docker-compose for PostgreSQL 16
```

### Ciclo Ideal para Cada Issue
1. Criar a Issue no GitHub (ex.: `#3`).
2. Atualizar `develop` e criar a branch: `git checkout -b feature/3-auth-jwt-bcrypt`.
3. Desenvolver + escrever testes automatizados.
4. Abrir **Pull Request** para `develop` usando `Closes #3` na descrição.
5. Aguardar o **GitHub Actions (CI)** ficar verde (testes Java + build/lint Vue).
6. Fazer merge (Squash or Merge Commit) e apagar a branch remota.

---

## 2. Backlog da Fase 1 (MVP) — 11 Issues Ordenadas

### Milestone: `v0.1.0 — MVP Fluxo de Caixa & Webhook iOS`

---

### Issue #1 — Bootstrap do Monorepo, Docker Compose e CI (GitHub Actions)
* **Labels:** `infra`, `ci`, `fase-1`
* **Branch:** `feature/1-setup-monorepo-ci`
* **Objetivo:** criar a estrutura base do repositório `welflow` (`backend/`, `frontend/`, `docs/`, `.github/`), `docker-compose.yml` com PostgreSQL 16, templates de Issue/PR, e workflow do GitHub Actions rodando testes Java e build Vue.
* **Critérios de Aceite:**
  - [ ] `docker compose up -d` sobe PostgreSQL 16 saudável localmente.
  - [ ] `./mvnw test` executa com sucesso no backend Java 21 + Spring Boot 3.
  - [ ] `npm run build` executa com sucesso no frontend Vue 3 + TypeScript.
  - [ ] Documentos em `docs/` commitados no repositório.
  - [ ] Workflow CI verde em Pull Request para `develop`.

---

### Issue #2 — Schema Inicial do Banco de Dados com Flyway
* **Labels:** `backend`, `database`, `fase-1`
* **Branch:** `feature/2-flyway-initial-schema`
* **Objetivo:** criar a migration `V1__initial_schema.sql` com todas as tabelas do DER (`users`, `workspaces`, `workspace_members`, `accounts`, `categories`, `transactions`, `recurring_rules`, `categorization_rules`, `webhook_tokens`), índices e constraints (`NUMERIC(19,4)`, `UNIQUE` em `idempotency_key`, `CHECK amount > 0`).
* **Critérios de Aceite:**
  - [ ] Migration aplica do zero em PostgreSQL limpo via Flyway.
  - [ ] Teste de integração com **Testcontainers (PostgreSQL)** valida que o schema sobe e respeita constraints (ex.: `amount <= 0` falha, `idempotency_key` duplicada falha).

---

### Issue #3 — Autenticação Segura (BCrypt, JWT, Refresh Token Cookie) e Workspaces
* **Labels:** `backend`, `security`, `fase-1`
* **Branch:** `feature/3-auth-jwt-workspaces`
* **Objetivo:** implementar módulo `identity` com `POST /auth/register`, `/login`, `/refresh`, `/logout`, `GET /workspaces` e filtro anti-IDOR validando pertencimento ao `workspaceId`.
* **Critérios de Aceite:**
  - [ ] Senhas salvas exclusivamente com `BCrypt` (custo 12+).
  - [ ] Ao registrar usuário, cria automaticamente workspace `PERSONAL` e categorias padrão iniciais.
  - [ ] Refresh token rotacionável em cookie `HttpOnly; Secure; SameSite=Strict`.
  - [ ] Erros padronizados em `ProblemDetail` (RFC 7807).
  - [ ] Testes automatizados cobrindo login, refresh, logout e bloqueio de acesso a workspace de outro usuário (`403 Forbidden`).

---

### Issue #4 — Gestão de Contas Bancárias e Cálculo de Saldos
* **Labels:** `backend`, `accounts`, `fase-1`
* **Branch:** `feature/4-accounts-and-balances`
* **Objetivo:** implementar `POST`, `GET` e `PATCH` de `/workspaces/{workspaceId}/accounts` com suporte a `assetBucket` (`CASH_ACCOUNT` vs `RESERVE_INVESTMENT`) e cálculo de saldo real (`initial_balance + SUM(CREDIT) - SUM(DEBIT)` em `CONFIRMED`).
* **Critérios de Aceite:**
  - [ ] Permite cadastrar Nubank, Mercado Pago (`YIELD_ACCOUNT` → `RESERVE_INVESTMENT`), Bradesco, Itaú e BB.
  - [ ] Saldo retornado usa `BigDecimal` sem perda de precisão.
  - [ ] Testes unitários e de integração validando cálculo de saldo.

---

### Issue #5 — Categorias (2 níveis) e Regras de Categorização Automática
* **Labels:** `backend`, `ledger`, `fase-1`
* **Branch:** `feature/5-categories-and-rules`
* **Objetivo:** implementar endpoints de árvore de categorias (Pai → Subcategoria) e CRUD de `categorization_rules` + serviço que recebe uma descrição (ex.: `"UBER *TRIP"`) e retorna a categoria correspondente pela maior prioridade.
* **Critérios de Aceite:**
  - [ ] Categorias suportam no máximo 2 níveis de profundidade.
  - [ ] Motor de regras faz matching *case-insensitive* respeitando `priority`.
  - [ ] Testes unitários cobrindo múltiplas regras e fallback sem categoria (`null`).

---

### Issue #6 — Transações (Receitas/Despesas) e Transferências Atômicas em Par
* **Labels:** `backend`, `ledger`, `fase-1`
* **Branch:** `feature/6-transactions-and-transfers`
* **Objetivo:** implementar criação, listagem paginada com filtros, atualização/confirmação e cancelamento/estorno de `INCOME`, `EXPENSE` e `TRANSFER` (gerando 2 lançamentos vinculados por `transfer_group_id` na mesma transação ACID).
* **Critérios de Aceite:**
  - [ ] Transferência entre contas (ex.: Itaú → Nubank) debita origem e credita destino atomicamente.
  - [ ] Cancelar uma transferência cancela automaticamente ambos os lados do par.
  - [ ] Suporte a `originalAmount` e `originalCurrency` (ex.: assinaturas de IA em `USD`).
  - [ ] Testes de integração garantindo que transferências não alteram totais de receita/despesa.

---

### Issue #7 — Contas Fixas e Assinaturas Recorrentes
* **Labels:** `backend`, `ledger`, `fase-1`
* **Branch:** `feature/7-recurring-subscriptions`
* **Objetivo:** implementar CRUD de `/recurring-rules` e rotina/serviço de geração de lançamentos `PENDING` para o mês (internet, streaming, apps, IA em BRL/USD).
* **Critérios de Aceite:**
  - [ ] Geração mensal é idempotente (rodar 2x não duplica o lançamento `PENDING` do mês).
  - [ ] Confirmar um lançamento `PENDING` de assinatura USD permite informar o valor final cobrado em BRL.
  - [ ] Testes cobrindo geração mensal, pausa e confirmação.

---

### Issue #8 — Webhook do iOS (Apple Pay Débito + Atalho Pix) e Tokens
* **Labels:** `backend`, `ingestion`, `security`, `fase-1`
* **Branch:** `feature/8-ios-webhook-ingestion`
* **Objetivo:** implementar CRUD de `webhook_tokens` (armazenando apenas hash `SHA-256`) e endpoint `POST /api/v1/ingestion/ios-webhook` com `X-Idempotency-Key`, rate limiting, sanitização de moeda PT-BR (`"R$ 45,90"` → `45.90`) e categorização automática.
* **Critérios de Aceite:**
  - [ ] Token exibido em texto puro apenas na criação e revogável a qualquer momento.
  - [ ] Reenvio com mesma `X-Idempotency-Key` retorna `200 OK` (`DUPLICATE_IGNORED`) sem duplicar gasto.
  - [ ] Sanitização testada para `"R$ 45,90"`, `"45,90"`, `"45.90"` e `"1.250,00"`.
  - [ ] Retorna `summary` pronto para notificação no iPhone.

---

### Issue #9 — Endpoint de Resumo do Dashboard Mensal
* **Labels:** `backend`, `dashboard`, `fase-1`
* **Branch:** `feature/9-dashboard-summary-api`
* **Objetivo:** implementar `GET /workspaces/{workspaceId}/dashboard/summary?month=YYYY-MM` retornando `cashAccountsTotal`, `reserveAccountsTotal`, `individualNetWorth`, saldos por banco, fluxo do mês, total de fixas/assinaturas, gastos por categoria e `uncategorizedCount`.
* **Critérios de Aceite:**
  - [ ] Mercado Pago (`RESERVE_INVESTMENT`) separado de contas correntes (`CASH_ACCOUNT`).
  - [ ] Transferências nunca inflam `confirmedIncome` ou `confirmedExpense`.
  - [ ] Testes de integração validando todos os agregados com cenário realista.

---

### Issue #10 — Frontend Vue 3 (PWA): Autenticação, Layout e Dashboard
* **Labels:** `frontend`, `pwa`, `fase-1`
* **Branch:** `feature/10-frontend-auth-dashboard`
* **Objetivo:** configurar Pinia, Vue Router, cliente HTTP (com refresh automático de JWT), manifest/service worker **PWA** (instalável no iPhone) e telas de Login, Registro e Dashboard do Welflow.
* **Critérios de Aceite:**
  - [ ] Instalável na Tela de Início do iOS (PWA).
  - [ ] Dashboard exibe Patrimônio Individual, Dinheiro em Contas vs. Reserva (Mercado Pago), saldo por banco e gastos por categoria.
  - [ ] Responsivo (desktop + mobile iOS).

---

### Issue #11 — Frontend Vue 3: Contas, Lançamento Rápido (Pix/Transferência), Assinaturas e Tokens iOS
* **Labels:** `frontend`, `fase-1`
* **Branch:** `feature/11-frontend-core-flows`
* **Objetivo:** implementar telas de Contas, Extrato com filtros + fila de *Revisão Rápida* (uncategorized), modal de Lançamento Rápido (Despesa/Receita/Transferência), Assinaturas/Contas Fixas e tela de Configurações para gerar/revogar `Webhook Token` do iPhone.
* **Critérios de Aceite:**
  - [ ] Fluxo de lançamento rápido de Pix funciona em até 3 toques no celular.
  - [ ] Tela de revisão rápida permite categorizar lançamentos vindos do webhook com 1 clique.
  - [ ] Fluxo completo validado ponta a ponta (iPhone → API → Dashboard).
