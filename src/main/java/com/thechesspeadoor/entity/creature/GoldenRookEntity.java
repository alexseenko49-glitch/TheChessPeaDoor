package com.thechesspeadoor.entity.creature;

import com.thechesspeadoor.TheChessPeaDoor;
import com.thechesspeadoor.registry.ModParticles;
import com.thechesspeadoor.registry.ModSounds;
import com.thechesspeadoor.world.ChessRealm;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.behavior.BehaviorUtils;
import net.minecraft.world.entity.ai.goal.AvoidEntityGoal;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.PanicGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.TemptGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.EnumSet;
import java.util.List;
import java.util.UUID;

/**
 * v4 Golden Rook (ARCHITECTURE.md section 31): a peaceful golden rook of the Chess Realm that barters for gold.
 * <ul>
 *   <li>Wanders, watches players and follows (tempt) players holding a gold ingot.</li>
 *   <li>Walks to gold ingots thrown within {@value #SEEK_RANGE} blocks and picks one up; a player can also
 *       right-click it with a gold ingot. Any other item is ignored ({@code golden_rook.refuse} when offered).</li>
 *   <li>Examines the ingot for {@value #BARTER_TICKS} ticks ({@link #isBartering()}, standing still, gold in the main
 *       hand), then throws the reward from loot table {@link #BARTER_LOOT} toward the giver.</li>
 *   <li>Hit by a player: angry for 60 s - runs away from players and refuses to barter.</li>
 * </ul>
 * RENDER CONTRACT: {@link #isBartering()}, {@link #getBarterTicks()} (ticks since bartering started, 0 when idle);
 * extension: {@link #isAngry()} (synced), the examined ingot is the main-hand item.
 */
public class GoldenRookEntity extends PathfinderMob {
    public static final ResourceKey<LootTable> BARTER_LOOT =
            ResourceKey.create(Registries.LOOT_TABLE, TheChessPeaDoor.id("gameplay/golden_rook_barter"));
    public static final int BARTER_TICKS = 60;
    public static final int ANGER_TICKS = 1200;
    public static final double SEEK_RANGE = 12.0;

    private static final EntityDataAccessor<Boolean> DATA_BARTERING =
            SynchedEntityData.defineId(GoldenRookEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> DATA_ANGRY =
            SynchedEntityData.defineId(GoldenRookEntity.class, EntityDataSerializers.BOOLEAN);
    private int barterStart = -1;
    private int barterTimer;
    private int angryTicks;
    @Nullable
    private UUID barterPlayer;

    public GoldenRookEntity(EntityType<? extends GoldenRookEntity> type, Level level) {
        super(type, level);
        this.xpReward = 3;
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Mob.createMobAttributes()
                .add(Attributes.MAX_HEALTH, 30.0)
                .add(Attributes.MOVEMENT_SPEED, 0.2)
                .add(Attributes.FOLLOW_RANGE, 16.0)
                .add(Attributes.TEMPT_RANGE, 10.0)
                .add(Attributes.KNOCKBACK_RESISTANCE, 0.4)
                .add(Attributes.STEP_HEIGHT, 1.0);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(DATA_BARTERING, false);
        builder.define(DATA_ANGRY, false);
    }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> accessor) {
        super.onSyncedDataUpdated(accessor);
        if (DATA_BARTERING.equals(accessor)) barterStart = isBartering() ? tickCount : -1;
    }

    public boolean isBartering() { return this.entityData.get(DATA_BARTERING); }

    public void setBartering(boolean v) {
        this.entityData.set(DATA_BARTERING, v);
        barterStart = v ? tickCount : -1;
    }

    public int getBarterTicks() { return barterStart < 0 ? 0 : tickCount - barterStart; }

    public boolean isAngry() { return this.entityData.get(DATA_ANGRY); }

    /** Can it take a gold ingot right now? */
    public boolean canBarter() {
        return isAlive() && !isBartering() && !isAngry();
    }

