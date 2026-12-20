package com.traveljournal.expense;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import java.math.BigDecimal;
import java.util.List;
import java.util.Collections;
import org.junit.jupiter.api.Test;

class ExpenseSplitCalculatorTest {
    @Test
    void equalSplitAssignsRemainderDeterministically() {
        var shares = ExpenseSplitCalculator.allocate(new BigDecimal("10.00"), Expense.SplitType.EQUAL,
                Collections.nCopies(3, null), Collections.nCopies(3, null));
        assertThat(shares).containsExactly(new BigDecimal("3.33"), new BigDecimal("3.33"), new BigDecimal("3.34"));
        assertThat(shares.stream().reduce(BigDecimal.ZERO, BigDecimal::add)).isEqualByComparingTo("10.00");
    }

    @Test
    void percentageSplitAssignsRoundingRemainderToLastParticipant() {
        var shares = ExpenseSplitCalculator.allocate(new BigDecimal("100.00"), Expense.SplitType.PERCENTAGE,
                Collections.nCopies(3, null), List.of(new BigDecimal("33.33"), new BigDecimal("33.33"), new BigDecimal("33.34")));
        assertThat(shares.stream().reduce(BigDecimal.ZERO, BigDecimal::add)).isEqualByComparingTo("100.00");
    }

    @Test
    void customSplitMustExactlyMatchExpenseTotal() {
        assertThatThrownBy(() -> ExpenseSplitCalculator.allocate(new BigDecimal("20.00"), Expense.SplitType.CUSTOM,
                List.of(new BigDecimal("12.00"), new BigDecimal("7.99")), Collections.nCopies(2, null)))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
