# Arquitetura do Sistema e Modelagem de Dados (v1)

Este documento traduz as regras de [regras_de_negocio.md](regras_de_negocio.md) em uma arquitetura confiável, segura e preparada para evoluir da **Fase 1 (MVP)** até a **Fase 3 (Investimentos e Conta Conjunta)** sem precisar refazer o banco de dados.

---

## 1. Visão Macro da Arquitetura

```mermaid
flowchart LR
    subgraph Clientes
        PWA["Vue 3 + TypeScript (PWA)\nWeb + Tela de Início iOS"]
        IOS["iOS Atalhos (Shortcuts)\nApple Pay Débito + Atalho Pix"]
    end

    subgraph Backend["Backend — Monólito Modular (Java 21 + Spring Boot)"]
        API["REST API + Spring Security\nHTTPS / TLS 1.3"]
        MOD_ID["Módulo: Identity & Workspaces"]
        MOD_FIN["Módulo: Accounts & Ledger"]
        MOD_ING["Módulo: Ingestion (Webhook / Import)"]
        MOD_INV["Módulo: Investments (Fase 3)"]
    end

    subgraph Dados
        PG[("PostgreSQL 16+\nSSL/TLS + Flyway")]
    end

    PWA -->|"JWT + Refresh Cookie"| API
    IOS -->|"Header X-Webhook-Token\n+ Idempotency-Key"| API
    API --> MOD_ID
    API --> MOD_FIN
    API --> MOD_ING
    API --> MOD_INV
    MOD_ID --> PG
    MOD_FIN --> PG
    MOD_ING --> PG
    MOD_INV --> PG
```

### Por que **Monólito Modular** (e não microsserviços)?
Em sistemas financeiros pessoais, **consistência de dados** é mais importante do que escalar para milhões de requisições por segundo. Com um Monólito Modular:
* Uma transferência (saída do Itaú + entrada no Nubank) acontece dentro de **uma única transação ACID** no PostgreSQL — ou as duas acontecem, ou nenhuma acontece.
* Você ainda aprende separação de responsabilidades (módulos desacoplados), mas com deploy simples e custo mínimo.

---

## 2. Arquitetura Interna do Backend (Java + Spring Boot)

Cada módulo segue uma separação inspirada em **Arquitetura Limpa (Clean / Hexagonal simplificada)**:

```text
backend/src/main/java/com/welflow/
├── shared/                  # Value Objects (Money), exceções, utilitários
├── identity/                # Usuários, Login/JWT, Workspaces (Personal/Shared), Webhook Tokens
├── accounts/                # Contas (Nubank, MP, Bradesco, Itaú, BB) e cálculo de saldos
├── ledger/                  # Transações, Transferências, Categorias, Recorrências/Assinaturas
│   ├── domain/              # Entidades e regras puras (sem depender de framework)
│   ├── application/         # Casos de uso (CreateTransferUseCase, ConfirmRecurringUseCase...)
│   └── infrastructure/      # Controllers REST, Repositórios JPA/SQL, DTOs
├── ingestion/               # Endpoint do Webhook iOS + Regras de categorização automática
└── investments/             # (Fase 3) Carteiras, Ativos, Operações e Cotações
```

> [!TIP]
> **Por que isso te ensina arquitetura de verdade?**
> No dia a dia com agentes de IA, manter as regras financeiras na camada `domain` / `application` (e não espalhadas dentro de Controllers) facilita testar cada regra com testes unitários rápidos e evita que o sistema vire uma "bola de lama" conforme cresce.

---

## 3. Modelagem de Dados (DER — PostgreSQL)

Abaixo está o modelo relacional da **Fase 1** já preparado estruturalmente para a **Fase 2** e a **Fase 3**:

