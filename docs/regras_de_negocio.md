# Regras de Negócio — Plataforma Financeira Pessoal e de Investimentos (v1)

Este documento consolida as regras de negócio que vão guiar a **modelagem do banco de dados**, a **arquitetura do backend (Java)** e a **interface (Vue.js/PWA)**.

---

## 1. Visão Geral e Princípios Fundamentais

1. **Precisão monetária absoluta:** nenhum valor financeiro pode usar ponto flutuante (`float`/`double`). Todos os valores são armazenados com precisão exata (`NUMERIC(19, 4)` no PostgreSQL / `BigDecimal` no Java).
2. **Separação entre Fluxo de Caixa e Patrimônio:**
   - **Fluxo de Caixa** responde: *"Quanto entrou, quanto saiu e para onde foi meu dinheiro este mês?"*
   - **Patrimônio** responde: *"Quanto eu tenho acumulado hoje, onde está guardado e quanto está rendendo?"*
3. **Integridade de saldo:** o saldo de qualquer conta é sempre coerente com a soma de seu saldo inicial + movimentações efetivadas (nunca editado "no escuro" sem gerar um lançamento de ajuste explícito).

---

## 2. Escopo de Propriedade (Individual vs. Conjunto)

Mesmo iniciando com uso individual, o sistema já nasce preparado para a futura **conta/carteira conjunta com a namorada**:

* **RN-01 (Espaços de Propriedade):** toda conta bancária ou carteira de investimento pertence a um **Escopo**:
  * `PERSONAL`: pertence exclusivamente a 1 usuário.
  * `SHARED`: pertence a um grupo compartilhado (ex.: *"Casal — Investimentos"*), com 2 ou mais membros e registro de quem fez cada aporte.
* **RN-02 (Separação no Patrimônio Líquido):** o sistema mantém o patrimônio individual e o conjunto **estritamente separados** (sem somar valores conjuntos ao seu patrimônio individual):
  1. **Patrimônio Individual:** 100% das suas contas pessoais e carteiras pessoais.
  2. **Patrimônio Conjunto (visão/aba separada):** contas e carteiras compartilhadas, exibindo o total acumulado, o histórico de aportes por membro e a participação de cada um.

---

## 3. Contas Bancárias e Múltiplos Bancos

Para refletir o uso de Nubank, Mercado Pago, Bradesco, Itaú e Banco do Brasil:

* **RN-03 (Tipos de Conta):**
  * `CHECKING` (Conta Corrente — ex.: Nubank, Bradesco): movimentação diária (compõe **Dinheiro em Conta**).
  * `SALARY` (Conta Salário — ex.: Itaú, Banco do Brasil): recebimento de salário e transferência para a conta principal (compõe **Dinheiro em Conta**).
  * `YIELD_ACCOUNT` (Conta Remunerada / Liquidez Diária — ex.: Mercado Pago CDI): classificada por padrão no bloco **Reserva / Investimentos** (separada do dinheiro de movimentação diária), registrando rendimentos periódicos de CDI.
  * `CASH` (Dinheiro Físico): uso eventual (compõe **Dinheiro em Conta**).
  * `BROKERAGE` (Conta Corretora): saldo em caixa aguardando aplicação em ativos (compõe **Reserva / Investimentos**).
  * `CREDIT_CARD` (Cartão de Crédito): modelado com limite, dia de fechamento e dia de vencimento (pronto para uso futuro, mesmo que hoje você evite crédito).
* **RN-04 (Visão Individualizada por Conta):** o usuário pode visualizar o saldo exato de **cada banco separadamente** e também o **total consolidado** de todas as contas.

---

## 4. Movimentações Financeiras (Lançamentos)

