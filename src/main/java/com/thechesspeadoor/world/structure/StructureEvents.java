package com.thechesspeadoor.world.structure;

import com.mojang.serialization.Codec;
import com.thechesspeadoor.registry.ModItems;
import com.thechesspeadoor.registry.ModSounds;
import com.thechesspeadoor.world.ChessRealm;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Consumer;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;

/**
 * v7 structure events (ARCHITECTURE.md §42/§45): the Chess City bell rings the first time a player enters a city,
 * and the black King of a Black Castle drops the {@code black_crown}.
 */
public final class StructureEvents {
    private StructureEvents() {}

    /** Listeners told when a castle King dies (used by the White Army raid). */
    private static final List<Consumer<LivingEntity>> CASTLE_KING_DEATH = new ArrayList<>();

    public static void onCastleKingDeath(Consumer<LivingEntity> listener) { CASTLE_KING_DEATH.add(listener); }

    public static void init() {
        ServerTickEvents.END_WORLD_TICK.register(level -> {
            if (level.getGameTime() % 40 != 0 || !ChessRealm.isRealm(level)) return;
            for (ServerPlayer p : level.players()) {
                if (p.isSpectator()) continue;
                StructureStart city = RealmStructures.startContaining(level, p.blockPosition(), RealmStructures.Kind.CHESS_CITY);
                if (city == null) continue;
                Visits v = Visits.get(level);
                String key = p.getUUID() + "|" + city.getChunkPos().toLong();
                if (!v.visited.add(key)) continue;
                v.setDirty();
                BoundingBox bb = city.getBoundingBox();
                BlockPos bell = new BlockPos(bb.minX() + 1 + 27, cityFloor(city) + 3, bb.minZ() + 1 + 27);
                level.playSound(null, bell, ModSounds.CITY_BELL, SoundSource.BLOCKS, 3.0F, 1.0F);
                p.displayClientMessage(Component.translatable("structure.thechesspeadoor.chess_city.enter")
                        .withStyle(ChatFormatting.GOLD), true);
            }
        });
        ServerLivingEntityEvents.AFTER_DEATH.register((entity, source) -> {
            if (!(entity.level() instanceof ServerLevel level) || !entity.getTags().contains(RealmBuilder.CASTLE_KING_TAG)) return;
            ItemStack crownStack = new ItemStack(ModItems.BLACK_CROWN);
            crownStack.set(com.thechesspeadoor.registry.ModComponents.CROWN_CASTLE, castleOf(level, entity));
            ItemEntity crown = new ItemEntity(level, entity.getX(), entity.getY() + 0.5, entity.getZ(), crownStack);
            crown.setDefaultPickUpDelay();
            crown.setUnlimitedLifetime();
            level.addFreshEntity(crown);
            for (Consumer<LivingEntity> l : CASTLE_KING_DEATH) {
                try {
                    l.accept(entity);
                } catch (RuntimeException e) {
                    com.thechesspeadoor.TheChessPeaDoor.LOGGER.warn("castle king death listener failed", e);
                }
            }
        });
    }

    /** v8 §51: the castle the dying castle King guarded (worldgen start, else a box around the throne). */
    private static com.thechesspeadoor.registry.ModComponents.CrownCastle castleOf(ServerLevel level, LivingEntity king) {
        BlockPos at = king.blockPosition();
        StructureStart start = RealmStructures.startContaining(level, at, RealmStructures.Kind.BLACK_CASTLE);
        BoundingBox box;
        if (start != null) {
            box = start.getBoundingBox();
        } else {
            // castles built with /chesspeadoor place: the throne is at (23.5, 3, 10.5) of the 48x48 castle
            int ox = at.getX() - 23, oz = at.getZ() - 10;
            box = new BoundingBox(ox - 2, at.getY() - 6, oz - 2, ox + 49, at.getY() + 18, oz + 49);
        }
        BlockPos c = box.getCenter();
        return new com.thechesspeadoor.registry.ModComponents.CrownCastle(level.dimension(), box, c);
    }

    private static int cityFloor(StructureStart start) {
        if (!start.getPieces().isEmpty() && start.getPieces().get(0) instanceof RealmStructure.Piece piece) return piece.origin().getY();
        return start.getBoundingBox().minY() + 33;
    }

    /** Which players have already heard which city's bell. */
    public static final class Visits extends SavedData {
        public static final Codec<Visits> CODEC = Codec.STRING.listOf().xmap(Visits::new, v -> List.copyOf(v.visited));
        @SuppressWarnings("DataFlowIssue")
        public static final SavedDataType<Visits> TYPE = new SavedDataType<>("thechesspeadoor_city_visits", Visits::new, CODEC, null);
        final Set<String> visited = new HashSet<>();

        public Visits() {}

        Visits(List<String> list) { visited.addAll(list); }

        public static Visits get(ServerLevel level) { return level.getDataStorage().computeIfAbsent(TYPE); }
    }
}
