package com.traveljournal.expense;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ExpenseRepository extends JpaRepository<Expense, UUID> {
    List<Expense> findByTripIdOrderByExpenseDateDescCreatedAtDesc(UUID tripId);
    List<Expense> findByTripIdIn(List<UUID> tripIds);
    Optional<Expense> findByIdAndTripId(UUID id, UUID tripId);
}
