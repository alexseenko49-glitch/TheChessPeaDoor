package com.thechesspeadoor.entity.army;

import com.thechesspeadoor.entity.piece.PieceAction;
import com.thechesspeadoor.registry.ModEntities;
import com.thechesspeadoor.registry.ModSounds;
import com.thechesspeadoor.world.ChessRealm;
import com.thechesspeadoor.world.structure.RealmStructures;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * v9 §60 L4 negotiations: a level-4 piece builds a «Дом переговоров» (7×7 wooden hall, vanilla blocks) next to the
 * nearest Black castle (or by the king when there is none loaded) and holds a scripted talk with the Black King; the
 * player only watches. Random outcome: peace for 3–7 days (no castle raids, the King menu shows the days left),
 * tribute (gold and emeralds at the hall) or war (black pawns attack).
 */
public final class Negotiation {
    private Negotiation() {}

    private static final class Session {
        final ServerLevel level;
        final UUID owner;
        final BlockPos origin;
        final List<BlockPos> plan = new ArrayList<>();
        final List<BlockState> states = new ArrayList<>();
        int placed, scene, ticks;
        @Nullable
        WhitePieceEntity speaker;
        @Nullable
        ArmyOrder speakerOrder;

        Session(ServerLevel level, UUID owner, BlockPos origin) {
            this.level = level;
            this.owner = owner;
            this.origin = origin;
        }
    }

    private static final Map<UUID, Session> SESSIONS = new ConcurrentHashMap<>();

    public static void init() {
        ServerTickEvents.END_SERVER_TICK.register(Negotiation::tick);
    }

    public static int peaceDays(ServerLevel level, @Nullable UUID owner) {
        if (owner == null) return 0;
        long left = ArmyData.get(level.getServer()).peaceUntil(owner) - level.getServer().overworld().getGameTime();
        return left <= 0 ? 0 : (int) ((left + 23999) / 24000);
    }

    public static boolean atPeace(ServerLevel level, @Nullable UUID owner) { return peaceDays(level, owner) > 0; }