```mermaid
erDiagram
    USERS ||--o{ WORKSPACE_MEMBERS : "participa"
    WORKSPACES ||--o{ WORKSPACE_MEMBERS : "possui"
    WORKSPACES ||--o{ ACCOUNTS : "contem"
    WORKSPACES ||--o{ CATEGORIES : "define"
    WORKSPACES ||--o{ TRANSACTIONS : "registra"
    WORKSPACES ||--o{ RECURRING_RULES : "agenda"
    WORKSPACES ||--o{ CATEGORIZATION_RULES : "automatiza"
    USERS ||--o{ WEBHOOK_TOKENS : "gera"

    ACCOUNTS ||--o{ TRANSACTIONS : "movimenta"
    CATEGORIES ||--o{ CATEGORIES : "subcategoria"
    CATEGORIES ||--o{ TRANSACTIONS : "classifica"
    RECURRING_RULES ||--o{ TRANSACTIONS : "origina"

    USERS {
        uuid id PK
        varchar name
        varchar email UK
        varchar password_hash
        timestamptz created_at
    }

    WORKSPACES {
        uuid id PK
        varchar name
        varchar type "PERSONAL ou SHARED"
        timestamptz created_at
    }

    WORKSPACE_MEMBERS {
        uuid workspace_id PK,FK
        uuid user_id PK,FK
        varchar role "OWNER ou MEMBER"
        timestamptz joined_at
    }

    ACCOUNTS {
        uuid id PK
        uuid workspace_id FK
        varchar name "Ex: Nubank, Mercado Pago"
        varchar institution
        varchar type "CHECKING, SALARY, YIELD_ACCOUNT, CASH, BROKERAGE, CREDIT_CARD"
        varchar asset_bucket "CASH_ACCOUNT ou RESERVE_INVESTMENT"
        char currency "BRL"
        numeric initial_balance "NUMERIC(19,4)"
        boolean is_active
        timestamptz created_at
    }

    CATEGORIES {
        uuid id PK
        uuid workspace_id FK
        uuid parent_id FK "Nullable (2 niveis)"
        varchar name
        varchar type "INCOME ou EXPENSE"
        varchar color
        varchar icon
    }

    TRANSACTIONS {
        uuid id PK
        uuid workspace_id FK
        uuid account_id FK
        uuid category_id FK "Nullable em TRANSFER ou UNCATEGORIZED"
        uuid created_by_user_id FK
        varchar type "INCOME, EXPENSE, TRANSFER"
        varchar direction "CREDIT ou DEBIT"
        varchar payment_method "PIX, DEBIT, CREDIT, BOLETO, CASH, AUTO_DEBIT, INTERNAL_TRANSFER"
        varchar status "PENDING, CONFIRMED, CANCELED"
        numeric amount "NUMERIC(19,4) sempre positivo"
        char currency "BRL"
        numeric original_amount "Nullable (ex: USD)"
        char original_currency "Nullable (ex: USD)"
        varchar description
        timestamptz occurred_at
        uuid transfer_group_id "Liga saida e entrada da transferencia"
        uuid recurring_rule_id FK "Nullable"
        varchar idempotency_key UK "Nullable (evita duplicidade no webhook)"
        varchar source "MANUAL, IOS_WEBHOOK, RECURRING, IMPORT"
        timestamptz created_at
    }

    RECURRING_RULES {
        uuid id PK
        uuid workspace_id FK
        uuid account_id FK
        uuid category_id FK
        varchar description
        numeric amount "NUMERIC(19,4)"
        char currency "BRL ou USD"
        varchar frequency "MONTHLY, ANNUAL, WEEKLY"
        int day_of_month
        date next_run_date
        boolean is_active
    }

    CATEGORIZATION_RULES {
        uuid id PK
        uuid workspace_id FK
        varchar match_pattern "Ex: NETFLIX, UBER, OPENAI"
        uuid category_id FK
        int priority
    }

    WEBHOOK_TOKENS {
        uuid id PK
        uuid user_id FK
        uuid workspace_id FK
        varchar name "Ex: iPhone Atalhos"
        varchar token_hash UK "SHA-256"
        timestamptz last_used_at
        timestamptz revoked_at
    }
```

### 5 Decisões de Engenharia nessa Modelagem (e o porquê)

1. **`WORKSPACES` desde o Dia 1:**
   Quando você cria sua conta, o sistema cria automaticamente um workspace `PERSONAL`. Na Fase 3, ao criar a conta conjunta com sua namorada, você apenas cria um segundo workspace do tipo `SHARED` com vocês dois em `WORKSPACE_MEMBERS`. **Zero refatoração** no resto do sistema, e separação total entre patrimônio individual e conjunto.
