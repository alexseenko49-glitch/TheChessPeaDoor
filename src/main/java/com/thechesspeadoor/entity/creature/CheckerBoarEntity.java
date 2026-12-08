package com.thechesspeadoor.entity.creature;

import com.thechesspeadoor.registry.ModEntities;
import com.thechesspeadoor.registry.ModItems;
import com.thechesspeadoor.registry.ModSounds;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.AgeableMob;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.BreedGoal;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.FollowParentGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.PanicGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.TemptGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

/**
 * v7 peaceful food mob of the Chess Realm (ARCHITECTURE.md §44): Шашечный кабан — a stocky boar whose hide is a
 * black/ivory checkerboard, little rook-crenellation tusks. Adults charge back ONCE when hit (3 dmg), then flee.
 * Bred / tempted with chess berries. Drops raw checker pork (cooked when burning) and checker hide.
 * RENDER CONTRACT: vanilla baby/adult ({@link #isBaby()}), walk animation; {@link #isAggressive()} when charging
 * (adults charge back once when hit).
 */
public class CheckerBoarEntity extends Animal {
    /** Ticks the boar still wants to charge its attacker (0 = no). */
    private int chargeTicks;

    public CheckerBoarEntity(EntityType<? extends CheckerBoarEntity> type, Level level) { super(type, level); }

    public static AttributeSupplier.Builder createAttributes() {
        return Animal.createAnimalAttributes().add(Attributes.MAX_HEALTH, 14.0).add(Attributes.MOVEMENT_SPEED, 0.25)
                .add(Attributes.ATTACK_DAMAGE, 3.0);
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(0, new FloatGoal(this));
        this.goalSelector.addGoal(1, new MeleeAttackGoal(this, 1.45, true) {
            @Override
            public boolean canUse() {
                return chargeTicks > 0 && super.canUse();
            }

            @Override
            public boolean canContinueToUse() {
                return chargeTicks > 0 && super.canContinueToUse();
            }
        });
        this.goalSelector.addGoal(2, new PanicGoal(this, 1.35));
        this.goalSelector.addGoal(3, new BreedGoal(this, 1.0));
        this.goalSelector.addGoal(4, new TemptGoal(this, 1.2, this::isFood, false));
        this.goalSelector.addGoal(5, new FollowParentGoal(this, 1.1));
        this.goalSelector.addGoal(6, new WaterAvoidingRandomStrollGoal(this, 1.0));
        this.goalSelector.addGoal(7, new LookAtPlayerGoal(this, Player.class, 6.0F));
        this.goalSelector.addGoal(8, new RandomLookAroundGoal(this));
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
        boolean hurt = super.hurtServer(level, source, amount);
        if (hurt && isAlive() && !isBaby() && chargeTicks == 0 && source.getEntity() instanceof LivingEntity attacker
                && !(attacker instanceof Player p && (p.isCreative() || p.isSpectator()))) {
            chargeTicks = 80;
            setTarget(attacker);
        }
        return hurt;
    }

    @Override
    public boolean doHurtTarget(ServerLevel level, Entity target) {
        boolean hit = super.doHurtTarget(level, target);
        // one charge only: then flee (the panic goal takes over)
        chargeTicks = -200;
        setTarget(null);
        setAggressive(false);
        return hit;
    }

    @Override
    protected void customServerAiStep(ServerLevel level) {
        super.customServerAiStep(level);
        if (chargeTicks > 0) {
            if (--chargeTicks == 0 || getTarget() == null || !getTarget().isAlive()) {
                chargeTicks = -200;
                setTarget(null);
            }
        } else if (chargeTicks < 0) {
            chargeTicks++;
        }
    }

    @Override
    public boolean isFood(ItemStack stack) { return stack.is(ModItems.CHESS_BERRIES); }

    @Override
    @Nullable
    public AgeableMob getBreedOffspring(ServerLevel level, AgeableMob other) {
        return ModEntities.CHECKER_BOAR.create(level, EntitySpawnReason.BREEDING);
    }

    @Override
    protected SoundEvent getAmbientSound() { return ModSounds.CHECKER_BOAR_AMBIENT; }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) { return ModSounds.CHECKER_BOAR_HURT; }

    @Override
    protected SoundEvent getDeathSound() { return ModSounds.CHECKER_BOAR_DEATH; }

    @Override
    protected void playStepSound(BlockPos pos, BlockState state) {
        this.playSound(SoundEvents.PIG_STEP, 0.15F, 0.8F);
    }
}
