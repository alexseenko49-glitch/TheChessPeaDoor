package com.thechesspeadoor.entity.miner;

import com.thechesspeadoor.entity.piece.PieceAction;
import com.thechesspeadoor.entity.piece.PieceKind;
import com.thechesspeadoor.registry.ModSounds;
import com.thechesspeadoor.world.ChessRealm;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import org.jetbrains.annotations.Nullable;

/**
 * v4 Pawn Miner (ARCHITECTURE.md section 27): a pawn with a glowing "??" on its back that spawns in mines/caves even
 * without infection and digs toward the player VERY fast (dig speed x6, hardness cap 3.5: stone, deepslate, ores,
 * wood, cobblestone... but never obsidian etc. - all breaking goes through {@link MinerBlockBreaking}). Senses
 * survival players within 32 blocks through walls, weak melee (4), 16 HP.
 * RENDER CONTRACT: inherited getKind()/getAction()/getActionTicks() (MINE while digging, WALK while chasing).
 */
public class PawnMinerEntity extends AbstractMinerEntity {
    public static final double SENSE_RANGE = 32.0;
    /** Natural overworld spawns only below this height (caves). */
    public static final int MAX_NATURAL_Y = 40;

    public PawnMinerEntity(EntityType<? extends PawnMinerEntity> type, Level level) {
        super(type, level);
        this.xpReward = 6;
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 16.0)
                .add(Attributes.MOVEMENT_SPEED, 0.3)
                .add(Attributes.ATTACK_DAMAGE, 4.0)
                .add(Attributes.FOLLOW_RANGE, 48.0)
                .add(Attributes.STEP_HEIGHT, 1.0);
    }

    @Override
    protected float hardnessCap() {
        return 3.5F;
    }

    @Override
    protected float digSpeed() {
        return 6.0F;
    }

    @Override
    protected SoundEvent digSound() {
        return ModSounds.PAWN_MINER_DIG;
    }

    /** Impatient: starts digging almost as soon as the way is blocked. */
    @Override
    protected int digPatienceUnreachable() {
        return 10;
    }

    @Override
    protected int digPatienceStuck() {
        return 20;
    }

    @Override
    protected void tickPiece(ServerLevel level, @Nullable LivingEntity target) {
        if (target == null && tickCount % 10 == 0) {
            // like the diamond rook: a player who walled himself in is invisible to the line-of-sight target goal,
            // but the pawn hears him through the stone
            Player p = level.getNearestPlayer(getX(), getY(), getZ(), SENSE_RANGE,
                    e -> e instanceof Player pl && !pl.isCreative() && !pl.isSpectator() && pl.isAlive());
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
        if (meleeIfClose(level, target, 1.2, 16)) {
            cancelMining(level);
            return;
        }
        chaseOrDig(level, target, 1.15);
    }

    @Override
    protected @Nullable SoundEvent getAmbientSound() {
        return ModSounds.PAWN_MINER_AMBIENT;
    }

    @Override
    public int getAmbientSoundInterval() {
        return 200;
    }

    @Override
    public PieceKind getKind() {
        return PieceKind.PAWN;
    }

    /**
     * Natural spawn rule: in the overworld only underground (below y = {@value #MAX_NATURAL_Y}, no sky, dark like any
     * monster); in the Chess Realm wherever monsters may spawn.
     */
    public static boolean checkPawnMinerSpawnRules(EntityType<? extends Monster> type, ServerLevelAccessor level,
            EntitySpawnReason reason, BlockPos pos, RandomSource random) {
        if (reason == EntitySpawnReason.NATURAL && !ChessRealm.isRealm(level.getLevel())) {
            if (pos.getY() >= MAX_NATURAL_Y || level.canSeeSky(pos)) return false;
        }
        return checkMonsterSpawnRules(type, level, reason, pos, random);
    }
}
