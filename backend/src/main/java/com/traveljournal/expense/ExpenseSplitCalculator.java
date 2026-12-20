package com.traveljournal.expense;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;

final class ExpenseSplitCalculator {
    private ExpenseSplitCalculator() {}

    static List<BigDecimal> allocate(BigDecimal amount, Expense.SplitType type, List<BigDecimal> customAmounts,
                                     List<BigDecimal> percentages) {
        BigDecimal total = amount.setScale(2, RoundingMode.HALF_UP);
        int count = type == Expense.SplitType.CUSTOM ? customAmounts.size() : percentages.size();
        if (count == 0) throw new IllegalArgumentException("At least one participant is required");
        List<BigDecimal> result = new ArrayList<>(count);
        BigDecimal assigned = BigDecimal.ZERO.setScale(2);
        for (int i = 0; i < count; i++) {
            BigDecimal share;
            if (type == Expense.SplitType.CUSTOM) share = customAmounts.get(i).setScale(2, RoundingMode.HALF_UP);
            else if (type == Expense.SplitType.PERCENTAGE) {
                share = i == count - 1 ? total.subtract(assigned)
                        : total.multiply(percentages.get(i)).divide(new BigDecimal("100"), 2, RoundingMode.HALF_UP);
            } else share = i == count - 1 ? total.subtract(assigned) : total.divide(BigDecimal.valueOf(count), 2, RoundingMode.DOWN);
            result.add(share);
            assigned = assigned.add(share);
        }
        if (assigned.compareTo(total) != 0) throw new IllegalArgumentException("Shares must equal expense amount");
        return List.copyOf(result);
    }
}