    // ---------------------------------------------------------------- goals

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(0, new FloatGoal(this));
        this.goalSelector.addGoal(1, new PanicGoal(this, 1.6));
        this.goalSelector.addGoal(2, new AvoidEntityGoal<>(this, Player.class, e -> isAngry(), 12.0F, 1.2, 1.6,
                e -> e instanceof Player p && !p.isSpectator()));
        this.goalSelector.addGoal(3, new BarterGoal());
        this.goalSelector.addGoal(4, new SeekGoldGoal());
        this.goalSelector.addGoal(5, new TemptGoal(this, 1.0, s -> s.is(Items.GOLD_INGOT) && canBarter(), false));
        this.goalSelector.addGoal(6, new WaterAvoidingRandomStrollGoal(this, 0.8));
        this.goalSelector.addGoal(7, new LookAtPlayerGoal(this, Player.class, 10.0F));
        this.goalSelector.addGoal(8, new RandomLookAroundGoal(this));
    }

    /** Stands still and examines the ingot while bartering. */
    private class BarterGoal extends Goal {
        BarterGoal() {
            setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK, Flag.JUMP));
        }

        @Override
        public boolean canUse() {
            return isBartering();
        }

        @Override
        public void start() {
            getNavigation().stop();
        }

        @Override
        public void tick() {
            getNavigation().stop();
            getLookControl().setLookAt(getX() + getLookAngle().x, getEyeY() - 0.6, getZ() + getLookAngle().z);
        }
    }

    /** Walks to the nearest gold ingot lying around. */
    private class SeekGoldGoal extends Goal {
        @Nullable
        private ItemEntity item;
        private int recheck;

        SeekGoldGoal() {
            setFlags(EnumSet.of(Flag.MOVE));
        }

        @Override
        public boolean canUse() {
            if (!canBarter() || --recheck > 0) return false;
            recheck = 10;
            item = nearestGold(SEEK_RANGE);
            return item != null;
        }

        @Override
        public boolean canContinueToUse() {
            return item != null && item.isAlive() && canBarter() && !getNavigation().isDone();
        }

        @Override
        public void start() {
            if (item != null) getNavigation().moveTo(item, 1.1);
        }

        @Override
        public void stop() {
            item = null;
        }
    }

    @Nullable
    private ItemEntity nearestGold(double range) {
        List<ItemEntity> items = level().getEntitiesOfClass(ItemEntity.class, getBoundingBox().inflate(range, 4.0, range),
                e -> e.isAlive() && e.getItem().is(Items.GOLD_INGOT));
        ItemEntity best = null;
        double bestD = Double.MAX_VALUE;
        for (ItemEntity e : items) {
            double d = distanceToSqr(e);
            if (d < bestD) {
                bestD = d;
                best = e;
            }
        }
        return best;
    }

    // ---------------------------------------------------------------- barter logic (server)

    @Override
    protected void customServerAiStep(ServerLevel level) {
        super.customServerAiStep(level);
        if (angryTicks > 0 && --angryTicks == 0) this.entityData.set(DATA_ANGRY, false);
        if (isBartering()) {
            barterTimer++;
            if (barterTimer % 15 == 0) {
                level.sendParticles(new ItemParticleOption(ParticleTypes.ITEM, new ItemStack(Items.GOLD_INGOT)),
                        getX(), getY() + 1.3, getZ(), 3, 0.25, 0.2, 0.25, 0.02);
            }
            if (barterTimer >= BARTER_TICKS) finishBarter(level);
            return;
        }
        if (canBarter()) {
            // pick up a thrown gold ingot it touches (independent of mobGriefing - it is a trade, not looting)
            for (ItemEntity e : level.getEntitiesOfClass(ItemEntity.class, getBoundingBox().inflate(0.8, 0.3, 0.8),
                    e -> e.isAlive() && !e.hasPickUpDelay() && e.getItem().is(Items.GOLD_INGOT))) {
                ItemStack stack = e.getItem();
                take(e, 1);
                ItemStack one = stack.split(1);
                if (stack.isEmpty()) e.discard();
                else e.setItem(stack);
                Entity owner = e.getOwner();
                startBarter(level, one, owner instanceof Player p ? p : null);
                break;
            }
        }
    }

    private void startBarter(ServerLevel level, ItemStack gold, @Nullable Player giver) {
        setItemSlot(EquipmentSlot.MAINHAND, gold);
        setGuaranteedDrop(EquipmentSlot.MAINHAND);
        barterPlayer = giver == null ? null : giver.getUUID();
        barterTimer = 0;
        setBartering(true);
        getNavigation().stop();
        level.playSound(null, getX(), getY(), getZ(), ModSounds.GOLDEN_ROOK_ACCEPT, SoundSource.NEUTRAL, 1.0F, 1.0F);
        level.playSound(null, getX(), getY(), getZ(), ModSounds.GOLDEN_ROOK_BARTER, SoundSource.NEUTRAL, 0.9F,
                0.9F + random.nextFloat() * 0.2F);
    }

    private void finishBarter(ServerLevel level) {
        setBartering(false);
        setItemSlot(EquipmentSlot.MAINHAND, ItemStack.EMPTY);
        LootTable table = level.getServer().reloadableRegistries().getLootTable(BARTER_LOOT);
        List<ItemStack> loot = table.getRandomItems(new LootParams.Builder(level)
                .withParameter(LootContextParams.THIS_ENTITY, this).create(LootContextParamSets.PIGLIN_BARTER));
        Player giver = barterPlayer == null ? null : level.getPlayerByUUID(barterPlayer);
        if (giver == null || giver.distanceToSqr(this) > 32 * 32) giver = level.getNearestPlayer(this, 16.0);
        Vec3 toward = giver != null ? giver.position() : position().add(getLookAngle().scale(3.0));
        swing(InteractionHand.MAIN_HAND);
        for (ItemStack s : loot) BehaviorUtils.throwItem(this, s, toward.add(0.0, 1.0, 0.0));
        level.sendParticles(ModParticles.CHESS_SHARD, getX(), getY() + 1.6, getZ(), 8, 0.3, 0.2, 0.3, 0.05);
        barterPlayer = null;
    }

    /** Cancels a barter (hit / removed): the ingot falls to the ground. */
    private void cancelBarter(ServerLevel level) {
        if (!isBartering()) return;
        setBartering(false);
        ItemStack held = getMainHandItem();
        setItemSlot(EquipmentSlot.MAINHAND, ItemStack.EMPTY);
        if (!held.isEmpty()) spawnAtLocation(level, held);
        barterPlayer = null;
    }

    @Override
    protected InteractionResult mobInteract(Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (stack.is(Items.GOLD_INGOT)) {
            if (!canBarter()) {
                if (level() instanceof ServerLevel sl) playRefuse(sl);
                return InteractionResult.FAIL;
            }
            if (level() instanceof ServerLevel sl) {
                ItemStack one = stack.consumeAndReturn(1, player);
                startBarter(sl, one, player);
            }
            return InteractionResult.SUCCESS;
        }
        if (!stack.isEmpty() && level() instanceof ServerLevel sl && player.isShiftKeyDown()) {
            playRefuse(sl);
            return InteractionResult.SUCCESS;
        }
        return super.mobInteract(player, hand);
    }

    private void playRefuse(ServerLevel level) {
        level.playSound(null, getX(), getY(), getZ(), ModSounds.GOLDEN_ROOK_REFUSE, SoundSource.NEUTRAL, 1.0F, 1.0F);
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
        boolean hurt = super.hurtServer(level, source, amount);
        if (hurt && source.getEntity() instanceof Player && isAlive()) {
            angryTicks = ANGER_TICKS;
            this.entityData.set(DATA_ANGRY, true);
            cancelBarter(level);
            playRefuse(level);
        }
        return hurt;
    }

    @Override
    public void die(DamageSource source) {
        if (level() instanceof ServerLevel sl) cancelBarter(sl);
        super.die(source);
    }

    // ---------------------------------------------------------------- persistence, sounds, spawning

    @Override
    protected void addAdditionalSaveData(net.minecraft.world.level.storage.ValueOutput output) {
        super.addAdditionalSaveData(output);
        output.putInt("AngryTicks", angryTicks);
    }

    @Override
    protected void readAdditionalSaveData(net.minecraft.world.level.storage.ValueInput input) {
        super.readAdditionalSaveData(input);
        angryTicks = input.getIntOr("AngryTicks", 0);
        this.entityData.set(DATA_ANGRY, angryTicks > 0);
        // a barter interrupted by saving: resume examining the ingot
        if (!getMainHandItem().isEmpty() && getMainHandItem().is(Items.GOLD_INGOT)) {
            barterTimer = 0;
            setBartering(true);
        }
    }

    @Override
    public boolean removeWhenFarAway(double distSqr) {
        return false;
    }

    @Override
    protected @Nullable SoundEvent getAmbientSound() {
        return isAngry() ? ModSounds.GOLDEN_ROOK_REFUSE : ModSounds.GOLDEN_ROOK_AMBIENT;
    }

    @Override
    public int getAmbientSoundInterval() {
        return 240;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return ModSounds.PIECE_HIT;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return ModSounds.PIECE_BREAK;
    }

    @Override
    protected void playStepSound(BlockPos pos, BlockState state) {
        this.playSound(ModSounds.PIECE_STEP, 0.3F, 1.1F + random.nextFloat() * 0.2F);
    }

    /** Natural spawn: anywhere on solid ground in the realm (any light); elsewhere only scripted (near crystals). */
    public static boolean checkGoldenRookSpawnRules(EntityType<GoldenRookEntity> type, ServerLevelAccessor level,
            EntitySpawnReason reason, BlockPos pos, RandomSource random) {
        if (reason == EntitySpawnReason.NATURAL || reason == EntitySpawnReason.CHUNK_GENERATION) {
            if (!ChessRealm.isRealm(level.getLevel())) return false;
        }
        return checkMobSpawnRules(type, level, reason, pos, random);
    }
}
