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
 * v7 peaceful food mob of the Chess Realm (ARCHITECTURE.md §44): Шашечный кабан — a stocky boar whose hide is a
 * black/ivory checkerboard, little rook-crenellation tusks. Bred with chess berries. Stub.
 * RENDER CONTRACT: vanilla baby/adult ({@link #isBaby()}), walk animation; {@link #isAggressive()} when charging
 * (adults charge back once when hit).
 */
public class CheckerBoarEntity extends Animal {
    public CheckerBoarEntity(EntityType<? extends CheckerBoarEntity> type, Level level) { super(type, level); }

    public static AttributeSupplier.Builder createAttributes() {
        return Animal.createAnimalAttributes().add(Attributes.MAX_HEALTH, 14.0).add(Attributes.MOVEMENT_SPEED, 0.25)
                .add(Attributes.ATTACK_DAMAGE, 3.0);
    }

    @Override
    public boolean isFood(ItemStack stack) { return false; }

    @Override
    public AgeableMob getBreedOffspring(ServerLevel level, AgeableMob other) { return null; }
}
