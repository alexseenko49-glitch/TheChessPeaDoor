package com.thechesspeadoor.entity.creature;

import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.Level;

/**
 * v7 Trian creature (ARCHITECTURE.md §43): Тригон — a floating, slowly spinning glowing green triangle
 * (like the Trian sky emblem) with three tiny triangles orbiting its corners and a single eye. Exists only during
 * Trian; flees, dissolves into green motes when Trian ends. Drops {@code trian_shard}. Stub.
 * RENDER CONTRACT: fully emissive, spin = tickCount; {@link #getFade(float)} 0..1 (appear / dissolve).
 */
public class TrigonEntity extends PathfinderMob {
    public TrigonEntity(EntityType<? extends TrigonEntity> type, Level level) { super(type, level); }

    public static AttributeSupplier.Builder createAttributes() {
        return Mob.createMobAttributes().add(Attributes.MAX_HEALTH, 8.0).add(Attributes.MOVEMENT_SPEED, 0.3)
                .add(Attributes.FLYING_SPEED, 0.5);
    }

    /** 0 = invisible, 1 = fully materialised. */
    public float getFade(float partial) { return Math.min(1.0F, (tickCount + partial) / 20.0F); }
}
