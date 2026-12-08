package com.thechesspeadoor.entity.army;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import org.jetbrains.annotations.Nullable;

/** State of the (single) active raid of a White King's army (ARCHITECTURE.md §47). Held and saved by the king. */
public final class ArmyRaid {
    /** Raid phase; ordinal is sent to the client menu. Append only. */
    public enum Phase {
        MARCH, FIGHT, LOOT, RETURN;

        public String key() { return "gui.thechesspeadoor.army.raid." + name().toLowerCase(java.util.Locale.ROOT); }

        static Phase byId(int i) { return i >= 0 && i < values().length ? values()[i] : RETURN; }
    }

    public static final int TARGET_CASTLE = 0, TARGET_VILLAGE = 1;

    public final int targetKind;
    /** Structure centre (y = surface at the centre when known). */
    public final BlockPos target;
    public final BoundingBox box;
    /** Where the army returns to (the base, or where the raid started). */
    public final BlockPos home;
    public Phase phase = Phase.MARCH;
    public int phaseTicks;
    /** FIGHT: consecutive checks without enemies. */
    public int quietChecks;
    public boolean enemyKingDead;
    /** v8 §52: capture the structure instead of looting it. */
    public boolean capture;
    /** v8: what the target is (Territories.Kind ordinal: castle / outpost / village). */
    public int structureKind;
    /** LOOT: containers of the structure, and those already emptied. */
    @Nullable
    public List<BlockPos> chests;
    public final Set<BlockPos> looted = new HashSet<>();
    public final Set<BlockPos> claimed = new HashSet<>();
    /** MARCH/RETURN progress watch. */
    public BlockPos lastPos = BlockPos.ZERO;
    public int stuckTicks;

    public ArmyRaid(int targetKind, BlockPos target, BoundingBox box, BlockPos home) {
        this.targetKind = targetKind;
        this.target = target.immutable();
        this.box = box;
        this.home = home.immutable();
    }

    public boolean village() { return targetKind == TARGET_VILLAGE; }

    public void setPhase(Phase p) {
        if (phase != p) {
            phase = p;
            phaseTicks = 0;
            quietChecks = 0;
            stuckTicks = 0;
        }
    }

    public BlockPos destination() { return phase == Phase.RETURN ? home : target; }

    @Nullable
    public BlockPos claimChest(BlockPos from) {
        if (chests == null) return null;
        BlockPos best = null;
        double bd = Double.MAX_VALUE;
        for (BlockPos c : chests) {
            if (looted.contains(c) || claimed.contains(c)) continue;
            double d = c.distSqr(from);
            if (d < bd) { bd = d; best = c; }
        }
        if (best != null) claimed.add(best);
        return best;
    }

    public boolean allLooted() { return chests != null && looted.size() >= chests.size(); }

    public void save(ValueOutput out) {
        out.putInt("TargetKind", targetKind);
        out.store("Target", BlockPos.CODEC, target);
        out.store("Box", BoundingBox.CODEC, box);
        out.store("Home", BlockPos.CODEC, home);
        out.putInt("Phase", phase.ordinal());
        out.putInt("PhaseTicks", phaseTicks);
        out.putBoolean("EnemyKingDead", enemyKingDead);
        out.putBoolean("Capture", capture);
        out.putInt("StructureKind", structureKind);
        out.store("Looted", BlockPos.CODEC.listOf(), new ArrayList<>(looted));
    }

    @Nullable
    public static ArmyRaid load(ValueInput in) {
        BlockPos target = in.read("Target", BlockPos.CODEC).orElse(null);
        BoundingBox box = in.read("Box", BoundingBox.CODEC).orElse(null);
        BlockPos home = in.read("Home", BlockPos.CODEC).orElse(null);
        if (target == null || box == null || home == null) return null;
        ArmyRaid r = new ArmyRaid(in.getIntOr("TargetKind", TARGET_CASTLE), target, box, home);
        r.phase = Phase.byId(in.getIntOr("Phase", 0));
        r.phaseTicks = in.getIntOr("PhaseTicks", 0);
        r.enemyKingDead = in.getBooleanOr("EnemyKingDead", false);
        r.capture = in.getBooleanOr("Capture", false);
        r.structureKind = in.getIntOr("StructureKind", r.village() ? 2 : 0);
        in.read("Looted", BlockPos.CODEC.listOf()).ifPresent(r.looted::addAll);
        return r;
    }
}
