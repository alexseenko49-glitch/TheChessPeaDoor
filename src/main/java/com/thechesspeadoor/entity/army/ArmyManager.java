package com.thechesspeadoor.entity.army;

import com.thechesspeadoor.TheChessPeaDoor;
import com.thechesspeadoor.entity.piece.PieceAction;
import com.thechesspeadoor.entity.piece.PieceKind;
import com.thechesspeadoor.network.ModPayloads;
import com.thechesspeadoor.registry.ModEntities;
import com.thechesspeadoor.registry.ModSounds;
import com.thechesspeadoor.world.ChessRealm;
import com.thechesspeadoor.world.structure.RealmStructures;
import com.thechesspeadoor.world.structure.StructureEvents;
import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.StructureTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.Container;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.entity.HopperBlockEntity;
import net.minecraft.world.level.block.entity.RandomizableContainerBlockEntity;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * Server side of the White Army (ARCHITECTURE.md §47): the registry of loaded kings, order handling for the
 * {@code army_command} payload and {@code /chesspeadoor army}, the {@code army_status} reply, and the shared
 * deposit / loot helpers.
 */
public final class ArmyManager {
    private ArmyManager() {}

    public static final int RAID_RANGE = 2000;
    private static final Map<UUID, WeakReference<WhiteKingEntity>> KINGS = new ConcurrentHashMap<>();

