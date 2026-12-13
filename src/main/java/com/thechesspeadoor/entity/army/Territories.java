package com.thechesspeadoor.entity.army;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;
import org.jetbrains.annotations.Nullable;

/**
 * v8 captured territories (ARCHITECTURE.md §52), SavedData {@code thechesspeadoor_territories} (kept in the overworld
 * storage, one list for every dimension): owner, kind, dimension, bounding box and the banner position.
 */
public final class Territories extends SavedData {
    /** Ordinal is saved and sent to the menu: append only. */
    public enum Kind {
        CASTLE, OUTPOST, VILLAGE;

        public String key() { return "gui.thechesspeadoor.territory." + name().toLowerCase(Locale.ROOT); }

        public static Kind byId(int i) { return i >= 0 && i < values().length ? values()[i] : CASTLE; }
    }

    public record Territory(int id, UUID owner, Kind kind, ResourceKey<Level> dimension, BoundingBox box, BlockPos banner) {
        public static final Codec<Territory> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.INT.fieldOf("id").forGetter(Territory::id),
                UUIDUtil.CODEC.fieldOf("owner").forGetter(Territory::owner),
                Codec.INT.xmap(Kind::byId, Kind::ordinal).fieldOf("kind").forGetter(Territory::kind),
                Level.RESOURCE_KEY_CODEC.fieldOf("dimension").forGetter(Territory::dimension),
                BoundingBox.CODEC.fieldOf("box").forGetter(Territory::box),
                BlockPos.CODEC.fieldOf("banner").forGetter(Territory::banner)
        ).apply(i, Territory::new));

        public boolean contains(Level level, BlockPos pos) { return level.dimension() == dimension && box.isInside(pos); }

        public BlockPos center() { return box.getCenter(); }
    }

    private record Stored(int nextId, List<Territory> list) {
        static final Codec<Stored> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.INT.optionalFieldOf("next_id", 1).forGetter(Stored::nextId),
                Territory.CODEC.listOf().optionalFieldOf("territories", List.of()).forGetter(Stored::list)
        ).apply(i, Stored::new));
    }

    public static final Codec<Territories> CODEC = Stored.CODEC.xmap(Territories::new, t -> new Stored(t.nextId, List.copyOf(t.list)));
    @SuppressWarnings("DataFlowIssue")
    public static final SavedDataType<Territories> TYPE = new SavedDataType<>("thechesspeadoor_territories", Territories::new, CODEC, null);

    private int nextId = 1;
    private final List<Territory> list = new ArrayList<>();

    public Territories() {}

    private Territories(Stored s) {
        nextId = Math.max(1, s.nextId());
        list.addAll(s.list());
    }

    public static Territories get(MinecraftServer server) { return server.overworld().getDataStorage().computeIfAbsent(TYPE); }

    public List<Territory> all() { return List.copyOf(list); }

    public List<Territory> ofOwner(UUID owner) {
        List<Territory> out = new ArrayList<>();
        for (Territory t : list) if (t.owner().equals(owner)) out.add(t);
        return out;
    }

    /** The territory containing {@code pos} in {@code level}, or null. */
    @Nullable
    public Territory find(Level level, BlockPos pos) {
        for (Territory t : list) if (t.contains(level, pos)) return t;
        return null;
    }

    @Nullable
    public Territory byId(int id) {
        for (Territory t : list) if (t.id() == id) return t;
        return null;
    }

    /** Adds a territory (an overlapping one of the same dimension is replaced). */
    public Territory add(UUID owner, Kind kind, ResourceKey<Level> dim, BoundingBox box, BlockPos banner) {
        list.removeIf(t -> t.dimension() == dim && t.box().intersects(box));
        Territory t = new Territory(nextId++, owner, kind, dim, box, banner.immutable());
        list.add(t);
        setDirty();
        return t;
    }

    /** v9 §61: replaces the box of territory {@code id} (castle extension). */
    @Nullable
    public Territory resize(int id, BoundingBox box) {
        for (int i = 0; i < list.size(); i++) {
            Territory t = list.get(i);
            if (t.id() != id) continue;
            Territory n = new Territory(t.id(), t.owner(), t.kind(), t.dimension(), box, t.banner());
            list.set(i, n);
            setDirty();
            return n;
        }
        return null;
    }

    public boolean remove(int id) {
        boolean r = list.removeIf(t -> t.id() == id);
        if (r) setDirty();
        return r;
    }
}
