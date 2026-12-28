# Welflow

> **Your wealth in motion.**

Plataforma pessoal de controle financeiro, fluxo de caixa automatizado (Apple Pay Débito + Atalho rápido Pix no iOS) e acompanhamento patrimonial/investimentos.

## Stack Tecnológica

- **Backend:** Java 21 + Spring Boot 3 (Monólito Modular, Spring Security + BCrypt + JWT, Flyway, PostgreSQL 16)
- **Frontend:** Vue 3 + TypeScript + Vite + Pinia + Vue Router + Tailwind CSS (PWA instalável no iOS)
- **Automação Mobile:** iOS Atalhos (*Shortcuts*) → Webhook seguro com idempotência
- **Infra Local & CI:** Docker Compose (PostgreSQL 16) + GitHub Actions

## Documentação do Projeto

Toda a especificação e decisões arquiteturais estão versionadas em [`docs/`](docs/):

- [Regras de Negócio](docs/regras_de_negocio.md)
- [Arquitetura do Sistema e Modelagem de Dados (DER)](docs/arquitetura_e_modelagem.md)
- [Contrato da API REST e Webhook do iOS](docs/contrato_api_e_webhook_ios.md)
- [Guia de Gitflow e Backlog da Fase 1 (Issues)](docs/backlog_fase1_e_gitflow.md)

## Como Rodar Localmente

### Pré-requisitos
- Java 21 LTS
- Node.js 22+ (com `npm`)
- Docker Desktop (para o PostgreSQL 16)

### 1. Variáveis de ambiente e Banco de Dados
```bash
cp .env.example .env
docker compose up -d
```

### 2. Backend (Java + Spring Boot)
```bash
cd backend
./mvnw spring-boot:run
```
API disponível em `http://localhost:8080/api/v1/health`.

### 3. Frontend (Vue 3 + TypeScript PWA)
```bash
cd frontend
npm install
npm run dev
```
App disponível em `http://localhost:5173`.

## Fluxo de Contribuição (Gitflow)

- `main`: código estável / releases
- `develop`: integração contínua da fase atual
- `feature/<numero-issue>-descricao`: novas funcionalidades a partir de `develop`
- Commits seguindo **Conventional Commits** (`feat:`, `fix:`, `docs:`, `test:`, `refactor:`, `ci:`, `chore:`).
