package com.thechesspeadoor.entity.army;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.thechesspeadoor.block.CountryFlagBlock;
import com.thechesspeadoor.registry.ModBlocks;
import com.thechesspeadoor.world.structure.RealmStructures;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.StructureTags;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;
import org.jetbrains.annotations.Nullable;

/**
 * v9 §62 countries: every Black castle / outpost, village and the player's captured territories is a «страна» with a
 * {@code country_flag} at its centre. Structures are registered (and get their flag) when a player first walks into
 * them; a capture turns the flag white. SavedData {@code thechesspeadoor_countries} (overworld storage, all dimensions).
 */
public final class Countries extends SavedData {
    /** owner: CountryFlagBlock.Owner ordinal; kind: Territories.Kind ordinal. */
    public record Country(ResourceKey<Level> dimension, BoundingBox box, BlockPos flag, int owner, int kind) {
        public static final Codec<Country> CODEC = RecordCodecBuilder.create(i -> i.group(
                Level.RESOURCE_KEY_CODEC.fieldOf("dimension").forGetter(Country::dimension),
                BoundingBox.CODEC.fieldOf("box").forGetter(Country::box),
                BlockPos.CODEC.fieldOf("flag").forGetter(Country::flag),
                Codec.INT.fieldOf("owner").forGetter(Country::owner),
                Codec.INT.fieldOf("kind").forGetter(Country::kind)
        ).apply(i, Country::new));
    }

    public static final Codec<Countries> CODEC = Country.CODEC.listOf().xmap(Countries::new, c -> List.copyOf(c.list));
    @SuppressWarnings("DataFlowIssue")
    public static final SavedDataType<Countries> TYPE = new SavedDataType<>("thechesspeadoor_countries", Countries::new, CODEC, null);

    private final List<Country> list = new ArrayList<>();

    public Countries() {}

    private Countries(List<Country> l) { list.addAll(l); }

    public static Countries get(MinecraftServer server) { return server.overworld().getDataStorage().computeIfAbsent(TYPE); }

    public List<Country> all() { return List.copyOf(list); }

    @Nullable
    public Country at(Level level, BlockPos pos) {
        for (Country c : list) if (c.dimension() == level.dimension() && c.box().isInside(pos)) return c;
        return null;
    }

    private void put(Country c) {
        list.removeIf(o -> o.dimension() == c.dimension() && o.box().intersects(c.box()));
        list.add(c);
        setDirty();
    }

    // ------------------------------------------------------------------ runtime

    public static void init() {
        ServerTickEvents.END_SERVER_TICK.register(Countries::tick);
    }

    private static void tick(MinecraftServer server) {
        if (server.getTickCount() % 100 != 41) return;
        for (ServerPlayer p : server.getPlayerList().getPlayers()) discover(p.level(), p.blockPosition());
    }

    /** Registers the structure at {@code pos} (castle / outpost in the realm, village in the overworld) and places its flag. */
    public static void discover(ServerLevel level, BlockPos pos) {
        Countries data = get(level.getServer());
        if (data.at(level, pos) != null) return;
        Territories.Kind kind = null;
        BoundingBox box = null;
        StructureStart s = RealmStructures.startContaining(level, pos, RealmStructures.Kind.BLACK_CASTLE);
        if (s != null) { kind = Territories.Kind.CASTLE; box = s.getBoundingBox(); }
        if (kind == null) {
            s = RealmStructures.startContaining(level, pos, RealmStructures.Kind.BLACK_OUTPOST);
            if (s != null) { kind = Territories.Kind.OUTPOST; box = s.getBoundingBox(); }
        }
        if (kind == null && level.dimension() == Level.OVERWORLD) {
            StructureStart v = level.structureManager().getStructureWithPieceAt(pos, StructureTags.VILLAGE);
            if (v.isValid()) { kind = Territories.Kind.VILLAGE; box = v.getBoundingBox(); }
        }
        if (kind == null) return;
        Territories.Territory t = Territories.get(level.getServer()).find(level, box.getCenter());
        CountryFlagBlock.Owner owner = t != null ? CountryFlagBlock.Owner.WHITE
                : kind == Territories.Kind.VILLAGE ? CountryFlagBlock.Owner.GREY : CountryFlagBlock.Owner.BLACK;
        set(level, box, kind, owner);
    }

    /** Sets (or changes) the country of {@code box}: places / recolours its flag at the centre. */
    public static void set(ServerLevel level, BoundingBox box, Territories.Kind kind, CountryFlagBlock.Owner owner) {
        Countries data = get(level.getServer());
        Country old = data.at(level, box.getCenter());
        BlockPos flag = old != null && level.getBlockState(old.flag()).is(ModBlocks.COUNTRY_FLAG) ? old.flag() : placeFlag(level, box);
        if (flag != null && level.getBlockState(flag).is(ModBlocks.COUNTRY_FLAG)) {
            level.setBlock(flag, ModBlocks.COUNTRY_FLAG.defaultBlockState().setValue(CountryFlagBlock.OWNER, owner), Block.UPDATE_ALL);
        }
        data.put(new Country(level.dimension(), box, flag == null ? box.getCenter() : flag, owner.ordinal(), kind.ordinal()));
    }

    @Nullable
    private static BlockPos placeFlag(ServerLevel level, BoundingBox box) {
        BlockPos c = box.getCenter();
        for (int i = 0; i < 25; i++) {
            int x = c.getX() + (i % 5) - 2 + (i / 5 % 2 == 0 ? 3 : -3), z = c.getZ() + (i / 5) - 2;
            if (level.getChunkSource().getChunkNow(x >> 4, z >> 4) == null) continue;
            BlockPos p = new BlockPos(x, level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z), z);
            BlockState at = level.getBlockState(p), above = level.getBlockState(p.above());
            if (!at.canBeReplaced() || !above.canBeReplaced() || !level.getFluidState(p).isEmpty()) continue;
            if (!level.getBlockState(p.below()).isFaceSturdy(level, p.below(), Direction.UP)) continue;
            level.setBlock(p, ModBlocks.COUNTRY_FLAG.defaultBlockState(), Block.UPDATE_ALL);
            return p;
        }
        return null;
    }
}
