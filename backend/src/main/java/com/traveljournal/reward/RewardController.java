package com.traveljournal.reward;

import java.util.UUID;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

@RestController @RequestMapping("/api/v1/rewards")
public class RewardController {
    private final RewardService rewards;
    public RewardController(RewardService rewards) { this.rewards = rewards; }

    @GetMapping("/me")
    public RewardService.RewardsMe me(Authentication auth) { return rewards.me(uid(auth)); }

    @PostMapping("/shop/{itemId}/purchase")
    public RewardService.RewardsMe purchase(@PathVariable String itemId, Authentication auth) { return rewards.purchase(uid(auth), itemId); }

    @PatchMapping("/equip")
    public RewardService.RewardsMe equip(@RequestBody RewardService.EquipRequest request, Authentication auth) { return rewards.equip(uid(auth), request); }

    private UUID uid(Authentication auth) { return (UUID) auth.getPrincipal(); }
}