    public static void init() {
        ServerPlayNetworking.registerGlobalReceiver(ModPayloads.ArmyCommand.TYPE, (payload, ctx) -> onCommand(ctx.player(), payload));
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> KINGS.clear());
        net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents.END_SERVER_TICK.register(PieceCrafter::tickVisuals);
        StructureEvents.onCastleKingDeath(dead -> {
            for (WeakReference<WhiteKingEntity> ref : KINGS.values()) {
                WhiteKingEntity k = ref.get();
                if (k == null || k.isRemoved() || k.getRaid() == null || k.level() != dead.level()) continue;
                ArmyRaid r = k.getRaid();
                if (r.village() || !r.box.inflatedBy(24).isInside(dead.blockPosition())) continue;
                r.enemyKingDead = true;
                tellOwner(k, "gui.thechesspeadoor.army.msg.king_dead");
            }
        });
    }

    // ------------------------------------------------------------------ kings

    static void registerKing(WhiteKingEntity king, UUID owner) {
        WeakReference<WhiteKingEntity> cur = KINGS.get(owner);
        WhiteKingEntity k = cur == null ? null : cur.get();
        if (k == king) return;
        // Keep an existing living king with an active raid; otherwise the most recent one wins.
        if (k != null && !k.isRemoved() && k.isAlive() && k.getRaid() != null && king.getRaid() == null) return;
        KINGS.put(owner, new WeakReference<>(king));
    }

    static void unregisterKing(WhiteKingEntity king) {
        KINGS.values().removeIf(ref -> ref.get() == null || ref.get() == king);
    }

    /** The owner's loaded, tamed king in {@code level}, if any. */
    @Nullable
    public static WhiteKingEntity kingOf(Level level, UUID owner) {
        WeakReference<WhiteKingEntity> ref = KINGS.get(owner);
        WhiteKingEntity k = ref == null ? null : ref.get();
        if (k == null || k.isRemoved() || !k.isAlive() || !k.isTame() || k.level() != level) return null;
        return k;
    }

    /** The owner's tamed white pieces within {@link WhiteKingEntity#ARMY_RANGE} of the king (king included). */
    public static List<WhitePieceEntity> members(ServerLevel level, WhiteKingEntity king) {
        UUID owner = king.ownerUUID();
        if (owner == null) return List.of(king);
        return level.getEntitiesOfClass(WhitePieceEntity.class, king.getBoundingBox().inflate(WhiteKingEntity.ARMY_RANGE),
                p -> p.isAlive() && p.isTame() && owner.equals(p.ownerUUID()));
    }

    /** Nearest tamed king of {@code player} within 96 blocks. */
    @Nullable
    public static WhiteKingEntity nearestKing(ServerPlayer player) {
        WhiteKingEntity best = null;
        double bd = Double.MAX_VALUE;
        for (WhiteKingEntity k : player.level().getEntitiesOfClass(WhiteKingEntity.class, player.getBoundingBox().inflate(96.0),
                k -> k.isAlive() && k.isTame() && k.isOwnedBy(player))) {
            double d = k.distanceToSqr(player);
            if (d < bd) { bd = d; best = k; }
        }
        return best;
    }

    // ------------------------------------------------------------------ orders

    private static void onCommand(ServerPlayer player, ModPayloads.ArmyCommand msg) {
        if (!(player.level().getEntity(msg.kingId()) instanceof WhiteKingEntity king) || !king.isOwnedBy(player)
                || king.distanceToSqr(player) > 128 * 128) return;
        if (msg.order() != ModPayloads.ArmyCommand.REFRESH) {
            String result = command(player, king, msg.order(), msg.target());
            if (result != null) player.displayClientMessage(Component.translatable(result).withStyle(ChatFormatting.GOLD), true);
        }
        sendStatus(player, king, false);
    }

    /**
     * Applies an order ({@link ArmyOrder} ordinal or {@link ModPayloads.ArmyCommand#CANCEL}) to the king's army.
     * @return a translation key describing the result.
     */
    public static String command(ServerPlayer player, WhiteKingEntity king, int order, int target) {
        ServerLevel level = (ServerLevel) king.level();
        UUID owner = king.ownerUUID();
        if (owner != null) registerKing(king, owner);
        List<WhitePieceEntity> army = members(level, king).stream().filter(WhitePieceEntity::isCommandable).toList();
        king.setAction(PieceAction.COMMAND);
        if (order == ModPayloads.ArmyCommand.CANCEL) {
            ArmyRaid r = king.getRaid();
            if (r != null && r.phase != ArmyRaid.Phase.RETURN) {
                r.setPhase(ArmyRaid.Phase.RETURN);
                horn(level, king);
                return "gui.thechesspeadoor.army.msg.cancel_raid";
            }
            if (r != null) {
                king.finishRaid(level, owner);
            }
            for (WhitePieceEntity p : army) p.setOrder(ArmyOrder.FOLLOW);
            playCommand(level, king);
            return "gui.thechesspeadoor.army.msg.cancel";
        }
        if (order == ModPayloads.ArmyCommand.RELEASE) {
            if (owner == null || !TerritoryManager.release(level.getServer(), owner, target)) return "gui.thechesspeadoor.army.msg.release_failed";
            playCommand(level, king);
            return "gui.thechesspeadoor.army.msg.released";
        }
        if (order == ModPayloads.ArmyCommand.DELIVERY) {
            if (owner == null) return "gui.thechesspeadoor.army.msg.busy";
            boolean toPlayer = target != 0;
            ArmyData.get(level.getServer()).setDeliverToPlayer(owner, toPlayer);
            playCommand(level, king);
            return toPlayer ? "gui.thechesspeadoor.army.msg.deliver_player" : "gui.thechesspeadoor.army.msg.deliver_chest";
        }
        ArmyOrder o = ArmyOrder.byId(order);
        if (o != ArmyOrder.RAID && king.getRaid() != null) {
            return "gui.thechesspeadoor.army.msg.busy";
        }
        switch (o) {
            case FOLLOW, STAY -> {
                for (WhitePieceEntity p : army) p.setOrder(o);
            }
            case GUARD -> {
                BlockPos base = king.blockPosition();
                for (WhitePieceEntity p : army) { p.setBase(base); p.setOrder(ArmyOrder.GUARD); }
            }
            case MINE -> {
                long picks = army.stream().filter(WhitePieceEntity::hasPickaxe).count();
                if (picks == 0) return "gui.thechesspeadoor.army.need_pickaxes";
                BlockPos base = king.getBase() != null ? king.getBase() : king.blockPosition();
                int radius = king.getBase() != null ? king.getBaseRadius() : WhitePieceEntity.BASE_RADIUS;
                for (WhitePieceEntity p : army) {
                    p.setBase(base, radius);
                    p.setOrder(p.hasPickaxe() ? ArmyOrder.MINE : ArmyOrder.GUARD);
                }
            }
            case RAID -> {
                if (king.getRaid() != null) return "gui.thechesspeadoor.army.msg.already";
                boolean capture = (target & ModPayloads.ArmyCommand.CAPTURE_BIT) != 0;
                int kind = (target & 1) != 0 ? ArmyRaid.TARGET_VILLAGE : ArmyRaid.TARGET_CASTLE;
                ArmyRaid raid = locateRaid(level, king, kind);
                if (raid == null) {
                    return kind == ArmyRaid.TARGET_VILLAGE ? "gui.thechesspeadoor.army.msg.no_village" : "gui.thechesspeadoor.army.msg.no_castle";
                }
                raid.capture = capture;
                if (capture && Territories.get(level.getServer()).find(level, raid.target) != null) return "gui.thechesspeadoor.army.msg.already_captured";
                king.setRaid(raid);
                for (WhitePieceEntity p : army) {
                    p.setOrder(ArmyOrder.RAID);
                    p.setDepositPending(false);
                }
                horn(level, king);
                return capture ? "gui.thechesspeadoor.army.msg.capture" : "gui.thechesspeadoor.army.msg.raid";
            }
        }
        playCommand(level, king);
        return "gui.thechesspeadoor.army.msg.order." + o.name().toLowerCase(java.util.Locale.ROOT);
    }

    /** A village start in the loaded chunks around {@code at} (villages placed with /place are not found by locate). */
    @Nullable
    private static BlockPos loadedVillage(ServerLevel level, BlockPos at) {
        var structures = level.registryAccess().lookupOrThrow(net.minecraft.core.registries.Registries.STRUCTURE);
        BlockPos best = null;
        double bestD = Double.MAX_VALUE;
        int cx0 = at.getX() >> 4, cz0 = at.getZ() >> 4;
        for (int cx = cx0 - 12; cx <= cx0 + 12; cx++) {
            for (int cz = cz0 - 12; cz <= cz0 + 12; cz++) {
                net.minecraft.world.level.chunk.LevelChunk chunk = level.getChunkSource().getChunkNow(cx, cz);
                if (chunk == null) continue;
                for (var e : chunk.getAllStarts().entrySet()) {
                    if (!e.getValue().isValid() || !structures.wrapAsHolder(e.getKey()).is(StructureTags.VILLAGE)) continue;
                    BlockPos c = e.getValue().getBoundingBox().getCenter();
                    double d = c.distSqr(at);
                    if (d < bestD) { bestD = d; best = c; }
                }
            }
        }
        return best;
    }

    @Nullable
    private static ArmyRaid locateRaid(ServerLevel level, WhiteKingEntity king, int target) {
        TagKey<Structure> tag;
        int kind;
        if (target == ArmyRaid.TARGET_VILLAGE) {
            if (level.dimension() != Level.OVERWORLD) return null;
            tag = StructureTags.VILLAGE;
            kind = ArmyRaid.TARGET_VILLAGE;
        } else {
            if (!ChessRealm.isRealm(level)) return null;
            tag = RealmStructures.RAID_CASTLES;
            kind = ArmyRaid.TARGET_CASTLE;
        }
        BlockPos found = RealmStructures.locate(level, tag, king.blockPosition(), RAID_RANGE);
        if (kind == ArmyRaid.TARGET_CASTLE) {
            // A castle whose garrison is loaded (also castles built with /chesspeadoor place): its throne king.
            net.minecraft.world.entity.Entity throne = null;
            double best = found == null ? Double.MAX_VALUE : found.distSqr(king.blockPosition());
            for (net.minecraft.world.entity.Entity e : level.getAllEntities()) {
                if (e instanceof com.thechesspeadoor.entity.piece.KingEntity k && k.isAlive()
                        && k.getTags().contains("thechesspeadoor.castle_king")) {
                    double d = k.blockPosition().distSqr(king.blockPosition());
                    if (d < best && d <= (double) RAID_RANGE * RAID_RANGE) { best = d; throne = k; }
                }
            }
            if (throne != null) {
                BlockPos t = throne.blockPosition();
                BoundingBox box = new BoundingBox(t.getX() - 32, t.getY() - 10, t.getZ() - 32, t.getX() + 32, t.getY() + 24, t.getZ() + 32);
                BlockPos home = king.getBase() != null ? king.getBase() : king.blockPosition();
                return new ArmyRaid(kind, t, box, home);
            }
        }
        if (found == null && kind == ArmyRaid.TARGET_VILLAGE) found = loadedVillage(level, king.blockPosition());
        if (found == null) {
            TheChessPeaDoor.LOGGER.info("Army raid: no {} found within {} blocks of {}", tag.location(), RAID_RANGE, king.blockPosition());
            return null;
        }
        BoundingBox box;
        RealmStructures.Found start = RealmStructures.startAt(level, found, tag);
        if (start != null) box = start.start().getBoundingBox();
        else box = new BoundingBox(found.getX() - 24, found.getY() - 8, found.getZ() - 24, found.getX() + 24, found.getY() + 24, found.getZ() + 24);
        BlockPos c = box.getCenter();
        BlockPos home = king.getBase() != null ? king.getBase() : king.blockPosition();
        ArmyRaid raid = new ArmyRaid(kind, new BlockPos(c.getX(), c.getY(), c.getZ()), box, home);
        if (kind == ArmyRaid.TARGET_VILLAGE) raid.structureKind = Territories.Kind.VILLAGE.ordinal();
        else if (start != null && RealmStructures.Kind.BLACK_OUTPOST.key().equals(start.key())) raid.structureKind = Territories.Kind.OUTPOST.ordinal();
        else raid.structureKind = Territories.Kind.CASTLE.ordinal();
        return raid;
    }

    // ------------------------------------------------------------------ status

    public static void sendStatus(ServerPlayer player, WhiteKingEntity king, boolean open) {
        ServerLevel level = (ServerLevel) king.level();
        UUID owner = king.ownerUUID();
        if (owner != null) registerKing(king, owner);
        List<WhitePieceEntity> army = members(level, king);
        int[] counts = new int[PieceKind.values().length];
        int picks = 0, swords = 0, miners = 0;
        for (WhitePieceEntity p : army) {
            counts[p.getKind().ordinal()]++;
            if (p.hasPickaxe()) picks++;
            if (p.hasSword()) swords++;
            if (p.effectiveOrder() == ArmyOrder.MINE) miners++;
        }
        ArmyRaid r = king.getRaid();
        BlockPos base = king.getBase();
        int dist = 0;
        if (r != null) {
            BlockPos d = r.destination();
            dist = (int) Math.sqrt(Math.pow(d.getX() - king.getX(), 2) + Math.pow(d.getZ() - king.getZ(), 2));
        }
        ArmyData data = ArmyData.get(level.getServer());
        ArmyData.Flag flag = owner == null ? null : data.flag(owner);
        boolean hasFlag = flag != null && flag.dimension() == level.dimension();
        List<ModPayloads.TerritoryEntry> terr = new ArrayList<>();
        List<Territories.Territory> owned = owner == null ? List.of() : Territories.get(level.getServer()).ofOwner(owner);
        for (Territories.Territory t : owned) {
            if (terr.size() >= 5) break;
            terr.add(new ModPayloads.TerritoryEntry(t.id(), t.kind().ordinal(), t.center()));
        }
        ServerPlayNetworking.send(player, new ModPayloads.ArmyStatus(king.getId(), open, counts, picks, swords, king.getOrder().ordinal(),
                base != null, base != null ? base : BlockPos.ZERO, r == null ? -1 : r.phase.ordinal(), r == null ? 0 : r.targetKind,
                r == null ? 0 : army.size(), dist, miners, ChessRealm.isRealm(level), king.getBaseRadius(), data.deliverToPlayer(owner),
                hasFlag, hasFlag ? flag.pos() : BlockPos.ZERO, r != null && r.capture, owned.size(), terr));
    }

    // ------------------------------------------------------------------ messages / sounds

    static void tellOwner(WhiteKingEntity king, String key) {
        if (king.getOwner() instanceof ServerPlayer sp) {
            sp.displayClientMessage(Component.translatable(key).withStyle(ChatFormatting.GOLD), false);
        }
    }

    static void horn(ServerLevel level, WhiteKingEntity king) {
        level.playSound(null, king.getX(), king.getY(), king.getZ(), ModSounds.ARMY_HORN, SoundSource.NEUTRAL, 2.0F, 1.0F);
    }

    private static void playCommand(ServerLevel level, WhiteKingEntity king) {
        level.playSound(null, king.getX(), king.getY(), king.getZ(), ModSounds.ARMY_COMMAND, SoundSource.NEUTRAL, 1.0F, 1.0F);
    }

    // ------------------------------------------------------------------ containers

    /** Chests and barrels of a structure (loads its chunks). */
    static List<BlockPos> findContainers(ServerLevel level, BoundingBox box) {
        List<BlockPos> out = new ArrayList<>();
        for (int cx = box.minX() >> 4; cx <= box.maxX() >> 4; cx++) {
            for (int cz = box.minZ() >> 4; cz <= box.maxZ() >> 4; cz++) {
                LevelChunk chunk = level.getChunk(cx, cz);
                for (BlockEntity be : chunk.getBlockEntities().values()) {
                    if ((be instanceof ChestBlockEntity || be instanceof BarrelBlockEntity) && box.isInside(be.getBlockPos())) {
                        out.add(be.getBlockPos().immutable());
                    }
                }
            }
        }
        return out;
    }

    /** Moves a raided container's items into the piece's bag (rolls its loot table first). */
    static void lootContainer(ServerLevel level, WhitePieceEntity piece, BlockPos pos, ArmyRaid raid) {
        BlockEntity be = level.getBlockEntity(pos);
        if (!(be instanceof RandomizableContainerBlockEntity c)) {
            raid.looted.add(pos);
            return;
        }
        c.unpackLootTable(piece.getOwner() instanceof ServerPlayer sp ? sp : null);
        boolean empty = true;
        for (int i = 0; i < c.getContainerSize(); i++) {
            ItemStack s = c.getItem(i);
            if (s.isEmpty()) continue;
            ItemStack rest = piece.bag().addItem(s.copy());
            c.setItem(i, rest);
            if (!rest.isEmpty()) empty = false;
        }
        c.setChanged();
        level.playSound(null, pos, SoundEvents.CHEST_OPEN, SoundSource.BLOCKS, 0.6F, 1.0F);
        piece.swing(net.minecraft.world.InteractionHand.MAIN_HAND);
        if (empty) raid.looted.add(pos);
        raid.claimed.remove(pos);
    }

    /**
     * Empties the piece's bag into the nearest chest/barrel within the base radius of {@code at}; what does not fit
     * (or everything, without a chest) is dropped at the king (or at the piece).
     */
    public static void deposit(ServerLevel level, WhitePieceEntity piece, BlockPos at) {
        if (piece.bag().isEmpty()) return;
        Container chest = nearestContainer(level, at, piece.getBaseRadius(), piece.position());
        WhiteKingEntity king = piece.king();
        Vec3 dropAt = king != null && king.distanceToSqr(piece) < 64 * 64 ? king.position() : piece.position();
        for (int i = 0; i < piece.bag().getContainerSize(); i++) {
            ItemStack s = piece.bag().removeItemNoUpdate(i);
            if (s.isEmpty()) continue;
            if (chest != null) s = HopperBlockEntity.addItem(null, chest, s, null);
            if (!s.isEmpty()) piece.spawnAtLocation(level, s, dropAt.subtract(piece.position()).add(0, 0.5, 0));
        }
        if (chest != null) level.playSound(null, piece.blockPosition(), SoundEvents.CHEST_CLOSE, SoundSource.BLOCKS, 0.5F, 1.1F);
    }

    @Nullable
    private static Container nearestContainer(ServerLevel level, BlockPos at, int radius, Vec3 from) {
        Container best = null;
        double bd = Double.MAX_VALUE;
        for (int cx = (at.getX() - radius) >> 4; cx <= (at.getX() + radius) >> 4; cx++) {
            for (int cz = (at.getZ() - radius) >> 4; cz <= (at.getZ() + radius) >> 4; cz++) {
                LevelChunk chunk = level.getChunkSource().getChunkNow(cx, cz);
                if (chunk == null) continue;
                for (BlockEntity be : chunk.getBlockEntities().values()) {
                    if (!(be instanceof ChestBlockEntity || be instanceof BarrelBlockEntity)) continue;
                    BlockPos p = be.getBlockPos();
                    if (p.distSqr(at) > (double) radius * radius) continue;
                    double d = Vec3.atCenterOf(p).distanceToSqr(from);
                    if (d < bd && be instanceof Container c) { bd = d; best = c; }
                }
            }
        }
        return best;
    }

    // ------------------------------------------------------------------ test helpers

    /** {@code /chesspeadoor army spawn}: a tamed test army (king, queen, rook, bishop, knight, 2 pawns) for the player. */
    public static WhiteKingEntity spawnTestArmy(ServerPlayer player) {
        ServerLevel level = player.level();
        WhiteKingEntity king = null;
        EntityType<?>[] types = {ModEntities.WHITE_KING, ModEntities.WHITE_QUEEN, ModEntities.WHITE_ROOK, ModEntities.WHITE_BISHOP,
                ModEntities.WHITE_KNIGHT, ModEntities.WHITE_PAWN, ModEntities.WHITE_PAWN};
        for (int i = 0; i < types.length; i++) {
            if (!(types[i].create(level, EntitySpawnReason.COMMAND) instanceof WhitePieceEntity p)) continue;
            double a = i * Math.PI * 2 / types.length;
            p.snapTo(player.getX() + Math.cos(a) * 3, player.getY(), player.getZ() + Math.sin(a) * 3, player.getYRot(), 0);
            p.tame(player);
            p.setOrder(ArmyOrder.FOLLOW);
            if (p.getKind() == PieceKind.PAWN) p.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.IRON_PICKAXE));
            if (p.getKind() == PieceKind.ROOK || p.getKind() == PieceKind.KNIGHT) p.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.IRON_SWORD));
            level.addFreshEntity(p);
            if (p instanceof WhiteKingEntity k) king = k;
        }
        if (king != null) registerKing(king, player.getUUID());
        TheChessPeaDoor.LOGGER.debug("Spawned test army for {}", player.getName().getString());
        return king;
    }

    /** For tests / commands: the whole army's living entities. */
    public static List<WhitePieceEntity> armyOf(ServerPlayer player) {
        WhiteKingEntity king = nearestKing(player);
        return king == null ? List.of() : members(player.level(), king);
    }

    @SuppressWarnings("unused")
    private static boolean isLiving(LivingEntity e) { return e.isAlive(); }
}
