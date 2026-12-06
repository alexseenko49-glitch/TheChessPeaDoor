package com.thechesspeadoor.entity.projectile;

import com.thechesspeadoor.block.entity.ChessCrystalCoreBlockEntity;
import com.thechesspeadoor.entity.ChessMonsterEntity;
import com.thechesspeadoor.entity.creature.DiamondBirdEntity;
import com.thechesspeadoor.infection.Infection;
import com.thechesspeadoor.item.ChessCannonItem;
import com.thechesspeadoor.registry.ModEntities;
import com.thechesspeadoor.registry.ModParticles;
import com.thechesspeadoor.registry.ModSounds;
import net.minecraft.core.BlockPos;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.ThrowableProjectile;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * v3 Chess Cannon shot: a glowing white "light" orb (ARCHITECTURE.md section 24). Flies almost straight (tiny gravity,
 * 3 s lifetime), leaves a {@code cannon_light} trail and scares Chess Spiders it passes. On impact: cleanses the
 * infection within {@link #CLEANSE_RADIUS}, damages chess creatures ({@link #DIRECT_DAMAGE} direct /
 * {@link #SPLASH_DAMAGE} splash), frees a player carried by a Diamond Bird, scares spiders, cracks a crystal core.
 */
public class CannonShotEntity extends ThrowableProjectile {
    public static final double CLEANSE_RADIUS = 3.5;
    public static final float DIRECT_DAMAGE = 12.0F;
    public static final float SPLASH_DAMAGE = 6.0F;
    public static final int LIFETIME = 60;

    public CannonShotEntity(EntityType<? extends CannonShotEntity> type, Level level) {
        super(type, level);
    }

    public CannonShotEntity(Level level, LivingEntity owner) {
        this(ModEntities.CANNON_SHOT, level);
        setOwner(owner);
        setPos(owner.getX(), owner.getEyeY() - 0.15, owner.getZ());
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
    }

    @Override
    protected double getDefaultGravity() {
        return 0.004;
    }

    @Override
    public boolean isOnFire() {
        return false;
    }

    @Override
    public void tick() {
        super.tick();
        if (level() instanceof ServerLevel sl) {
            if (tickCount > LIFETIME) {
                sl.sendParticles(ModParticles.CANNON_LIGHT, getX(), getY(), getZ(), 8, 0.2, 0.2, 0.2, 0.05);
                discard();
                return;
            }
            if (tickCount % 5 == 0) ChessCannonItem.scareSpiders(sl, position(), 6.0);
        } else {
            Vec3 v = getDeltaMovement();
            for (int i = 0; i < 3; i++) {
                double f = i / 3.0;
                level().addParticle(ModParticles.CANNON_LIGHT, getX() - v.x * f, getY() - v.y * f, getZ() - v.z * f,
                        (random.nextDouble() - 0.5) * 0.02, (random.nextDouble() - 0.5) * 0.02, (random.nextDouble() - 0.5) * 0.02);
            }
        }
    }

    @Override
    protected boolean canHitEntity(Entity target) {
        // A player carried by a Diamond Bird must be able to shoot the bird he is riding: vanilla projectiles
        // never hit their owner's vehicle, which would make "shoot the bird to get free" impossible.
        if (target instanceof com.thechesspeadoor.entity.creature.DiamondBirdEntity bird && bird.isCarrying()
                && getOwner() != null && getOwner().getVehicle() == bird) {
            return bird.isAlive() && bird.canBeHitByProjectile();
        }
        return super.canHitEntity(target) && target != getOwner();
    }

    @Override
    protected void onHitEntity(EntityHitResult hit) {
        super.onHitEntity(hit);
        if (!(level() instanceof ServerLevel sl)) return;
        Entity e = hit.getEntity();
        if (e instanceof DiamondBirdEntity bird) {
            bird.onCannonHit(sl, this);
        } else if (e.getVehicle() instanceof DiamondBirdEntity bird) {
            // hit the carried player: the bird lets go, the player is not hurt
            bird.onCannonHit(sl, this);
            return;
        }
        if (Infection.isImmune(e) && e instanceof LivingEntity le && !(e instanceof ChessMonsterEntity)) {
            le.hurtServer(sl, damageSources().thrown(this, getOwner()), DIRECT_DAMAGE);
        } else if (e instanceof ChessMonsterEntity monster) {
            monster.hurtServer(sl, damageSources().thrown(this, getOwner()), DIRECT_DAMAGE * 0.5F);
        }
    }

    @Override
    protected void onHitBlock(BlockHitResult hit) {
        super.onHitBlock(hit);
        if (level() instanceof ServerLevel sl && sl.getBlockEntity(hit.getBlockPos()) instanceof ChessCrystalCoreBlockEntity core) {
            core.onCannonHit(sl);
        }
    }

    @Override
    protected void onHit(HitResult hit) {
        super.onHit(hit);
        if (!(level() instanceof ServerLevel sl) || isRemoved()) return;
        Vec3 at = hit.getLocation();
        BlockPos center = BlockPos.containing(at);
        Infection.cleanse(sl, center, CLEANSE_RADIUS);
        sl.sendParticles(ModParticles.CANNON_LIGHT, at.x, at.y, at.z, 40, 0.6, 0.6, 0.6, 0.15);
        sl.playSound(null, at.x, at.y, at.z, ModSounds.CANNON_IMPACT, SoundSource.PLAYERS, 1.4F, 0.9F + sl.random.nextFloat() * 0.2F);
        // splash: chess creatures nearby, birds let go, spiders flee
        AABB box = new AABB(at, at).inflate(CLEANSE_RADIUS);
        Entity direct = hit instanceof EntityHitResult eh ? eh.getEntity() : null;
        for (LivingEntity le : sl.getEntitiesOfClass(LivingEntity.class, box, x -> x.isAlive() && x != direct)) {
            if (le instanceof DiamondBirdEntity bird) {
                bird.onCannonHit(sl, this);
            } else if (Infection.isImmune(le) && !(le instanceof ChessMonsterEntity)) {
                le.hurtServer(sl, damageSources().thrown(this, getOwner()), SPLASH_DAMAGE);
            }
        }
        ChessCannonItem.scareSpiders(sl, at, 16.0);
        discard();
    }
}
