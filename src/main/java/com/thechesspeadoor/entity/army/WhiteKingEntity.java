package com.thechesspeadoor.entity.army;

import com.thechesspeadoor.entity.piece.AbstractChessPieceEntity;
import com.thechesspeadoor.entity.piece.PieceKind;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.TicketType;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.animal.golem.IronGolem;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * v7 White King (ARCHITECTURE.md §47): very rare; once tamed, Shift + right-click by its owner opens the
 * Army Command screen. The king is the army's brain: it holds the base and the single active raid, leads the march,
 * keeps the marching army's chunks loaded and advances the raid phases.
 * RENDER CONTRACT: as {@link WhitePieceEntity}; {@code PieceAction.COMMAND} while an order is being given.
 */
public class WhiteKingEntity extends WhitePieceEntity {
    /** Army = owner's tamed white pieces within this many blocks of the king. */
    public static final double ARMY_RANGE = 96.0;
    @Nullable
    private ArmyRaid raid;
    private BlockPos marchCheckPos = BlockPos.ZERO;

    public WhiteKingEntity(EntityType<? extends WhiteKingEntity> type, Level level) {
        super(type, level, PieceKind.KING);
    }

    @Nullable
    public ArmyRaid getRaid() { return raid; }

    public void setRaid(@Nullable ArmyRaid raid) { this.raid = raid; }

    @Override
    protected void customServerAiStep(ServerLevel level) {
        super.customServerAiStep(level);
        if (!isTame()) return;
        UUID owner = ownerUUID();
        if (owner != null && tickCount % 20 == 0) ArmyManager.registerKing(this, owner);
        if (raid != null) tickRaid(level, owner);
    }

    @Override
    public void remove(RemovalReason reason) {
        super.remove(reason);
        ArmyManager.unregisterKing(this);
    }

    private void tickRaid(ServerLevel level, @Nullable UUID owner) {
        ArmyRaid r = raid;
        r.phaseTicks++;
        if (tickCount % 20 == 0) {
            // Like an ender pearl: keep the army's chunks loaded and ticking while away from the player.
            level.getChunkSource().addTicketWithRadius(TicketType.ENDER_PEARL, new ChunkPos(blockPosition()), 2);
        }
        if (tickCount % 20 != 0) return;
        switch (r.phase) {
            case MARCH -> {
                double dx = r.target.getX() + 0.5 - getX(), dz = r.target.getZ() + 0.5 - getZ();
                double arrive = Math.max(12.0, Math.min(r.box.getXSpan(), r.box.getZSpan()) / 2.0);
                if (dx * dx + dz * dz < arrive * arrive || r.box.inflatedBy(2).isInside(blockPosition())) {
                    r.setPhase(ArmyRaid.Phase.FIGHT);
                    ArmyManager.tellOwner(this, "gui.thechesspeadoor.army.msg.arrived");
                    ArmyManager.horn(level, this);
                }
            }
            case FIGHT -> {
                if (r.capture) {
                    tickCapture(level, r, owner);
                    return;
                }
                int enemies = countEnemies(level, r);
                boolean castleWon = !r.village() && r.enemyKingDead;
                if (enemies == 0 || castleWon && enemies < 3) r.quietChecks++;
                else r.quietChecks = 0;
                if (r.quietChecks >= 3 || r.phaseTicks > 20 * 180) {
                    r.chests = ArmyManager.findContainers(level, r.box);
                    r.setPhase(ArmyRaid.Phase.LOOT);
                    ArmyManager.tellOwner(this, "gui.thechesspeadoor.army.msg.looting");
                }
            }
            case LOOT -> {
                if (r.chests == null) r.chests = ArmyManager.findContainers(level, r.box);
                if (r.allLooted() || r.phaseTicks > 20 * 120) {
                    r.setPhase(ArmyRaid.Phase.RETURN);
                    ArmyManager.tellOwner(this, "gui.thechesspeadoor.army.msg.returning");
                }
            }
            case RETURN -> {
                double dx = r.home.getX() + 0.5 - getX(), dz = r.home.getZ() + 0.5 - getZ();
                if (dx * dx + dz * dz < 64.0) finishRaid(level, owner);
            }
        }
    }

