## Descrição
Descreva brevemente o que foi implementado ou corrigido.

Closes #

## Tipo de mudança
- [ ] `feat`: Nova funcionalidade
- [ ] `fix`: Correção de bug
- [ ] `refactor`: Refatoração sem mudança de comportamento
- [ ] `docs`: Documentação
- [ ] `test`: Testes automatizados
- [ ] `ci` / `chore`: Infraestrutura ou configuração

## Checklist de Qualidade e Segurança
- [ ] Segue as regras de negócio e arquitetura em `docs/`
- [ ] Sem uso de `float`/`double` para valores monetários (`BigDecimal` / `NUMERIC(19,4)`)
- [ ] Isolamento de `workspace_id` validado (Anti-IDOR), quando aplicável
- [ ] Nenhum segredo ou `.env` commitado
- [ ] Testes automatizados adicionados/atualizados e passando localmente
