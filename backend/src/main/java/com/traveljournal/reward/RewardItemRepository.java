package com.traveljournal.reward;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface RewardItemRepository extends JpaRepository<RewardItem, String> {
    List<RewardItem> findAllByOrderByKindAscCostAscNameAsc();
    List<RewardItem> findByUnlockCheckinsLessThanEqual(int checkins);
}
