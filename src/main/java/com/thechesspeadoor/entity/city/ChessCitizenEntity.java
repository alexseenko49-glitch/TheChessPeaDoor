package com.thechesspeadoor.entity.city;

import com.thechesspeadoor.registry.ModBlocks;
import com.thechesspeadoor.registry.ModItems;
import com.thechesspeadoor.registry.ModSounds;
import com.thechesspeadoor.world.ChessRealm;
import com.thechesspeadoor.world.RealmClock;
import java.util.EnumSet;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.tags.EnchantmentTags;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.AgeableMob;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.AvoidEntityGoal;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.InteractGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.LookAtTradingPlayerGoal;
import net.minecraft.world.entity.ai.goal.PanicGoal;
import net.minecraft.world.entity.ai.goal.TradeWithPlayerGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.npc.villager.AbstractVillager;
import net.minecraft.world.entity.npc.villager.VillagerTrades;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.trading.ItemCost;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.item.trading.MerchantOffers;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import org.jetbrains.annotations.Nullable;

/**
 * v7 inhabitant of the Chess City (ARCHITECTURE.md §45): a pawn-shaped townsperson that trades through the vanilla
 * merchant screen (emeralds and gold). Four trade sets by {@link #getTrade()}; flees hostiles, goes home at night,
 * calls the rook guards when a player hurts it.
 * RENDER CONTRACT: {@link #getTrade()} 0..3 = 0 farmer (straw hat), 1 smith (apron), 2 scribe (glasses/book),
 * 3 jeweller (gold chain); {@link #isUnhappy()} (head shake, vanilla) ; trading = {@link #isTrading()} (vanilla).
 */
public class ChessCitizenEntity extends AbstractVillager {
    public static final int TRADES = 4;
    public static final int FARMER = 0, SMITH = 1, SCRIBE = 2, JEWELLER = 3;
    private static final EntityDataAccessor<Byte> DATA_TRADE =
            SynchedEntityData.defineId(ChessCitizenEntity.class, EntityDataSerializers.BYTE);

    @Nullable
    private BlockPos home;

    public ChessCitizenEntity(EntityType<? extends ChessCitizenEntity> type, Level level) {
        super(type, level);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Mob.createMobAttributes().add(Attributes.MAX_HEALTH, 20.0).add(Attributes.MOVEMENT_SPEED, 0.5);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(DATA_TRADE, (byte) 0);
    }

    public int getTrade() { return Math.floorMod(this.entityData.get(DATA_TRADE), TRADES); }

    public void setTrade(int t) {
        int nt = Math.floorMod(t, TRADES);
        if (nt != getTrade() && this.offers != null) this.offers = null; // rebuilt lazily for the new trade
        this.entityData.set(DATA_TRADE, (byte) nt);
    }

    public boolean isUnhappy() { return getUnhappyCounter() > 0; }

    public void setHome(BlockPos pos) { this.home = pos == null ? null : pos.immutable(); }

