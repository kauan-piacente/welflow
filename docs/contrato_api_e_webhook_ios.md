# Welflow — Contrato da API REST e Webhook do iOS (v1)

> **Welflow** — *Your wealth in motion.*
> Este documento define o contrato entre o **Frontend (Vue 3 PWA)**, o **iPhone (iOS Atalhos)** e o **Backend (Java 21 + Spring Boot)**.

---

## 1. Convenções Gerais da API

* **Base URL:** `/api/v1`
* **Formato:** `application/json` (UTF-8).
* **Datas e horários:** ISO-8601 com fuso horário (ex.: `2026-12-27T19:30:00-03:00`).
* **Valores monetários:** enviados e retornados como número decimal exato ou string decimal (ex.: `125.90`), sempre desserializados em `BigDecimal` no Java (nunca `double`/`float`).
* **Paginação padrão:** `?page=0&size=20&sort=occurredAt,desc`
* **Formato de erros (RFC 7807 — `ProblemDetail` nativo do Spring Boot 3):**
  ```json
  {
    "type": "https://welflow.app/errors/validation-error",
    "title": "Validation Failed",
    "status": 400,
    "detail": "O campo amount deve ser maior que zero.",
    "instance": "/api/v1/workspaces/8b1e.../transactions",
    "timestamp": "2026-12-27T19:35:00-03:00",
    "errors": [
      { "field": "amount", "message": "must be greater than 0" }
    ]
  }
  ```
* **Autenticação:**
  * **Web / PWA:** Header `Authorization: Bearer <accessToken>` (JWT 15 min) + cookie `HttpOnly; Secure; SameSite=Strict` com `refreshToken`.
  * **Webhook iOS:** Header `X-Webhook-Token: <token>` + `X-Idempotency-Key: <chave-unica>`.

---

## 2. Endpoints da Fase 1 (MVP)

### 2.1. Autenticação, Workspaces e Tokens de Webhook (`identity`)

| Método | Rota | Descrição |
| :--- | :--- | :--- |
| `POST` | `/api/v1/auth/register` | Cria conta de usuário (senha com `BCrypt`), cria workspace `PERSONAL` padrão e categorias iniciais. |
| `POST` | `/api/v1/auth/login` | Autentica usuário, retorna `accessToken` e grava cookie `refresh_token`. |
| `POST` | `/api/v1/auth/refresh` | Rotaciona o `refresh_token` e retorna um novo `accessToken`. |
| `POST` | `/api/v1/auth/logout` | Revoga o `refresh_token` atual e limpa o cookie. |
| `GET` | `/api/v1/workspaces` | Lista os workspaces do usuário (`PERSONAL` e, na Fase 3, `SHARED`). |
| `POST` | `/api/v1/workspaces/{workspaceId}/webhook-tokens` | Gera um novo token para o iOS. **O token em texto puro só é exibido nesta resposta**; no banco fica apenas o hash `SHA-256`. |
| `GET` | `/api/v1/workspaces/{workspaceId}/webhook-tokens` | Lista tokens criados (nome, último uso, status), sem expor o segredo. |
| `DELETE` | `/api/v1/workspaces/{workspaceId}/webhook-tokens/{tokenId}` | Revoga o token imediatamente. |

---

### 2.2. Contas Bancárias (`accounts`)

| Método | Rota | Descrição |
| :--- | :--- | :--- |
| `POST` | `/api/v1/workspaces/{workspaceId}/accounts` | Cadastra nova conta (ex.: Nubank, Mercado Pago, Bradesco, Itaú, BB). |
| `GET` | `/api/v1/workspaces/{workspaceId}/accounts` | Lista contas com **saldo atual calculado** e `assetBucket`. |
| `PATCH` | `/api/v1/workspaces/{workspaceId}/accounts/{accountId}` | Atualiza nome, status (`isActive`) ou `assetBucket`. |

