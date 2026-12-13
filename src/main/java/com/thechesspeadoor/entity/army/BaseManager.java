package com.thechesspeadoor.entity.army;

import com.thechesspeadoor.network.ModPayloads;
import com.thechesspeadoor.registry.ModComponents;
import com.thechesspeadoor.registry.ModItems;
import com.thechesspeadoor.registry.ModSounds;
import com.thechesspeadoor.world.structure.RealmBuilder;
import com.thechesspeadoor.world.structure.RealmStructures;
import java.util.List;
import java.util.UUID;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.phys.AABB;
import org.jetbrains.annotations.Nullable;

/**
 * v8 bases with the Black Crown (ARCHITECTURE.md §51): the {@code base_command} / {@code base_status} payloads, claiming
 * a base (radius 32; a defeated castle/outpost becomes a captured territory), ordering the rebuild and houses, and the
 * crown on one's own White King (instant capture of the crown's castle).
 */
public final class BaseManager {
    private BaseManager() {}

    public static void init() {
        ServerPlayNetworking.registerGlobalReceiver(ModPayloads.BaseCommand.TYPE, (payload, ctx) -> onCommand(ctx.player(), payload));
        BaseBuilder.init();
        CastleWall.init();
    }

    private static void onCommand(ServerPlayer player, ModPayloads.BaseCommand msg) {
        if (player.blockPosition().distSqr(msg.pos()) > 160 * 160) return;
        if (msg.action() != ModPayloads.BaseCommand.REFRESH) {
            String result = switch (msg.action()) {
                case ModPayloads.BaseCommand.CLAIM -> claim(player, msg.pos());
                case ModPayloads.BaseCommand.REBUILD -> rebuild(player);
                case ModPayloads.BaseCommand.HOUSE -> house(player, msg.count());
                case ModPayloads.BaseCommand.STOP -> stop(player);
                case ModPayloads.BaseCommand.EXTEND -> extend(player);
                default -> null;
            };
            if (result != null) player.displayClientMessage(Component.translatable(result).withStyle(ChatFormatting.GOLD), true);
        }
        sendStatus(player, msg.pos(), false);
    }

    @Nullable
    static WhiteKingEntity king(ServerPlayer player) {
        WhiteKingEntity k = ArmyManager.kingOf(player.level(), player.getUUID());
        return k != null ? k : ArmyManager.nearestKing(player);
    }

    /** The crown (with {@code crown_castle}) the player is holding, or null. */
    @Nullable
    private static ModComponents.CrownCastle heldCrown(ServerPlayer player) {
        for (InteractionHand h : InteractionHand.values()) {
            ItemStack s = player.getItemInHand(h);
            if (s.is(ModItems.BLACK_CROWN) && s.has(ModComponents.CROWN_CASTLE)) return s.get(ModComponents.CROWN_CASTLE);
        }
        return null;
    }

    /** A castle / outpost at {@code pos}: worldgen structures, or the box of the held crown. */
    record Detected(Territories.Kind kind, BoundingBox box) {}

    @Nullable
    static Detected detect(ServerLevel level, BlockPos pos, @Nullable ModComponents.CrownCastle crown) {
        StructureStart s = RealmStructures.startContaining(level, pos, RealmStructures.Kind.BLACK_CASTLE);
        if (s != null) return new Detected(Territories.Kind.CASTLE, s.getBoundingBox());
        s = RealmStructures.startContaining(level, pos, RealmStructures.Kind.BLACK_OUTPOST);
        if (s != null) return new Detected(Territories.Kind.OUTPOST, s.getBoundingBox());
        if (crown != null && crown.dimension() == level.dimension() && crown.box().isInside(pos)) return new Detected(Territories.Kind.CASTLE, crown.box());
        return null;
    }