    public static String start(ServerPlayer player, WhiteKingEntity king) {
        ServerLevel level = player.level();
        UUID owner = king.ownerUUID();
        if (owner == null) return "gui.thechesspeadoor.negotiation.msg.need_l4";
        if (SESSIONS.containsKey(owner)) return "gui.thechesspeadoor.negotiation.msg.busy";
        WhitePieceEntity speaker = ArmyManager.members(level, king).stream().filter(p -> p.getIntellect() >= 4)
                .max(Comparator.comparingInt(WhitePieceEntity::getIntellect)).orElse(null);
        if (speaker == null) return "gui.thechesspeadoor.negotiation.msg.need_l4";
        BlockPos origin = null;
        String key = "gui.thechesspeadoor.negotiation.msg.started";
        if (ChessRealm.isRealm(level)) {
            BlockPos castle = RealmStructures.locate(level, RealmStructures.RAID_CASTLES, king.blockPosition(), 600);
            if (castle != null) {
                Vec3 dir = Vec3.atCenterOf(king.blockPosition()).subtract(Vec3.atCenterOf(castle)).multiply(1, 0, 1);
                dir = dir.lengthSqr() < 1 ? new Vec3(1, 0, 0) : dir.normalize();
                BlockPos p = BlockPos.containing(castle.getX() + dir.x * 44, castle.getY(), castle.getZ() + dir.z * 44);
                if (level.isLoaded(p)) origin = p;
            }
        }
        if (origin == null) {
            key = "gui.thechesspeadoor.negotiation.msg.no_castle";
            Vec3 look = king.getLookAngle();
            origin = BlockPos.containing(king.getX() + look.x * 8, king.getY(), king.getZ() + look.z * 8);
        }
        origin = new BlockPos(origin.getX() - 3, level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, origin.getX(), origin.getZ()), origin.getZ() - 3);
        Session s = new Session(level, owner, origin);
        plan(s);
        s.speaker = speaker;
        s.speakerOrder = speaker.getOrder();
        speaker.setOrder(ArmyOrder.STAY);
        SESSIONS.put(owner, s);
        return key;
    }

    private static void add(Session s, BlockPos p, BlockState st) {
        s.plan.add(p);
        s.states.add(st);
    }

    /** 7×7 hall: plank floor, log corners, plank walls (3 high) with windows and a door, slab roof, a table and two seats. */
    private static void plan(Session s) {
        BlockPos o = s.origin;
        for (int x = 0; x < 7; x++) for (int z = 0; z < 7; z++) add(s, o.offset(x, -1, z), Blocks.OAK_PLANKS.defaultBlockState());
        for (int y = 0; y < 3; y++) {
            for (int x = 0; x < 7; x++) for (int z = 0; z < 7; z++) {
                boolean edge = x == 0 || x == 6 || z == 0 || z == 6;
                if (!edge) continue;
                boolean corner = (x == 0 || x == 6) && (z == 0 || z == 6);
                if (z == 0 && x == 3 && y < 2) continue; // door
                BlockState st = corner ? Blocks.OAK_LOG.defaultBlockState()
                        : y == 1 && (x == 3 || z == 3) ? Blocks.GLASS_PANE.defaultBlockState() : Blocks.OAK_PLANKS.defaultBlockState();
                add(s, o.offset(x, y, z), st);
            }
        }
        for (int x = 0; x < 7; x++) for (int z = 0; z < 7; z++) add(s, o.offset(x, 3, z), Blocks.SPRUCE_SLAB.defaultBlockState());
        BlockState door = Blocks.OAK_DOOR.defaultBlockState().setValue(DoorBlock.FACING, Direction.NORTH);
        add(s, o.offset(3, 0, 0), door.setValue(DoorBlock.HALF, DoubleBlockHalf.LOWER));
        add(s, o.offset(3, 1, 0), door.setValue(DoorBlock.HALF, DoubleBlockHalf.UPPER));
        add(s, o.offset(3, 0, 3), Blocks.OAK_FENCE.defaultBlockState());
        add(s, o.offset(3, 1, 3), Blocks.WHITE_CARPET.defaultBlockState());
        add(s, o.offset(2, 0, 3), Blocks.OAK_STAIRS.defaultBlockState());
        add(s, o.offset(4, 0, 3), Blocks.DARK_OAK_STAIRS.defaultBlockState());
        add(s, o.offset(3, 2, 3), Blocks.LANTERN.defaultBlockState().setValue(net.minecraft.world.level.block.LanternBlock.HANGING, true));
    }

    private static void say(Session s, Component c) {
        Vec3 at = Vec3.atCenterOf(s.origin.offset(3, 0, 3));
        for (ServerPlayer p : s.level.players()) {
            if (p.getUUID().equals(s.owner) || p.position().distanceToSqr(at) < 96 * 96) {
                p.displayClientMessage(c.copy().withStyle(ChatFormatting.YELLOW), false);
            }
        }
    }

    private static void tick(MinecraftServer server) {
        for (Session s : List.copyOf(SESSIONS.values())) {
            s.ticks++;
            if (s.placed < s.plan.size()) {
                if (s.ticks % 2 != 0) continue;
                BlockPos p = s.plan.get(s.placed);
                BlockState st = s.states.get(s.placed);
                s.placed++;
                if (!s.level.isLoaded(p)) continue;
                BlockState old = s.level.getBlockState(p);
                if (old.hasBlockEntity()) continue;
                s.level.setBlock(p, st, net.minecraft.world.level.block.Block.UPDATE_CLIENTS);
                if (s.speaker != null && s.speaker.isAlive()) {
                    s.speaker.holdAction(PieceAction.BUILD, 6);
                    if (s.placed % 8 == 0) s.level.playSound(null, p, ModSounds.ARMY_BUILD, SoundSource.NEUTRAL, 0.7F, 1.0F);
                }
                if (s.placed == s.plan.size()) {
                    s.ticks = 0;
                    if (s.speaker != null && s.speaker.isAlive()) s.speaker.teleportNear(s.origin.offset(2, 0, 2), false);
                }
                continue;
            }
            if (s.ticks % 60 != 0) continue;
            s.scene++;
            if (s.speaker != null && s.speaker.isAlive()) s.speaker.setAction(PieceAction.COMMAND);
            switch (s.scene) {
                case 1 -> say(s, Component.translatable("gui.thechesspeadoor.negotiation.line1"));
                case 2 -> say(s, Component.translatable("gui.thechesspeadoor.negotiation.line2"));
                case 3 -> say(s, Component.translatable("gui.thechesspeadoor.negotiation.line3",
                        s.speaker == null ? Component.literal("?") : s.speaker.getDisplayName()));
                case 4 -> say(s, Component.translatable("gui.thechesspeadoor.negotiation.line4"));
                default -> {
                    outcome(s);
                    if (s.speaker != null && s.speaker.isAlive() && s.speakerOrder != null) {
                        s.speaker.setOrder(s.speakerOrder);
                        WhiteKingEntity k = s.speaker.king();
                        if (k != null) s.speaker.teleportNear(k.blockPosition(), false);
                    }
                    SESSIONS.remove(s.owner);
                }
            }
        }
    }

    private static void outcome(Session s) {
        ServerLevel level = s.level;
        int roll = level.getRandom().nextInt(3);
        BlockPos c = s.origin.offset(3, 0, 3);
        if (roll == 0) {
            int days = 3 + level.getRandom().nextInt(5);
            ArmyData.get(level.getServer()).setPeaceUntil(s.owner, level.getServer().overworld().getGameTime() + days * 24000L);
            say(s, Component.translatable("gui.thechesspeadoor.negotiation.peace_result", days));
            level.playSound(null, c, SoundEvents.PLAYER_LEVELUP, SoundSource.NEUTRAL, 1.0F, 0.8F);
        } else if (roll == 1) {
            say(s, Component.translatable("gui.thechesspeadoor.negotiation.tribute_result"));
            Vec3 at = Vec3.atCenterOf(c.above());
            for (ItemStack st : new ItemStack[]{new ItemStack(Items.GOLD_INGOT, 8 + level.getRandom().nextInt(9)), new ItemStack(Items.EMERALD, 4)}) {
                level.addFreshEntity(new net.minecraft.world.entity.item.ItemEntity(level, at.x, at.y, at.z, st));
            }
            level.playSound(null, c, SoundEvents.CHAIN_PLACE, SoundSource.NEUTRAL, 1.0F, 1.0F);
        } else {
            say(s, Component.translatable("gui.thechesspeadoor.negotiation.war_result"));
            ArmyData.get(level.getServer()).setPeaceUntil(s.owner, 0);
            for (int i = 0; i < 3; i++) {
                if (!(ModEntities.PAWN.create(level, EntitySpawnReason.EVENT) instanceof Mob m)) continue;
                m.snapTo(c.getX() + 0.5 + (i - 1) * 2, c.getY(), c.getZ() + 6.5, 0, 0);
                level.addFreshEntity(m);
            }
            level.playSound(null, c, ModSounds.ARMY_HORN, SoundSource.HOSTILE, 2.0F, 0.6F);
        }
    }
}
