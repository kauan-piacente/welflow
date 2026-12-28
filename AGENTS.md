# Instruções para Agentes de IA — Welflow

Este repositório é o **Welflow** (*Your wealth in motion.*). Antes de implementar qualquer feature ou alterar a arquitetura, leia os documentos em `docs/`:

- `docs/regras_de_negocio.md` — Regras de domínio (contas, Mercado Pago como `RESERVE_INVESTMENT`, patrimônio conjunto separado do individual, transferências neutras, assinaturas em BRL/USD).
- `docs/arquitetura_e_modelagem.md` — Monólito Modular em Java 21 (`com.welflow`), DER PostgreSQL, segurança em profundidade.
- `docs/contrato_api_e_webhook_ios.md` — Rotas REST (`/api/v1`), RFC 7807 (`ProblemDetail`) e contrato do Webhook iOS.
- `docs/backlog_fase1_e_gitflow.md` — Fluxo Gitflow e Backlog da Fase 1 em Issues.

## Regras Inegociáveis de Engenharia

1. **Precisão monetária:** NUNCA use `float` ou `double` para dinheiro. Use `BigDecimal` no Java e `NUMERIC(19,4)` no PostgreSQL.
2. **Senhas:** Sempre `BCrypt` (custo 12+).
3. **Sessão:** Access Token JWT curto (15 min) + Refresh Token rotacionável em cookie `HttpOnly`, `Secure`, `SameSite=Strict`.
4. **Anti-IDOR:** Toda query de domínio deve filtrar por `workspace_id` após validar que o `user_id` autenticado pertence ao workspace.
5. **Webhook iOS:** Token armazenado apenas como hash `SHA-256`; exigir `X-Idempotency-Key` único no banco; sanitizar valores PT-BR como `"R$ 45,90"`.
6. **Transferências:** Sempre criadas em par atômico (`DEBIT` na origem + `CREDIT` no destino com mesmo `transfer_group_id`) dentro de uma única transação ACID. Nunca contar transferências como receita ou despesa.
7. **Gitflow & Commits:** Trabalhar em branches `feature/<issue>-descricao` saindo de `develop`, usando Conventional Commits e mantendo testes automatizados verdes.
