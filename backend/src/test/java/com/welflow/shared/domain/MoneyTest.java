package com.welflow.shared.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import org.junit.jupiter.api.Test;

class MoneyTest {

    @Test
    void shouldPreserveFourDecimalScaleWithoutFloatingPointErrors() {
        Money a = Money.of("0.10", "BRL");
        Money b = Money.of("0.20", "BRL");

        Money result = a.add(b);

        assertThat(result.amount()).isEqualByComparingTo(new BigDecimal("0.3000"));
        assertThat(result.amount().scale()).isEqualTo(4);
        assertThat(result.currency()).isEqualTo("BRL");
    }

    @Test
    void shouldRejectOperationsBetweenDifferentCurrencies() {
        Money brl = Money.of("100.00", "BRL");
        Money usd = Money.of("20.00", "USD");

        assertThatThrownBy(() -> brl.add(usd))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("different currencies");
    }
}
