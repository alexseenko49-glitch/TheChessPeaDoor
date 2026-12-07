package com.thechesspeadoor.world.structure;

import com.thechesspeadoor.TheChessPeaDoor;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.level.storage.loot.LootTable;
import org.jetbrains.annotations.Nullable;

import java.util.Locale;
import java.util.Map;

/**
 * v7 realm structures (ARCHITECTURE.md sections 42, 45): ids, structure tags, loot tables and lookups shared by the
 * structure generator, the Trian compass, the White King's raids and the city logic.
 */
public final class RealmStructures {
    private RealmStructures() {}

    /** The five programmatic structures (one structure type, {@code "kind"} in the JSON). Ordinal not saved. */
    public enum Kind {
        BLACK_OUTPOST(11, 11, false),
        BLACK_CASTLE(48, 48, false),
        FALLEN_CRYPT(33, 33, true),
        TRIAN_SHRINE(17, 17, false),
        CHESS_CITY(64, 64, false);

        public final int sizeX, sizeZ;
        public final boolean underground;

        Kind(int sizeX, int sizeZ, boolean underground) {
            this.sizeX = sizeX;
            this.sizeZ = sizeZ;
            this.underground = underground;
        }

        public String id() {
            return name().toLowerCase(Locale.ROOT);
        }

        public ResourceKey<Structure> key() {
            return ResourceKey.create(Registries.STRUCTURE, TheChessPeaDoor.id(id()));
        }

        /** Single-entry structure tag {@code thechesspeadoor:single/<id>} (for locating one kind). */
        public TagKey<Structure> compassTag() {
            return TagKey.create(Registries.STRUCTURE, TheChessPeaDoor.id("single/" + id()));
        }

        public String translationKey() {
            return "structure.thechesspeadoor." + id();
        }

        @Nullable
        public static Kind byId(String id) {
            for (Kind k : values()) if (k.id().equals(id)) return k;
            return null;
        }
    }

    /** Raid targets in the realm: black castles and outposts. */
    public static final TagKey<Structure> RAID_CASTLES = TagKey.create(Registries.STRUCTURE, TheChessPeaDoor.id("raid_targets"));

    public static ResourceKey<LootTable> chestLoot(String path) {
        return ResourceKey.create(Registries.LOOT_TABLE, TheChessPeaDoor.id("chests/" + path));
    }

    /** Spacing (chunks) of a structure set, used to turn a block radius into a locate radius. */
    private static int spacingChunks(TagKey<Structure> tag) {
        String p = tag.location().getPath();
        if (p.contains("chess_city")) return 80;
        if (p.contains("black_castle")) return 64;
        if (p.contains("raid_targets")) return 24;
        if (p.contains("village")) return 34;
        return 32;
    }

    /** Nearest structure of {@code tag} within roughly {@code blocks} of {@code from} (null if none / disabled). */
    @Nullable
    public static BlockPos locate(ServerLevel level, TagKey<Structure> tag, BlockPos from, int blocks) {
        int radius = Math.max(1, (int) Math.ceil(blocks / (16.0 * spacingChunks(tag))) + 1);
        BlockPos found;
        try {
            found = level.findNearestMapStructure(tag, from, radius, false);
        } catch (RuntimeException e) {
            TheChessPeaDoor.LOGGER.warn("Structure lookup for {} failed", tag.location(), e);
            return null;
        }
        if (found == null) return null;
        double dx = found.getX() - from.getX(), dz = found.getZ() - from.getZ();
        return dx * dx + dz * dz <= (double) blocks * blocks * 1.2 ? found : null;
    }

    /** A located structure: its key (may be null for unknown) and start. */
    public record Found(@Nullable ResourceKey<Structure> key, Structure structure, StructureStart start) {}

    /**
     * The structure start in the chunk returned by a locate (generates the chunk up to STRUCTURE_STARTS if needed).
     * Picks the first valid start whose structure is in {@code tag}.
     */
    @Nullable
    public static Found startAt(ServerLevel level, BlockPos located, TagKey<Structure> tag) {
        ChunkPos cp = new ChunkPos(located);
        ChunkAccess chunk = level.getChunk(cp.x, cp.z, ChunkStatus.STRUCTURE_STARTS, true);
        if (chunk == null) return null;
        var registry = level.registryAccess().lookupOrThrow(Registries.STRUCTURE);
        for (Map.Entry<Structure, StructureStart> e : chunk.getAllStarts().entrySet()) {
            if (!e.getValue().isValid()) continue;
            var holder = registry.wrapAsHolder(e.getKey());
            if (!holder.is(tag)) continue;
            return new Found(registry.getResourceKey(e.getKey()).orElse(null), e.getKey(), e.getValue());
        }
        return null;
    }

    /** Is {@code pos} inside the bounds of a structure of {@code kind}? (loaded chunks only) */
    @Nullable
    public static StructureStart startContaining(ServerLevel level, BlockPos pos, Kind kind) {
        Structure s = level.registryAccess().lookupOrThrow(Registries.STRUCTURE).getValue(kind.key());
        if (s == null) return null;
        StructureStart start = level.structureManager().getStructureAt(pos, s);
        return start.isValid() ? start : null;
    }
}