2. **`asset_bucket` em `ACCOUNTS`:**
   Permite que o **Mercado Pago** (`type = YIELD_ACCOUNT`) seja classificado em `RESERVE_INVESTMENT`, enquanto **Nubank, Bradesco, Itaú e BB** ficam em `CASH_ACCOUNT`. Assim, o dashboard separa instantaneamente *"Dinheiro em Conta"* vs. *"Reserva / Investimentos"*.
3. **Transferências em Par com `transfer_group_id` + `direction` (`DEBIT`/`CREDIT`):**
   Quando você transfere R\$ 1.000 do Itaú para o Nubank, o sistema grava **2 registros** na mesma transação SQL com o mesmo `transfer_group_id`:
   - Conta Itaú: `type = TRANSFER`, `direction = DEBIT`, `amount = 1000.0000`
   - Conta Nubank: `type = TRANSFER`, `direction = CREDIT`, `amount = 1000.0000`
   
   **Vantagem:** o saldo de qualquer conta é uma query matemática trivial (`initial_balance + SUM(CREDIT) - SUM(DEBIT)` onde `status = 'CONFIRMED'`), e os gráficos de gastos filtram apenas `type = 'EXPENSE'` (nunca contando transferências!).
4. **`amount` sempre positivo (`NUMERIC(19,4)`) + `original_amount` / `original_currency`:**
   Evita bugs de sinal negativo e permite cadastrar assinaturas de IA em `USD` (ex.: `original_amount = 20.00`, `original_currency = 'USD'`) registrando o valor real cobrado em `BRL` (`amount = 118.45`) quando efetivada.
5. **`idempotency_key` com índice `UNIQUE`:**
   Se o seu iPhone enviar o mesmo evento do Apple Pay duas vezes por instabilidade no 4G/5G, o PostgreSQL recusa a duplicata com segurança e a API retorna `200 OK` informando que o lançamento já foi processado.

> [!NOTE]
> **E as tabelas da Fase 3 (Investimentos)?**
> Quando chegarmos na Fase 3, adicionaremos apenas 3 tabelas conectadas a `WORKSPACES` e `ACCOUNTS`: `PORTFOLIOS` (suas carteiras de investimento), `ASSETS` (catálogo de ativos: Tesouro, CDB, Ações, FIIs) e `INVESTMENT_OPERATIONS` (compras, vendas, proventos).

---

## 4. Arquitetura de Segurança (Defesa em Profundidade)

| Camada | Mecanismo adotado | O que protege |
| :--- | :--- | :--- |
| **Senhas** | Hash com `BCrypt` (custo 12+) | Mesmo em vazamento do banco, a senha real não pode ser recuperada. |
| **Sessão Web/PWA** | Access Token JWT curto (15 min) + Refresh Token rotacionável em cookie `HttpOnly`, `Secure`, `SameSite=Strict` | Protege contra roubo de token via XSS e sequestro de sessão. |
| **Webhook iOS** | Token aleatório longo no header `X-Webhook-Token`, salvo no banco apenas como hash `SHA-256` + *Rate Limiting* (ex.: 30 req/min) | Evita acesso indevido ao endpoint público; se perder o celular, basta revogar o token sem trocar sua senha. |
| **Autorização (Anti-IDOR)** | Toda consulta SQL exige `WHERE workspace_id = :workspaceId` após validar que o usuário autenticado pertence ao workspace | Impede que um usuário acesse dados de outro manipulando UUIDs na requisição. |
| **Transporte & Banco** | HTTPS (TLS 1.3) obrigatório + PostgreSQL com `sslmode=require` + CORS restrito ao domínio do seu frontend | Garante criptografia ponta a ponta em trânsito na nuvem. |
| **Migrations & Segredos** | **Flyway** para versionar o schema do banco + segredos apenas em variáveis de ambiente (nunca commitados no Git) | Evita perda de dados em atualizações e vazamento de credenciais. |

---

## 5. Estrutura Inicial do Repositório (Monorepo)

Para facilitar o desenvolvimento com ajuda de IA e manter tudo organizado em um único projeto:

```text
welflow/
├── docker-compose.yml       # PostgreSQL 16 local para desenvolvimento
├── backend/                 # Java 21 + Spring Boot 3 + Flyway + Spring Security
├── frontend/                # Vue 3 + TypeScript + Vite + PWA + Tailwind CSS
└── docs/                    # Regras de negócio, DER e guia do Atalho iOS
```