    /** Raided: no black piece / sentinel left inside (and for a castle, its King is gone). */
    static boolean defeated(ServerLevel level, Detected d) {
        if (!TerritoryManager.garrisonDefeated(level, d.box())) return false;
        return level.getEntitiesOfClass(Mob.class, AABB.of(d.box().inflatedBy(8)),
                e -> e.isAlive() && e.getTags().contains(RealmBuilder.CASTLE_KING_TAG)).isEmpty();
    }

    /** Army pieces that take base orders. */
    private static List<WhitePieceEntity> army(ServerLevel level, WhiteKingEntity king) {
        return ArmyManager.members(level, king).stream().filter(WhitePieceEntity::isCommandable).toList();
    }

    private static BlockPos surface(ServerLevel level, BlockPos p) {
        return new BlockPos(p.getX(), level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, p.getX(), p.getZ()), p.getZ());
    }

    // ------------------------------------------------------------------ actions

    /** «Сделать базой»: the army's base becomes {@code pos} (radius 32). */
    public static String claim(ServerPlayer player, BlockPos pos) {
        ServerLevel level = player.level();
        WhiteKingEntity king = king(player);
        if (king == null) return "gui.thechesspeadoor.base.msg.no_king";
        if (king.getRaid() != null) return "gui.thechesspeadoor.army.msg.busy";
        UUID owner = player.getUUID();
        Territories.Territory terr = TerritoryManager.ownedAt(level, owner, pos);
        boolean captured = false;
        if (terr == null) {
            Detected d = detect(level, pos, heldCrown(player));
            if (d != null && Territories.get(level.getServer()).find(level, pos) == null && defeated(level, d)) {
                terr = TerritoryManager.capture(level, owner, d.kind(), d.box(), "title.thechesspeadoor.territory.captured");
                captured = true;
            }
        }
        setBase(level, owner, king, pos, terr);
        level.playSound(null, pos, ModSounds.BASE_CLAIM, SoundSource.PLAYERS, 1.5F, 1.0F);
        level.sendParticles(ParticleTypes.END_ROD, pos.getX() + 0.5, pos.getY() + 1.0, pos.getZ() + 0.5, 30, 0.4, 1.0, 0.4, 0.05);
        return captured ? "gui.thechesspeadoor.base.msg.claimed_captured" : "gui.thechesspeadoor.base.msg.claimed";
    }

    private static void setBase(ServerLevel level, UUID owner, WhiteKingEntity king, BlockPos pos, @Nullable Territories.Territory terr) {
        ArmyData data = ArmyData.get(level.getServer());
        BaseBuild old = data.build(owner);
        BaseBuild b;
        if (old != null && old.dimension == level.dimension() && old.base.equals(pos)) {
            b = old;
        } else {
            b = new BaseBuild(level.dimension(), pos);
            if (old != null) b.housesBuilt = old.housesBuilt;
        }
        if (terr != null && terr.kind() != Territories.Kind.VILLAGE) b.rebuildBox = terr.box();
        data.setBuild(owner, b);
        BaseBuilder.resetJob(owner);
        for (WhitePieceEntity p : army(level, king)) {
            p.setBase(pos, WhitePieceEntity.CROWN_BASE_RADIUS);
            p.setDepositPending(false);
            p.setOrder(ArmyOrder.GUARD);
        }
    }

    /** «Перестроить под белый»: only when the base is a captured castle / outpost. */
    public static String rebuild(ServerPlayer player) {
        ServerLevel level = player.level();
        WhiteKingEntity king = king(player);
        if (king == null) return "gui.thechesspeadoor.base.msg.no_king";
        BaseBuild b = BaseBuilder.build(level, player.getUUID());
        if (b == null) return "gui.thechesspeadoor.base.msg.no_base";
        Territories.Territory terr = TerritoryManager.ownedAt(level, player.getUUID(), b.base);
        if (terr == null || terr.kind() == Territories.Kind.VILLAGE) return "gui.thechesspeadoor.base.msg.not_castle";
        if (king.getRaid() != null) return "gui.thechesspeadoor.army.msg.busy";
        b.rebuild = true;
        b.rebuildBox = terr.box();
        ArmyData.get(level.getServer()).setDirty();
        BaseBuilder.resetJob(player.getUUID());
        orderBuild(level, king, b);
        return "gui.thechesspeadoor.base.msg.rebuild";
    }

    /** «Построить домик» ×count. */
    public static String house(ServerPlayer player, int count) {
        ServerLevel level = player.level();
        WhiteKingEntity king = king(player);
        if (king == null) return "gui.thechesspeadoor.base.msg.no_king";
        BaseBuild b = BaseBuilder.build(level, player.getUUID());
        if (b == null) return "gui.thechesspeadoor.base.msg.no_base";
        if (king.getRaid() != null) return "gui.thechesspeadoor.army.msg.busy";
        b.housesQueued = Math.min(10, b.housesQueued + Math.max(1, Math.min(5, count)));
        ArmyData.get(level.getServer()).setDirty();
        orderBuild(level, king, b);
        return "gui.thechesspeadoor.base.msg.house";
    }

    /** v9 §61 cost of «Расширить замок» in ivory bricks. */
    public static final int EXTEND_COST = 64;

    /** v9 §61 «Расширить замок»: +8 blocks on every side of the castle territory and an outer wall ring. */
    public static String extend(ServerPlayer player) {
        ServerLevel level = player.level();
        WhiteKingEntity king = king(player);
        if (king == null) return "gui.thechesspeadoor.base.msg.no_king";
        BaseBuild b = BaseBuilder.build(level, player.getUUID());
        if (b == null) return "gui.thechesspeadoor.base.msg.no_base";
        Territories.Territory terr = TerritoryManager.ownedAt(level, player.getUUID(), b.base);
        if (terr == null || terr.kind() == Territories.Kind.VILLAGE) return "gui.thechesspeadoor.base.msg.not_castle";
        if (b.wallBox != null) return "gui.thechesspeadoor.base.msg.extend_busy";
        net.minecraft.world.item.Item bricks = com.thechesspeadoor.registry.ModBlocks.IVORY_BRICKS.asItem();
        if (!player.getAbilities().instabuild) {
            if (Intellect.count(player, bricks) < EXTEND_COST) return "gui.thechesspeadoor.base.msg.extend_cost";
            int left = EXTEND_COST;
            for (ItemStack s : player.getInventory().getNonEquipmentItems()) {
                if (left <= 0) break;
                if (!s.is(bricks)) continue;
                int take = Math.min(left, s.getCount());
                s.shrink(take);
                left -= take;
            }
        }
        BoundingBox old = terr.box();
        BoundingBox box = new BoundingBox(old.minX() - 8, old.minY(), old.minZ() - 8, old.maxX() + 8, old.maxY(), old.maxZ() + 8);
        Territories.get(level.getServer()).resize(terr.id(), box);
        if (b.rebuildBox != null) b.rebuildBox = box;
        b.wallBox = box;
        b.wallProgress = 0;
        ArmyData.get(level.getServer()).setDirty();
        level.playSound(null, king.getX(), king.getY(), king.getZ(), ModSounds.ARMY_COMMAND, SoundSource.NEUTRAL, 1.0F, 1.0F);
        return "gui.thechesspeadoor.base.msg.extend";
    }

    /** Stops the building (the house under construction is finished). */
    public static String stop(ServerPlayer player) {
        BaseBuild b = BaseBuilder.build(player.level(), player.getUUID());
        if (b == null) return "gui.thechesspeadoor.base.msg.no_base";
        b.rebuild = false;
        b.housesQueued = 0;
        ArmyData.get(player.level().getServer()).setDirty();
        BaseBuilder.resetJob(player.getUUID());
        return "gui.thechesspeadoor.base.msg.stopped";
    }

    private static void orderBuild(ServerLevel level, WhiteKingEntity king, BaseBuild b) {
        for (WhitePieceEntity p : army(level, king)) {
            p.setBase(b.base, WhitePieceEntity.CROWN_BASE_RADIUS);
            p.setDepositPending(false);
            p.setOrder(ArmyOrder.BUILD);
        }
        level.playSound(null, king.getX(), king.getY(), king.getZ(), ModSounds.ARMY_COMMAND, SoundSource.NEUTRAL, 1.0F, 1.0F);
    }

    /** §51: right-click one's own tamed White King with a Black Crown that has {@code crown_castle}. */
    public static boolean crownOnKing(ServerPlayer player, WhiteKingEntity king, ItemStack crown) {
        ModComponents.CrownCastle cc = crown.get(ModComponents.CROWN_CASTLE);
        ServerLevel level = player.level();
        if (cc == null) {
            player.displayClientMessage(Component.translatable("gui.thechesspeadoor.base.msg.crown_plain").withStyle(ChatFormatting.GRAY), true);
            return false;
        }
        if (cc.dimension() != level.dimension()) {
            player.displayClientMessage(Component.translatable("gui.thechesspeadoor.base.msg.crown_dimension").withStyle(ChatFormatting.GRAY), true);
            return false;
        }
        if (king.getRaid() != null) {
            player.displayClientMessage(Component.translatable("gui.thechesspeadoor.army.msg.busy").withStyle(ChatFormatting.GOLD), true);
            return false;
        }
        UUID owner = player.getUUID();
        Territories.Territory terr = TerritoryManager.ownedAt(level, owner, cc.center());
        if (terr == null) {
            level.getChunk(cc.center()); // make sure the centre is loaded for the banner
            terr = TerritoryManager.capture(level, owner, Territories.Kind.CASTLE, cc.box(), "title.thechesspeadoor.territory.castle_yours");
        }
        BlockPos base = surface(level, cc.center());
        setBase(level, owner, king, base, terr);
        crown.consume(1, player);
        return true;
    }

    // ------------------------------------------------------------------ status

    public static void sendStatus(ServerPlayer player, BlockPos pos, boolean open) {
        ServerLevel level = player.level();
        UUID owner = player.getUUID();
        WhiteKingEntity king = king(player);
        BaseBuild b = BaseBuilder.build(level, owner);
        Territories.Territory here = TerritoryManager.ownedAt(level, owner, pos);
        boolean capturable = false;
        if (here == null && Territories.get(level.getServer()).find(level, pos) == null) {
            Detected d = detect(level, pos, heldCrown(player));
            capturable = d != null && defeated(level, d);
        }
        boolean canRebuild = false;
        BaseBuilder.Snapshot snap = null;
        if (b != null) {
            Territories.Territory bt = TerritoryManager.ownedAt(level, owner, b.base);
            canRebuild = bt != null && bt.kind() != Territories.Kind.VILLAGE && !b.rebuild;
            snap = BaseBuilder.snapshot(level, owner, b, WhitePieceEntity.CROWN_BASE_RADIUS);
        }
        boolean isThis = b != null && b.base.distSqr(pos) <= (double) WhitePieceEntity.CROWN_BASE_RADIUS * WhitePieceEntity.CROWN_BASE_RADIUS;
        ServerPlayNetworking.send(player, new ModPayloads.BaseStatus(pos, open, king != null, b != null, b != null ? b.base : BlockPos.ZERO, isThis,
                here == null ? -1 : here.kind().ordinal(), capturable, canRebuild, snap != null && snap.rebuild(),
                snap == null ? 0 : snap.whiteHave(), snap == null ? 0 : snap.whiteNeeded(), snap == null ? 0 : snap.planks(),
                snap == null ? 0 : snap.glass(), snap == null ? 0 : snap.beds(), snap == null ? 0 : snap.progress(),
                snap == null ? 0 : snap.builders(), snap == null ? 0 : snap.housesQueued(), snap == null ? 0 : snap.housesBuilt(),
                snap != null && snap.houseActive(), snap == null ? "" : snap.waiting()));
    }
}
