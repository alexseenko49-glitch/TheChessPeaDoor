package com.thechesspeadoor.entity.projectile;

import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.projectile.ThrowableProjectile;
import net.minecraft.world.level.Level;

/**
 * v3 Chess Cannon shot: a glowing white "light" orb (ARCHITECTURE.md §24). Stub: the Code side
 * implements flight, impact (cleanses infection, frees players from Diamond Birds, scares Chess Spiders).
 * Rendered by the Texture side as a bright billboard orb with a trail.
 */
public class CannonShotEntity extends ThrowableProjectile {
    public CannonShotEntity(EntityType<? extends CannonShotEntity> type, Level level) {
        super(type, level);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
    }
}
