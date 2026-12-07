package com.thechesspeadoor.entity.creature;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.AgeableMob;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/**
 * v7 peaceful food mob (ARCHITECTURE.md §44): Эбеновая курица — jet-black hen with an ivory crown-shaped comb
 * (like a tiny queen), lays {@code ebony_egg}. Flaps and glides like a chicken. Stub.
 * RENDER CONTRACT: {@link #flap}, {@link #oFlap}, {@link #flapSpeed}, {@link #oFlapSpeed} (as vanilla Chicken),
 * {@link #isBaby()}.
 */
public class EbonyHenEntity extends Animal {
    public float flap, oFlap, flapSpeed, oFlapSpeed;

    public EbonyHenEntity(EntityType<? extends EbonyHenEntity> type, Level level) { super(type, level); }

    public static AttributeSupplier.Builder createAttributes() {
        return Animal.createAnimalAttributes().add(Attributes.MAX_HEALTH, 6.0).add(Attributes.MOVEMENT_SPEED, 0.25);
    }

    @Override
    public boolean isFood(ItemStack stack) { return false; }

    @Override
    public AgeableMob getBreedOffspring(ServerLevel level, AgeableMob other) { return null; }
}
