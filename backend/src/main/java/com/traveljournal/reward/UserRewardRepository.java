package com.traveljournal.reward;

import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface UserRewardRepository extends JpaRepository<UserReward, UserReward.Key> {
    List<UserReward> findByUserId(UUID userId);
    boolean existsByUserIdAndItemId(UUID userId, String itemId);
}
