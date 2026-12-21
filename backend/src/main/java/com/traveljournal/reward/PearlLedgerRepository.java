package com.traveljournal.reward;

import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PearlLedgerRepository extends JpaRepository<PearlLedger, UUID> {}