* **RN-05 (Os 3 Tipos de Movimentação):**
  * `INCOME` (Receita): salário, presentes em Pix (ex.: no Bradesco), rendimentos de CDI, dividendos, reembolsos.
  * `EXPENSE` (Despesa): compras no débito, Pix para terceiros, contas fixas, assinaturas.
  * `TRANSFER` (Transferência): movimentação entre duas contas próprias (ex.: Itaú/BB → Nubank; Bradesco → Nubank; Nubank → Mercado Pago; Nubank → Corretora).
    * **Regra crítica:** uma `TRANSFER` sempre gera um par vinculado (saída da conta origem + entrada na conta destino) e **nunca** é contabilizada nos gráficos de receitas ou despesas.
* **RN-06 (Meio de Pagamento):** cada lançamento registra o meio utilizado (`PIX`, `DEBIT`, `CREDIT`, `BOLETO`, `CASH`, `AUTO_DEBIT`, `INTERNAL_TRANSFER`) para permitir análises por forma de pagamento.
* **RN-07 (Status do Lançamento):**
  * `CONFIRMED` (Efetivado): já ocorreu e compõe o **Saldo Atual**.
  * `PENDING` (Previsto/Agendado): ainda vai ocorrer e compõe apenas o **Saldo Previsto** do mês.
* **RN-08 (Sem Exclusão Destrutiva em Dados Conciliados):** lançamentos já conciliados ou ligados a investimentos/transferências devem ser **estornados/cancelados** (mantendo histórico de auditoria) ou desfeitos em par (no caso de transferências).

---

## 5. Contas Fixas e Assinaturas (Internet, Streaming, Apps e IA)

* **RN-09 (Cadastro de Recorrências):** o usuário cadastra compromissos recorrentes com: descrição, categoria, conta padrão, valor, dia de vencimento e frequência (`MONTHLY`, `ANNUAL`, `WEEKLY`).
* **RN-10 (Projeção Automática):** no início de cada mês (ou com antecedência configurável), o sistema gera automaticamente os lançamentos como `PENDING`. Quando o débito/pagamento acontece, o usuário apenas confirma (ou o sistema concilia automaticamente com o webhook/extrato).
* **RN-11 (Assinaturas em Moeda Estrangeira — ex.: ferramentas de IA em USD):**
  * A assinatura pode ser cadastrada em `USD` (com valor estimado em `BRL` na projeção).
  * No momento da confirmação (`CONFIRMED`), o sistema registra o **valor efetivamente cobrado em BRL** (incluindo IOF/spread), mantendo o fluxo de caixa exato.
* **RN-12 (Resumo de Custo Fixo):** o dashboard destaca quanto da renda mensal já está comprometido com **Contas Fixas + Assinaturas**.

---

## 6. Canais de Captura (Como eliminar a "bola de neve")

Como sua rotina combina **Débito** e **Pix**, o sistema não deve depender de um único canal:

* **RN-13 (Canal 1 — Automação iOS / Apple Pay para Débito):**
  * Ao pagar no débito via Apple Pay, o app **Atalhos (iOS)** envia um `POST` autenticado para o endpoint de webhook da API contendo valor, estabelecimento, cartão/conta e data/hora.
  * **Idempotência obrigatória:** cada evento carrega uma chave única (`idempotency_key`) para impedir duplicidade caso o celular reenvie a requisição.
* **RN-14 (Canal 2 — Captura Rápida para Pix):**
  * Como Pix não dispara o gatilho do Apple Pay, o sistema oferece:
    1. **Tela de lançamento rápido no PWA** (abrir no iPhone, digitar valor + escolher categoria + salvar em menos de 5 segundos).
    2. **Atalho manual no iOS** (ícone na tela inicial ou botão de ação do iPhone que pergunta apenas *Valor* e *Descrição* e envia para o mesmo webhook).
* **RN-15 (Canal 3 — Importação de Extrato `OFX`/`CSV`):**
  * Rede de segurança para conciliar o fim do mês (ex.: importar extrato do Nubank/Mercado Pago). O sistema detecta lançamentos já registrados via webhook/manual (comparando data + valor + conta) para evitar duplicatas.
