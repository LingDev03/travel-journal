package com.traveljournal.expense;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

@Entity @Table(name = "expenses")
public class Expense {
    public enum SplitType { EQUAL, CUSTOM, PERCENTAGE }
    @Id private UUID id;
    @Column(name = "trip_id", nullable = false) private UUID tripId;
    @Column(nullable = false, length = 160) private String title;
    @Column(nullable = false, precision = 14, scale = 2) private BigDecimal amount;
    @Column(nullable = false, length = 3) private String currency;
    @Column(nullable = false, length = 40) private String category;
    @Column(name = "paid_by", nullable = false) private UUID paidBy;
    @Column(name = "expense_date", nullable = false) private LocalDate expenseDate;
    @Column(length = 1000) private String description;
    @Enumerated(EnumType.STRING) @Column(name = "split_type", nullable = false, length = 20) private SplitType splitType;
    @Column(name = "created_by", nullable = false) private UUID createdBy;
    @Column(name = "created_at", nullable = false) private Instant createdAt;
    @Column(name = "updated_at", nullable = false) private Instant updatedAt;
    protected Expense() {}
    public Expense(UUID tripId, String title, BigDecimal amount, String currency, String category, UUID paidBy,
                   LocalDate expenseDate, String description, SplitType splitType, UUID createdBy) {
        this.id = UUID.randomUUID(); this.tripId = tripId; this.title = title; this.amount = amount; this.currency = currency;
        this.category = category; this.paidBy = paidBy; this.expenseDate = expenseDate; this.description = description;
        this.splitType = splitType; this.createdBy = createdBy; this.createdAt = Instant.now(); this.updatedAt = createdAt;
    }
    @PreUpdate void updateTime() { updatedAt = Instant.now(); }
    public void update(String title, BigDecimal amount, String category, UUID paidBy, LocalDate expenseDate, String description, SplitType splitType) {
        this.title = title; this.amount = amount; this.category = category; this.paidBy = paidBy; this.expenseDate = expenseDate; this.description = description; this.splitType = splitType;
    }
    public UUID getId() { return id; } public UUID getTripId() { return tripId; } public String getTitle() { return title; }
    public BigDecimal getAmount() { return amount; } public String getCurrency() { return currency; } public String getCategory() { return category; }
    public UUID getPaidBy() { return paidBy; } public LocalDate getExpenseDate() { return expenseDate; } public String getDescription() { return description; }
    public SplitType getSplitType() { return splitType; } public UUID getCreatedBy() { return createdBy; }
}
