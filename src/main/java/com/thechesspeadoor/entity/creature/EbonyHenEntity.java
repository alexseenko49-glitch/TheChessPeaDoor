package com.thechesspeadoor.entity.creature;

import com.thechesspeadoor.registry.ModEntities;
import com.thechesspeadoor.registry.ModItems;
import com.thechesspeadoor.registry.ModSounds;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.ItemTags;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.AgeableMob;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.BreedGoal;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.FollowParentGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.PanicGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.TemptGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.level.pathfinder.PathType;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * v7 peaceful food mob (ARCHITECTURE.md §44): Эбеновая курица — jet-black hen with an ivory crown-shaped comb
 * (like a tiny queen), lays {@code ebony_egg} every 5-10 minutes. Flaps and glides like a chicken (no fall damage).
 * Tempted / bred with chess berries or seeds.
 * RENDER CONTRACT: {@link #flap}, {@link #oFlap}, {@link #flapSpeed}, {@link #oFlapSpeed} (as vanilla Chicken),
 * {@link #isBaby()}.
 */
public class EbonyHenEntity extends Animal {
    public float flap, oFlap, flapSpeed, oFlapSpeed;
    private float flapping = 1.0F;
    private float nextFlap = 1.0F;
    public int eggTime;

    public EbonyHenEntity(EntityType<? extends EbonyHenEntity> type, Level level) {
        super(type, level);
        this.eggTime = this.random.nextInt(6000) + 6000;
        this.setPathfindingMalus(PathType.WATER, 0.0F);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Animal.createAnimalAttributes().add(Attributes.MAX_HEALTH, 6.0).add(Attributes.MOVEMENT_SPEED, 0.25);
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(0, new FloatGoal(this));
        this.goalSelector.addGoal(1, new PanicGoal(this, 1.4));
        this.goalSelector.addGoal(2, new BreedGoal(this, 1.0));
        this.goalSelector.addGoal(3, new TemptGoal(this, 1.0, this::isFood, false));
        this.goalSelector.addGoal(4, new FollowParentGoal(this, 1.1));
        this.goalSelector.addGoal(5, new WaterAvoidingRandomStrollGoal(this, 1.0));
        this.goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, 6.0F));
        this.goalSelector.addGoal(7, new RandomLookAroundGoal(this));
    }

    @Override
    public void aiStep() {
        super.aiStep();
        this.oFlap = this.flap;
        this.oFlapSpeed = this.flapSpeed;
        this.flapSpeed = Mth.clamp(this.flapSpeed + (this.onGround() ? -1.0F : 4.0F) * 0.3F, 0.0F, 1.0F);
        if (!this.onGround() && this.flapping < 1.0F) this.flapping = 1.0F;
        this.flapping *= 0.9F;
        Vec3 v = this.getDeltaMovement();
        if (!this.onGround() && v.y < 0.0) this.setDeltaMovement(v.multiply(1.0, 0.6, 1.0));
        this.flap += this.flapping * 2.0F;
        if (this.level() instanceof ServerLevel sl && this.isAlive() && !this.isBaby() && --this.eggTime <= 0) {
            this.spawnAtLocation(sl, new ItemStack(ModItems.EBONY_EGG));
            this.playSound(ModSounds.EBONY_HEN_LAY, 1.0F, (this.random.nextFloat() - this.random.nextFloat()) * 0.2F + 1.0F);
            this.gameEvent(GameEvent.ENTITY_PLACE);
            this.eggTime = this.random.nextInt(6000) + 6000;
        }
    }

    @Override
    protected boolean isFlapping() {
        return this.flyDist > this.nextFlap;
    }

    @Override
    protected void onFlap() {
        this.nextFlap = this.flyDist + this.flapSpeed / 2.0F;
    }

    @Override
    public boolean causeFallDamage(double distance, float multiplier, DamageSource source) {
        return false;
    }

    @Override
    public boolean isFood(ItemStack stack) {
        return stack.is(ModItems.CHESS_BERRIES) || stack.is(ItemTags.CHICKEN_FOOD);
    }

    @Override
    @Nullable
    public AgeableMob getBreedOffspring(ServerLevel level, AgeableMob other) {
        return ModEntities.EBONY_HEN.create(level, EntitySpawnReason.BREEDING);
    }

    @Override
    protected SoundEvent getAmbientSound() { return ModSounds.EBONY_HEN_AMBIENT; }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) { return ModSounds.EBONY_HEN_HURT; }

    @Override
    protected SoundEvent getDeathSound() { return ModSounds.EBONY_HEN_DEATH; }

    @Override
    protected void playStepSound(BlockPos pos, BlockState state) {
        this.playSound(SoundEvents.CHICKEN_STEP, 0.15F, 1.0F);
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput out) {
        super.addAdditionalSaveData(out);
        out.putInt("EggLayTime", this.eggTime);
    }

    @Override
    protected void readAdditionalSaveData(ValueInput in) {
        super.readAdditionalSaveData(in);
        in.getInt("EggLayTime").ifPresent(t -> this.eggTime = t);
    }
}