**Exemplo — `POST /api/v1/workspaces/{workspaceId}/accounts` (Mercado Pago como Reserva):**
```json
{
  "name": "Mercado Pago CDI",
  "institution": "Mercado Pago",
  "type": "YIELD_ACCOUNT",
  "assetBucket": "RESERVE_INVESTMENT",
  "currency": "BRL",
  "initialBalance": 1500.00
}
```

---

### 2.3. Categorias e Regras Automáticas (`ledger`)

| Método | Rota | Descrição |
| :--- | :--- | :--- |
| `GET` | `/api/v1/workspaces/{workspaceId}/categories` | Retorna árvore de categorias (2 níveis: Pai → Subcategorias). |
| `POST` | `/api/v1/workspaces/{workspaceId}/categories` | Cria categoria ou subcategoria (`parentId` opcional). |
| `GET` | `/api/v1/workspaces/{workspaceId}/categorization-rules` | Lista regras de categorização automática por prioridade. |
| `POST` | `/api/v1/workspaces/{workspaceId}/categorization-rules` | Cria regra (ex.: `"OPENAI"` → *Assinaturas / IA*). |
| `DELETE` | `/api/v1/workspaces/{workspaceId}/categorization-rules/{ruleId}` | Remove regra. |

---

### 2.4. Transações e Transferências (`ledger`)

| Método | Rota | Descrição |
| :--- | :--- | :--- |
| `POST` | `/api/v1/workspaces/{workspaceId}/transactions` | Registra uma Receita (`INCOME`) ou Despesa (`EXPENSE`). |
| `POST` | `/api/v1/workspaces/{workspaceId}/transfers` | Registra uma Transferência em par atômico (origem → destino). |
| `GET` | `/api/v1/workspaces/{workspaceId}/transactions` | Lista paginada com filtros (`from`, `to`, `accountId`, `categoryId`, `type`, `status`, `paymentMethod`, `uncategorizedOnly`). |
| `PATCH` | `/api/v1/workspaces/{workspaceId}/transactions/{transactionId}` | Atualiza categoria/descrição ou efetiva `PENDING` → `CONFIRMED` (ajustando valor real em BRL, se necessário). |
| `POST` | `/api/v1/workspaces/{workspaceId}/transactions/{transactionId}/cancel` | Cancela/estorna o lançamento (se for `TRANSFER`, cancela o par completo). |

**Exemplo — `POST /api/v1/workspaces/{workspaceId}/transfers` (Itaú → Nubank):**
```json
{
  "fromAccountId": "a1b2c3d4-0001-4000-8000-000000000001",
  "toAccountId": "a1b2c3d4-0002-4000-8000-000000000002",
  "amount": 2500.00,
  "description": "Transferência salário para conta principal",
  "occurredAt": "2026-12-05T09:00:00-03:00"
}
```
*Resposta (`201 Created`):* retorna o `transferGroupId` e os dois lançamentos gerados (`DEBIT` no Itaú e `CREDIT` no Nubank).

---

### 2.5. Contas Fixas e Assinaturas (`ledger`)

| Método | Rota | Descrição |
| :--- | :--- | :--- |
| `POST` | `/api/v1/workspaces/{workspaceId}/recurring-rules` | Cadastra conta fixa ou assinatura (internet, streaming, apps, IA em BRL ou USD). |
| `GET` | `/api/v1/workspaces/{workspaceId}/recurring-rules` | Lista recorrências ativas e próxima data prevista. |
| `PATCH` | `/api/v1/workspaces/{workspaceId}/recurring-rules/{ruleId}` | Edita valor, vencimento ou pausa (`isActive: false`). |
| `DELETE` | `/api/v1/workspaces/{workspaceId}/recurring-rules/{ruleId}` | Remove recorrência futura (sem apagar histórico já pago). |

