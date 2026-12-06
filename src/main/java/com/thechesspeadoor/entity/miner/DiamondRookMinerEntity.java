package com.thechesspeadoor.entity.miner;

import com.thechesspeadoor.entity.piece.PieceAction;
import com.thechesspeadoor.entity.piece.PieceKind;
import com.thechesspeadoor.registry.ModSounds;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * v3 Diamond Rook Miner (ARCHITECTURE.md section 21): a diamond rook in a miner's helmet with a diamond pickaxe.
 * Slow and relentless: walks to the player and, when walls / fortifications are in the way (no path, or stuck),
 * tunnels straight through them toward the player ({@link PieceAction#MINE}, hardness-based break time, cap 6 =
 * anything up to iron blocks; never obsidian). Heavy melee (9) with a big shove; knockback-immune.
 * RENDER CONTRACT: inherited getKind()/getAction()/getActionTicks().
 */
public class DiamondRookMinerEntity extends AbstractMinerEntity {
    public DiamondRookMinerEntity(EntityType<? extends DiamondRookMinerEntity> type, Level level) {
        super(type, level);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 80.0)
                .add(Attributes.MOVEMENT_SPEED, 0.24)
                .add(Attributes.ATTACK_DAMAGE, 9.0)
                .add(Attributes.FOLLOW_RANGE, 72.0)
                .add(Attributes.ARMOR, 8.0)
                .add(Attributes.KNOCKBACK_RESISTANCE, 1.0)
                .add(Attributes.STEP_HEIGHT, 1.0);
    }

    @Override
    protected float hardnessCap() {
        return 6.0F;
    }

    @Override
    protected float digSpeed() {
        return 1.3F;
    }

    @Override
    protected void tickPiece(ServerLevel level, @Nullable LivingEntity target) {
        if (target == null && tickCount % 20 == 0) {
            // A player who walled himself in is invisible to the vanilla (line-of-sight) target goal, but the rook
            // hears him behind the stone and starts tunnelling: sense survival players within 32 blocks through walls.
            net.minecraft.world.entity.player.Player p = level.getNearestPlayer(getX(), getY(), getZ(), 32.0,
                    e -> e instanceof net.minecraft.world.entity.player.Player pl && !pl.isCreative() && !pl.isSpectator() && pl.isAlive());
            if (p != null) {
                setTarget(p);
                target = p;
            }
        }
        if (target == null) {
            if (!tickMining(level)) setAction(getNavigation().isInProgress() ? PieceAction.WALK : PieceAction.IDLE);
            return;
        }
        getLookControl().setLookAt(target, 30.0F, 30.0F);
        if (meleeIfClose(level, target, 1.6, 24)) {
            Vec3 dir = target.position().subtract(position());
            shove(target, new Vec3(dir.x, 0, dir.z).normalize(), 1.1, 0.35);
            cancelMining(level);
            return;
        }
        chaseOrDig(level, target, 1.0);
    }

    @Override
    protected @Nullable SoundEvent getAmbientSound() {
        return ModSounds.ROOK_MINER_AMBIENT;
    }

    @Override
    public int getAmbientSoundInterval() {
        return 160;
    }

    @Override
    public PieceKind getKind() {
        return PieceKind.ROOK;
    }
}
