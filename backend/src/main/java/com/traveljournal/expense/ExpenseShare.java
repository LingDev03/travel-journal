package com.traveljournal.expense;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.util.UUID;

@Entity @Table(name = "expense_shares")
public class ExpenseShare {
    @Id private UUID id;
    @Column(name = "expense_id", nullable = false) private UUID expenseId;
    @Column(name = "user_id", nullable = false) private UUID userId;
    @Column(name = "owed_amount", nullable = false, precision = 14, scale = 2) private BigDecimal owedAmount;
    @Column(precision = 7, scale = 4) private BigDecimal percentage;
    protected ExpenseShare() {}
    public ExpenseShare(UUID expenseId, UUID userId, BigDecimal owedAmount, BigDecimal percentage) { this.id = UUID.randomUUID(); this.expenseId = expenseId; this.userId = userId; this.owedAmount = owedAmount; this.percentage = percentage; }
    public UUID getId() { return id; } public UUID getExpenseId() { return expenseId; } public UUID getUserId() { return userId; }
    public BigDecimal getOwedAmount() { return owedAmount; } public BigDecimal getPercentage() { return percentage; }
}