**Exemplo — Assinatura de IA em USD:**
```json
{
  "accountId": "a1b2c3d4-0002-4000-8000-000000000002",
  "categoryId": "c1d2e3f4-0010-4000-8000-000000000010",
  "description": "Assinatura Ferramenta IA",
  "amount": 20.00,
  "currency": "USD",
  "frequency": "MONTHLY",
  "dayOfMonth": 15
}
```

---

### 2.6. Dashboard Mensal (`ledger` + `accounts`)

* **`GET /api/v1/workspaces/{workspaceId}/dashboard/summary?month=2026-12`**

```json
{
  "month": "2026-12",
  "patrimony": {
    "cashAccountsTotal": 3420.50,
    "reserveAccountsTotal": 1850.75,
    "individualNetWorth": 5271.25
  },
  "accounts": [
    { "id": "...", "name": "Nubank", "assetBucket": "CASH_ACCOUNT", "balance": 3120.50 },
    { "id": "...", "name": "Bradesco", "assetBucket": "CASH_ACCOUNT", "balance": 300.00 },
    { "id": "...", "name": "Mercado Pago CDI", "assetBucket": "RESERVE_INVESTMENT", "balance": 1850.75 }
  ],
  "cashFlow": {
    "confirmedIncome": 5200.00,
    "confirmedExpense": 1779.50,
    "pendingExpense": 320.00,
    "fixedAndSubscriptionsTotal": 480.00,
    "projectedEndOfMonthCash": 3100.50
  },
  "expensesByCategory": [
    { "categoryName": "Assinaturas & IA", "total": 290.00, "percentage": 16.3 },
    { "categoryName": "Alimentação", "total": 850.00, "percentage": 47.8 }
  ],
  "uncategorizedCount": 2
}
```

---

## 3. Contrato do Webhook do iOS (`ingestion`)

Um único endpoint seguro atende **tanto** a automação automática do Apple Pay (Débito) **quanto** o atalho rápido de Pix:

* **Rota:** `POST /api/v1/ingestion/ios-webhook`
* **Headers obrigatórios:**
  * `Content-Type: application/json`
  * `X-Webhook-Token: wf_live_9f8a7b6c...`
  * `X-Idempotency-Key: <chave-unica-do-evento>`

### Payload 1 — Automação Automática (Apple Pay Débito)
```json
{
  "sourceChannel": "APPLE_PAY",
  "amount": "R$ 45,90",
  "currency": "BRL",
  "merchant": "Padaria Central",
  "cardOrAccountHint": "Nubank",
  "paymentMethod": "DEBIT",
  "occurredAt": "2026-12-27T19:30:12-03:00"
}
```

### Payload 2 — Atalho Rápido de Pix (1 toque)
```json
{
  "sourceChannel": "IOS_SHORTCUT_PIX",
  "type": "EXPENSE",
  "amount": "80,00",
  "currency": "BRL",
  "merchant": "Mercado do Bairro",
  "cardOrAccountHint": "Nubank",
  "paymentMethod": "PIX",
  "occurredAt": "2026-12-27T19:45:00-03:00"
}
```

### Resposta de Sucesso (`201 Created`)
```json
{
  "status": "CREATED",
  "transactionId": "f9e8d7c6-0001-4000-8000-000000000099",
  "accountName": "Nubank",
  "categoryName": "Alimentação",
  "amount": 45.90,
  "needsReview": false,
  "summary": "Welflow: R$ 45,90 em Padaria Central (Alimentação) salvo na conta Nubank."
}
```

### Resposta quando a Chave de Idempotência já foi processada (`200 OK`)
```json
{
  "status": "DUPLICATE_IGNORED",
  "transactionId": "f9e8d7c6-0001-4000-8000-000000000099",
  "summary": "Welflow: lançamento já registrado anteriormente."
}
```

