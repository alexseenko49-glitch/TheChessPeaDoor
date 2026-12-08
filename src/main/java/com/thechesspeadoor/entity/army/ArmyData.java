package com.thechesspeadoor.entity.army;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.UUIDUtil;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;
import org.jetbrains.annotations.Nullable;

/**
 * v8 per-owner army settings that must survive the king being unloaded (overworld storage,
 * {@code thechesspeadoor_army}): the mine flag (§50), the loot delivery mode (§54) and the base building job (§51).
 */
public final class ArmyData extends SavedData {
    public record Flag(ResourceKey<Level> dimension, BlockPos pos, Direction facing) {
        public static final Codec<Flag> CODEC = RecordCodecBuilder.create(i -> i.group(
                Level.RESOURCE_KEY_CODEC.fieldOf("dimension").forGetter(Flag::dimension),
                BlockPos.CODEC.fieldOf("pos").forGetter(Flag::pos),
                Direction.CODEC.fieldOf("facing").forGetter(Flag::facing)
        ).apply(i, Flag::new));
    }

    private record Stored(Map<UUID, Flag> flags, List<UUID> chest, Map<UUID, BaseBuild> builds) {
        static final Codec<Stored> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.unboundedMap(UUIDUtil.STRING_CODEC, Flag.CODEC).optionalFieldOf("flags", Map.of()).forGetter(Stored::flags),
                UUIDUtil.CODEC.listOf().optionalFieldOf("chest_delivery", List.of()).forGetter(Stored::chest),
                Codec.unboundedMap(UUIDUtil.STRING_CODEC, BaseBuild.CODEC).optionalFieldOf("builds", Map.of()).forGetter(Stored::builds)
        ).apply(i, Stored::new));
    }

    public static final Codec<ArmyData> CODEC = Stored.CODEC.xmap(ArmyData::new,
            d -> new Stored(Map.copyOf(d.flags), List.copyOf(d.chestDelivery), Map.copyOf(d.builds)));
    @SuppressWarnings("DataFlowIssue")
    public static final SavedDataType<ArmyData> TYPE = new SavedDataType<>("thechesspeadoor_army", ArmyData::new, CODEC, null);

    private final Map<UUID, Flag> flags = new HashMap<>();
    private final Set<UUID> chestDelivery = new HashSet<>();
    private final Map<UUID, BaseBuild> builds = new HashMap<>();

    public ArmyData() {}

    private ArmyData(Stored s) {
        flags.putAll(s.flags());
        chestDelivery.addAll(s.chest());
        builds.putAll(s.builds());
    }

    public static ArmyData get(MinecraftServer server) { return server.overworld().getDataStorage().computeIfAbsent(TYPE); }

    // ------------------------------------------------------------------ mine flag

    @Nullable
    public Flag flag(UUID owner) { return flags.get(owner); }

    /** Registers the owner's flag; returns the previous one (to be removed), if any. */
    @Nullable
    public Flag setFlag(UUID owner, Flag flag) {
        Flag old = flags.put(owner, flag);
        setDirty();
        return old;
    }

    public void clearFlag(UUID owner, ResourceKey<Level> dim, BlockPos pos) {
        Flag f = flags.get(owner);
        if (f != null && f.dimension() == dim && f.pos().equals(pos)) {
            flags.remove(owner);
            setDirty();
        }
    }

    // ------------------------------------------------------------------ delivery

    /** §54: true = loot is thrown to the player (default), false = into the base chest. */
    public boolean deliverToPlayer(@Nullable UUID owner) { return owner == null || !chestDelivery.contains(owner); }

    public void setDeliverToPlayer(UUID owner, boolean toPlayer) {
        if (toPlayer) chestDelivery.remove(owner); else chestDelivery.add(owner);
        setDirty();
    }

    // ------------------------------------------------------------------ building

    @Nullable
    public BaseBuild build(UUID owner) { return builds.get(owner); }

    public void setBuild(UUID owner, @Nullable BaseBuild build) {
        if (build == null) builds.remove(owner); else builds.put(owner, build);
        setDirty();
    }

    public Map<UUID, BaseBuild> builds() { return builds; }
}