    @Nullable
    public BlockPos getHome() { return home; }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(0, new FloatGoal(this));
        this.goalSelector.addGoal(1, new TradeWithPlayerGoal(this));
        this.goalSelector.addGoal(1, new AvoidEntityGoal<>(this, LivingEntity.class, e -> e instanceof Enemy,
                10.0F, 0.5, 0.65, e -> true));
        this.goalSelector.addGoal(1, new PanicGoal(this, 0.65));
        this.goalSelector.addGoal(1, new LookAtTradingPlayerGoal(this));
        this.goalSelector.addGoal(3, new GoHomeGoal());
        this.goalSelector.addGoal(8, new WaterAvoidingRandomStrollGoal(this, 0.35) {
            @Override
            public boolean canUse() { return !isNight() && super.canUse(); }
        });
        this.goalSelector.addGoal(9, new InteractGoal(this, Player.class, 3.0F, 1.0F));
        this.goalSelector.addGoal(10, new LookAtPlayerGoal(this, Mob.class, 8.0F));
    }

    /** Night = vanilla darkness, or the realm's NIGHT/TRIAN phase. */
    public boolean isNight() {
        if (level() instanceof ServerLevel sl && ChessRealm.isRealm(sl)) return RealmClock.get(sl).phase() != RealmClock.Phase.DAY;
        return level().isDarkOutside();
    }

    @Override
    public SpawnGroupData finalizeSpawn(ServerLevelAccessor level, DifficultyInstance difficulty, EntitySpawnReason reason,
            @Nullable SpawnGroupData data) {
        if (reason != EntitySpawnReason.STRUCTURE) setTrade(random.nextInt(TRADES));
        if (home == null) setHome(blockPosition());
        setPersistenceRequired();
        return super.finalizeSpawn(level, difficulty, reason, data);
    }

    @Override
    public void aiStep() {
        super.aiStep();
        if (!level().isClientSide() && home != null && tickCount % 40 == 0) {
            // Wander around the home by day, stay in by night.
            setHomeTo(home, isNight() ? 3 : 28);
        }
    }

    @Override
    public InteractionResult mobInteract(Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (stack.is(ModItems.CHESS_CITIZEN_SPAWN_EGG) || !isAlive() || isTrading() || isBaby()) {
            return super.mobInteract(player, hand);
        }
        if (!level().isClientSide()) {
            if (getOffers().isEmpty()) {
                setUnhappyCounter(40);
                makeSound(ModSounds.CHESS_CITIZEN_NO);
                return InteractionResult.CONSUME;
            }
            setTradingPlayer(player);
            openTradingScreen(player, getDisplayName(), 1);
        }
        return InteractionResult.SUCCESS;
    }

    // ------------------------------------------------------------------ trades

    private static MerchantOffer sell(ItemCost price, ItemStack result, int uses) {
        return new MerchantOffer(price, Optional.empty(), result, uses, 2, 0.05F);
    }

    private static MerchantOffer sell(ItemCost price, ItemCost price2, ItemStack result, int uses) {
        return new MerchantOffer(price, Optional.of(price2), result, uses, 5, 0.05F);
    }

    private static ItemCost cost(net.minecraft.world.level.ItemLike item, int count) { return new ItemCost(item, count); }

    private static ItemStack stack(net.minecraft.world.level.ItemLike item, int count) { return new ItemStack(item, count); }

    @Override
    protected void updateTrades(ServerLevel level) {
        MerchantOffers o = getOffers();
        switch (getTrade()) {
            case FARMER -> {
                o.add(sell(cost(Items.EMERALD, 1), stack(ModItems.CHESS_BERRIES, 8), 16));
                o.add(sell(cost(Items.EMERALD, 1), stack(ModItems.COOKED_CHECKER_PORK, 4), 12));
                o.add(sell(cost(Items.EMERALD, 1), stack(ModItems.EBONY_EGG, 4), 12));
                o.add(sell(cost(Items.EMERALD, 2), stack(ModItems.CHESS_BERRY_PIE, 3), 12));
                o.add(sell(cost(Items.GOLD_INGOT, 1), stack(ModBlocks.IVORY_BIRCH.sapling, 2), 8));
                o.add(sell(cost(Items.GOLD_INGOT, 1), stack(ModBlocks.EBONY_PINE.sapling, 2), 8));
                o.add(sell(cost(Items.GOLD_INGOT, 1), stack(ModBlocks.EBONY_WILLOW.sapling, 2), 8));
                o.add(sell(cost(Items.GOLD_INGOT, 1), stack(ModBlocks.CHESS_OAK_SAPLING, 2), 8));
                o.add(sell(cost(ModItems.RAW_CHECKER_PORK, 10), stack(Items.EMERALD, 1), 16));
                o.add(sell(cost(Items.WHEAT, 20), stack(Items.EMERALD, 1), 16));
            }
            case SMITH -> {
                o.add(sell(cost(Items.EMERALD, 1), stack(ModItems.ROOKITE_NUGGET, 4), 16));
                o.add(sell(cost(Items.GOLD_INGOT, 3), stack(ModItems.ROOKITE_INGOT, 1), 12));
                o.add(sell(cost(ModItems.RAW_ROOKITE, 6), stack(Items.EMERALD, 2), 16));
                o.add(sell(cost(Items.COAL, 15), stack(Items.EMERALD, 1), 16));
                o.add(sell(cost(Items.EMERALD, 6), cost(Items.GOLD_INGOT, 2), stack(ModItems.ROOKITE_PICKAXE, 1), 3));
                o.add(sell(cost(Items.EMERALD, 7), cost(Items.GOLD_INGOT, 2), stack(ModItems.ROOKITE_SWORD, 1), 3));
                o.add(sell(cost(Items.EMERALD, 3), stack(ModBlocks.TRIAN_LANTERN, 1), 8));
            }
            case SCRIBE -> {
                o.add(sell(cost(Items.PAPER, 24), stack(Items.EMERALD, 1), 16));
                o.add(sell(cost(Items.EMERALD, 1), stack(Items.BOOK, 2), 12));
                VillagerTrades.ItemListing books = new VillagerTrades.EnchantBookForEmeralds(5, EnchantmentTags.TRADEABLE);
                for (int i = 0; i < 3; i++) {
                    MerchantOffer book = books.getOffer(level, this, random);
                    if (book != null) o.add(book);
                }
                o.add(sell(cost(Items.EMERALD, 8), cost(Items.GOLD_INGOT, 4), stack(ModItems.TRIAN_COMPASS, 1), 2));
                o.add(sell(cost(Items.EMERALD, 2), stack(ModItems.TRIAN_TONIC, 1), 6));
            }
            default -> { // JEWELLER
                o.add(sell(cost(Items.GOLD_INGOT, 3), stack(Items.EMERALD, 1), 24));
                o.add(sell(cost(Items.EMERALD, 2), stack(Items.GOLD_INGOT, 1), 24));
                o.add(sell(cost(Items.GOLD_NUGGET, 27), stack(Items.EMERALD, 1), 16));
                o.add(sell(cost(ModItems.TRIAN_SHARD, 4), stack(Items.EMERALD, 1), 16));
                o.add(sell(cost(Items.EMERALD, 3), stack(ModItems.TRIAN_SHARD, 1), 12));
                o.add(sell(cost(Items.EMERALD, 4), stack(Items.QUARTZ, 8), 12));
                o.add(new MerchantOffer(cost(ModItems.BLACK_CROWN, 1), Optional.empty(), stack(Items.EMERALD_BLOCK, 8), 3, 30, 0.0F));
                o.add(new MerchantOffer(cost(ModItems.BLACK_CROWN, 1), Optional.empty(), stack(Items.GOLD_BLOCK, 12), 3, 30, 0.0F));
            }
        }
    }

    @Override
    protected void rewardTradeXp(MerchantOffer offer) {
        if (offer.shouldRewardExp()) {
            level().addFreshEntity(new ExperienceOrb(level(), getX(), getY() + 0.5, getZ(), 2 + random.nextInt(4)));
        }
    }

    @Override
    public boolean showProgressBar() { return false; }

    @Override
    public AgeableMob getBreedOffspring(ServerLevel level, AgeableMob other) { return null; }

    @Override
    public boolean removeWhenFarAway(double d) { return false; }

    // ------------------------------------------------------------------ guards

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
        boolean hurt = super.hurtServer(level, source, amount);
        if (hurt) {
            Entity attacker = source.getEntity();
            if (attacker instanceof LivingEntity living && attacker != this) alertGuards(level, this, living);
        }
        return hurt;
    }

    /** Tells every rook guard within 32 blocks that {@code attacker} hurt a citizen or guard. */
    public static void alertGuards(ServerLevel level, Entity victim, LivingEntity attacker) {
        AABB box = victim.getBoundingBox().inflate(32.0, 12.0, 32.0);
        for (RookGuardEntity guard : level.getEntitiesOfClass(RookGuardEntity.class, box, Entity::isAlive)) {
            guard.provoke(attacker);
        }
    }

    // ------------------------------------------------------------------ save

    @Override
    protected void addAdditionalSaveData(ValueOutput out) {
        super.addAdditionalSaveData(out);
        out.putInt("Trade", getTrade());
        out.storeNullable("Home", BlockPos.CODEC, home);
    }

    @Override
    protected void readAdditionalSaveData(ValueInput in) {
        super.readAdditionalSaveData(in);
        this.entityData.set(DATA_TRADE, (byte) Math.floorMod(in.getIntOr("Trade", 0), TRADES));
        this.home = in.read("Home", BlockPos.CODEC).orElse(null);
    }

    // ------------------------------------------------------------------ sounds

    @Override
    protected SoundEvent getAmbientSound() { return isTrading() ? ModSounds.CHESS_CITIZEN_TRADE : ModSounds.CHESS_CITIZEN_AMBIENT; }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) { return ModSounds.CHESS_CITIZEN_HURT; }

    @Override
    protected SoundEvent getDeathSound() { return ModSounds.CHESS_CITIZEN_HURT; }

    @Override
    protected SoundEvent getTradeUpdatedSound(boolean yes) { return yes ? ModSounds.CHESS_CITIZEN_TRADE : ModSounds.CHESS_CITIZEN_NO; }

    @Override
    public SoundEvent getNotifyTradeSound() { return ModSounds.CHESS_CITIZEN_TRADE; }

    // ------------------------------------------------------------------ goals

    /** At night walk back to the house and stay there. */
    private class GoHomeGoal extends Goal {
        private int recalc;

        GoHomeGoal() { setFlags(EnumSet.of(Goal.Flag.MOVE)); }

        @Override
        public boolean canUse() {
            return home != null && !isTrading() && isNight() && home.distToCenterSqr(position()) > 4.0;
        }

        @Override
        public boolean canContinueToUse() { return canUse(); }

        @Override
        public void start() { recalc = 0; }

        @Override
        public void tick() {
            if (home == null) return;
            if (--recalc <= 0) {
                recalc = 20;
                if (home.distToCenterSqr(position()) > 64 * 64) {
                    // Too far to path: just snap home if the chunk is loaded (e.g. lured away / pushed).
                    if (level().isLoaded(home)) snapTo(home.getX() + 0.5, home.getY(), home.getZ() + 0.5, getYRot(), getXRot());
                } else {
                    getNavigation().moveTo(home.getX() + 0.5, home.getY(), home.getZ() + 0.5, 0.5);
                }
            }
        }

        @Override
        public void stop() { getNavigation().stop(); }
    }
}