    /** §52 capture: castle → its King must die; outpost → all black pieces/sentinels; village → all iron golems. */
    private void tickCapture(ServerLevel level, ArmyRaid r, @Nullable UUID owner) {
        AABB box = AABB.of(r.box.inflatedBy(8));
        Territories.Kind kind = Territories.Kind.byId(r.structureKind);
        boolean won;
        if (kind == Territories.Kind.VILLAGE) {
            won = level.getEntitiesOfClass(IronGolem.class, box, LivingEntity::isAlive).isEmpty();
        } else {
            boolean kingAlive = !level.getEntitiesOfClass(LivingEntity.class, box,
                    e -> e.isAlive() && e.getTags().contains(com.thechesspeadoor.world.structure.RealmBuilder.CASTLE_KING_TAG)).isEmpty();
            int garrison = level.getEntitiesOfClass(LivingEntity.class, box, e -> e.isAlive() && TerritoryManager.isBlackGarrison(e)).size();
            won = kind == Territories.Kind.CASTLE ? (r.enemyKingDead || !kingAlive) && garrison < 3 : garrison == 0;
        }
        if (won) r.quietChecks++;
        else r.quietChecks = 0;
        if (r.quietChecks >= 3 && owner != null) {
            Territories.Territory terr = TerritoryManager.capture(level, owner, kind, r.box, "title.thechesspeadoor.territory.captured");
            List<WhitePieceEntity> army = ArmyManager.members(level, this).stream().filter(WhitePieceEntity::isCommandable).toList();
            TerritoryManager.assignGarrison(army, terr);
            r.setPhase(ArmyRaid.Phase.RETURN);
            ArmyManager.tellOwner(this, "gui.thechesspeadoor.army.msg.captured");
            ArmyManager.horn(level, this);
        } else if (r.phaseTicks > 20 * 240) {
            r.setPhase(ArmyRaid.Phase.RETURN);
            ArmyManager.tellOwner(this, "gui.thechesspeadoor.army.msg.capture_failed");
        }
    }

    private int countEnemies(ServerLevel level, ArmyRaid r) {
        AABB box = AABB.of(r.box.inflatedBy(8));
        List<LivingEntity> list = level.getEntitiesOfClass(LivingEntity.class, box, e -> e.isAlive()
                && !(e instanceof AbstractChessPieceEntity a && a.isPrisoner())
                && (e instanceof Enemy || e instanceof AbstractChessPieceEntity || r.village() && e instanceof IronGolem));
        return list.size();
    }

    /** End of a raid: everybody deposits their loot at the base and goes back to guarding (or following). */
    public void finishRaid(ServerLevel level, @Nullable UUID owner) {
        raid = null;
        for (WhitePieceEntity p : ArmyManager.members(level, this)) {
            if (p.getOrder() == ArmyOrder.RAID) p.setOrder(p.getBase() != null ? ArmyOrder.GUARD : ArmyOrder.FOLLOW);
            p.setDepositPending(true);
        }
        ArmyManager.tellOwner(this, "gui.thechesspeadoor.army.msg.done");
        ArmyManager.horn(level, this);
    }

    /** The king's own walking during MARCH / RETURN: waypoints 16 blocks apart on the surface; unstick by teleport. */
    void leadMarch(ServerLevel level, ArmyRaid r) {
        BlockPos dest = r.destination();
        Vec3 to = new Vec3(dest.getX() + 0.5 - getX(), 0, dest.getZ() + 0.5 - getZ());
        double dist = to.length();
        BlockPos way;
        if (dist > 20) {
            Vec3 step = to.normalize().scale(16);
            way = BlockPos.containing(getX() + step.x, getY(), getZ() + step.z);
        } else {
            way = dest;
        }
        if (!level.isLoaded(way)) {
            level.getChunkSource().addTicketWithRadius(TicketType.ENDER_PEARL, new ChunkPos(way), 1);
            return;
        }
        way = new BlockPos(way.getX(), level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, way.getX(), way.getZ()), way.getZ());
        if (tickCount % 20 == 0) getNavigation().moveTo(way.getX() + 0.5, way.getY(), way.getZ() + 0.5, 1.0);
        if (tickCount % 100 == 0) {
            if (blockPosition().distSqr(marchCheckPos) < 9) teleportNear(way, true);
            marchCheckPos = blockPosition();
        }
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput out) {
        super.addAdditionalSaveData(out);
        if (raid != null) raid.save(out.child("Raid"));
    }

    @Override
    protected void readAdditionalSaveData(ValueInput in) {
        super.readAdditionalSaveData(in);
        raid = in.child("Raid").map(ArmyRaid::load).orElse(null);
    }
}