### Fluxo Interno do Backend ao receber o Webhook
1. **Autenticação + Rate Limit:** calcula `SHA-256` do `X-Webhook-Token`, valida se existe e não foi revogado, identifica `user_id` e `workspace_id` e aplica limite de taxa (ex.: 30 req/min).
2. **Idempotência:** busca `X-Idempotency-Key` em `transactions`. Se já existir, retorna `200 OK` (`DUPLICATE_IGNORED`).
3. **Sanitização de valor (importante no iOS em PT-BR!):** o Apple Pay no Brasil costuma enviar `"R$ 45,90"` com símbolo e vírgula. O backend limpa caracteres não numéricos e converte com segurança para `BigDecimal("45.90")`.
4. **Resolução de Conta:** procura uma conta ativa cujo nome/instituição corresponda a `cardOrAccountHint` (ex.: `"Nubank"`); se não encontrar, usa a conta padrão do workspace.
5. **Categorização Automática:** testa as `categorization_rules` ordenadas por prioridade sobre `merchant`. Se nenhuma regra casar, grava `category_id = null` e marca `needsReview = true` (aparece na fila de *Revisão Rápida* do dashboard).
6. **Persistência:** salva como `CONFIRMED` com `source = IOS_WEBHOOK` e devolve `summary` pronto para virar notificação no iPhone.

---

## 4. Guia de Configuração no iPhone (App Atalhos / Shortcuts)

### Atalho A — Automação Automática de Débito (Apple Pay)
1. No iPhone, abra o app **Atalhos** → aba **Automação** → toque em **`+`**.
2. Selecione o gatilho **Transação** (*Transaction*).
3. Escolha o(s) cartão(ões) desejados (ex.: **Nubank Débito**) e marque **"Executar Imediatamente"** *(Run Immediately)* — assim funciona em segundo plano sem pedir sua confirmação na hora da compra.
4. Escolha **"Nova Automação em Branco"** e adicione a ação **"Obter Conteúdo do URL"** (*Get Contents of URL*):
   * **URL:** `https://api.welflow.seu-dominio/api/v1/ingestion/ios-webhook`
   * **Método:** `POST`
   * **Cabeçalhos:**
     * `X-Webhook-Token`: cole o token gerado no Welflow
     * `X-Idempotency-Key`: monte concatenando `applepay-` + `[Data Atual (formato ISO)]` + `-` + `[Valor]` + `-` + `[Estabelecimento]`
   * **Corpo da Requisição:** `JSON` com os campos:
     * `sourceChannel`: `APPLE_PAY`
     * `amount`: variável mágica **Valor** *(Amount)*
     * `currency`: `BRL`
     * `merchant`: variável mágica **Estabelecimento** *(Merchant)*
     * `cardOrAccountHint`: variável mágica **Cartão ou Passe** *(Card or Pass)*
     * `paymentMethod`: `DEBIT`
     * `occurredAt`: variável **Data Atual** *(formato ISO 8601)*
5. *(Opcional)* Adicione a ação **"Obter Valor do Dicionário"** pegando a chave `summary` do resultado + ação **"Mostrar Notificação"** com esse texto.

### Atalho B — Lançamento Rápido de Pix (1 toque)
1. Na aba **Atalhos**, toque em **`+`** e nomeie como **"Pix — Welflow"**.
2. Adicione **Pedir Entrada** (Tipo: `Número`, Pergunta: `"Valor do Pix (R$)?"`).
3. Adicione **Pedir Entrada** (Tipo: `Texto`, Pergunta: `"Para quem / Descrição?"`).
4. Adicione **Obter Conteúdo do URL** (`POST` no mesmo endpoint `/api/v1/ingestion/ios-webhook`), usando `sourceChannel: "IOS_SHORTCUT_PIX"`, `paymentMethod: "PIX"`, `cardOrAccountHint: "Nubank"`, `amount` (Entrada 1) e `merchant` (Entrada 2), com `X-Idempotency-Key` usando `pix-` + `Data Atual`.
5. Adicione **Mostrar Notificação** com o campo `summary` da resposta.
6. Toque em **Compartilhar → Adicionar à Tela de Início** (ou vincule ao **Botão de Ação** / **Toque Traseiro** do iPhone).