* **RN-16 (Categorização Automática por Regras):**
  * O usuário cria regras simples (ex.: *"se descrição contém 'NETFLIX' → Categoria: Assinaturas / Streaming"*). Lançamentos vindos do webhook ou importação já chegam categorizados; o que não bater com nenhuma regra cai em uma fila de **"Revisão Rápida"** (`UNCATEGORIZED`).

---

## 7. Categorias, Tags e Orçamentos

* **RN-17 (Hierarquia de 2 Níveis):** Categoria Pai → Subcategoria (ex.: *Assinaturas → IA*, *Assinaturas → Streaming*, *Moradia → Internet*).
* **RN-18 (Orçamento Mensal):** o usuário pode definir um teto mensal por categoria e acompanhar a % consumida no mês, com alertas visuais (ex.: 80% atenção, 100% estourado).
* **RN-19 (Tags Opcionais):** rótulos livres (ex.: `#presente`, `#setup`, `#viagem`) para cruzar gastos de categorias diferentes.

---

## 8. Investimentos e Patrimônio (Visão Completa + Individualizada)

Mesmo começando do zero nos investimentos, a estrutura já suporta evolução completa:

* **RN-20 (Carteiras de Investimento — `Portfolios`):**
  * Um usuário pode ter **múltiplas carteiras** com objetivos distintos (ex.: *Reserva de Emergência*, *Longo Prazo*, *Carteira Conjunta*).
  * Cada carteira pode ser `PERSONAL` ou `SHARED`.
* **RN-21 (Classes de Ativos Suportadas):**
  * **Renda Fixa:** Tesouro Direto, CDB, LCI/LCA, Conta Remunerada/CDI (ex.: Mercado Pago, Caixinhas).
  * **Renda Variável:** Ações, FIIs, ETFs, BDRs.
  * **Outros:** Criptomoedas / Reserva em moeda forte.
* **RN-22 (Operações de Investimento):**
  * **Aporte:** `TRANSFER` da conta corrente → conta corretora/carteira (não conta como despesa).
  * **Compra / Aplicação:** cria ou aumenta posição em um ativo (atualiza **preço médio** e **total investido**).
  * **Venda / Resgate:** reduz posição, apura lucro/prejuízo realizado e devolve caixa para a conta.
  * **Provento / Rendimento:** dividendos, JCP ou rendimento mensal de CDI entram como `INCOME` na categoria *Rendimentos* (sem distorcer seu salário).
* **RN-23 (Métricas de Patrimônio):**
  * **Total em Contas** (detalhado por banco).
  * **Total Investido** (detalhado por carteira, por classe de ativo e por ativo individual).
  * **Rentabilidade:** comparação entre *Total Aportado (Custo)* vs. *Valor Atual de Mercado* (em R\$ e %).
  * **Patrimônio Líquido:** `(Total em Contas + Total em Investimentos) - Passivos/Faturas abertas`.

---

## 9. Roadmap Sugerido (Alinhado à sua Rotina)

| Fase | Foco | Entregas Principais |
| :--- | :--- | :--- |
| **Fase 1 (MVP)** | Acabar com a planilha manual | Múltiplas contas (Nubank, MP, Bradesco, Itaú, BB), Receitas/Despesas/Transferências, Contas Fixas e Assinaturas (com suporte a USD), Webhook iOS (Apple Pay Débito + Atalho Pix), Regras de categorização e Dashboard de Saldos por Conta + Gastos. |
| **Fase 2** | Controle fino e conciliação | Orçamentos por categoria, Importação de extratos `OFX`/`CSV` com deduplicação, Fila de revisão rápida e suporte a Cartão de Crédito/Faturas. |
| **Fase 3** | Investimentos e Conta Conjunta | Múltiplas Carteiras de Investimento, Cadastro de ativos e operações (Renda Fixa/Variável), Cotações automáticas, Patrimônio Líquido Consolidado + Individualizado e Espaço Compartilhado (`SHARED`) com a namorada. |
