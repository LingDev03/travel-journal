package com.traveljournal.reward;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity @Table(name = "reward_items")
public class RewardItem {
    @Id private String id;
    @Column(nullable = false, length = 20) private String kind;
    @Column(nullable = false, length = 80) private String name;
    @Column(nullable = false) private int cost;
    @Column(name = "unlock_checkins") private Integer unlockCheckins;
    @Column(name = "asset_key", nullable = false, length = 40) private String assetKey;
    protected RewardItem() {}
    public String getId() { return id; }
    public String getKind() { return kind; }
    public String getName() { return name; }
    public int getCost() { return cost; }
    public Integer getUnlockCheckins() { return unlockCheckins; }
    public String getAssetKey() { return assetKey; }
    public boolean starter() { return cost == 0 && unlockCheckins == null; }
}
