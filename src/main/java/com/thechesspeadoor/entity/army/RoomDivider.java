package com.thechesspeadoor.entity.army;

import com.thechesspeadoor.registry.ModComponents;
import com.thechesspeadoor.registry.ModItems;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import org.jetbrains.annotations.Nullable;

/**
 * v9 §59 Room Divider: binding the item to a piece (King menu «Комнаты»), marking the two corners, and the particle
 * outline shown to a player holding a bound divider.
 */
public final class RoomDivider {
    private RoomDivider() {}

    public static final int MAX_SPAN = 32;
    private static final DustParticleOptions GOLD = new DustParticleOptions(0xFFD060, 1.0F);

    public static void init() {
        ServerTickEvents.END_SERVER_TICK.register(RoomDivider::tick);
    }

    /** King menu: writes {@code room_target} = {@code piece} into the divider held in the main hand. */
    public static String select(ServerPlayer player, @Nullable WhitePieceEntity piece) {
        if (piece == null) return "gui.thechesspeadoor.intellect.msg.no_member";
        ItemStack s = player.getItemInHand(InteractionHand.MAIN_HAND);
        if (!s.is(ModItems.ROOM_DIVIDER)) return "gui.thechesspeadoor.rooms.msg.no_divider";
        s.set(ModComponents.ROOM_TARGET, new ModComponents.RoomTarget(piece.getUUID(), piece.getDisplayName().getString() + " #" + piece.shortId()));
        s.remove(ModComponents.ROOM_CORNER);
        player.level().playSound(null, player.blockPosition(), SoundEvents.BOOK_PAGE_TURN, SoundSource.PLAYERS, 1.0F, 1.2F);
        return "gui.thechesspeadoor.rooms.msg.bound";
    }

    private static void tell(ServerPlayer p, Component c) {
        p.displayClientMessage(c.copy().withStyle(ChatFormatting.GOLD), true);
    }

    /** Right-click of a block with the divider. */
    public static void use(ServerPlayer player, ItemStack stack, BlockPos pos, boolean shift) {
        ModComponents.RoomTarget target = stack.get(ModComponents.ROOM_TARGET);
        if (target == null) {
            tell(player, Component.translatable("gui.thechesspeadoor.rooms.msg.no_target"));
            return;
        }
        ServerLevel level = player.level();
        ArmyData data = ArmyData.get(level.getServer());
        if (shift) {
            stack.remove(ModComponents.ROOM_CORNER);
            data.setRoom(target.entity(), null);
            refreshPiece(level.getServer(), target);
            tell(player, Component.translatable("gui.thechesspeadoor.rooms.msg.cleared"));
            return;
        }
        BlockPos a = stack.get(ModComponents.ROOM_CORNER);
        if (a == null) {
            stack.set(ModComponents.ROOM_CORNER, pos.immutable());
            tell(player, Component.translatable("gui.thechesspeadoor.rooms.msg.corner_a", pos.toShortString()));
            level.playSound(null, pos, SoundEvents.NOTE_BLOCK_CHIME.value(), SoundSource.PLAYERS, 0.8F, 1.2F);
            return;
        }
        BoundingBox box = BoundingBox.fromCorners(a, pos);
        // the floor blocks are clicked: the room is the air above them (at least 2 high)
        box = new BoundingBox(box.minX(), box.minY() + (a.getY() == pos.getY() ? 1 : 0), box.minZ(), box.maxX(),
                Math.max(box.maxY(), box.minY() + 2), box.maxZ());
        if (box.getXSpan() > MAX_SPAN || box.getZSpan() > MAX_SPAN || box.getYSpan() > MAX_SPAN) {
            tell(player, Component.translatable("gui.thechesspeadoor.rooms.msg.too_big"));
            stack.remove(ModComponents.ROOM_CORNER);
            return;
        }
        stack.remove(ModComponents.ROOM_CORNER);
        data.setRoom(target.entity(), new ArmyData.Room(level.dimension(), box));
        refreshPiece(level.getServer(), target);
        tell(player, Component.translatable("gui.thechesspeadoor.rooms.msg.corner_b", target.name(), box.getXSpan(), box.getYSpan(), box.getZSpan()));
        level.playSound(null, pos, SoundEvents.NOTE_BLOCK_CHIME.value(), SoundSource.PLAYERS, 0.8F, 1.6F);
        level.sendParticles(ParticleTypes.HAPPY_VILLAGER, box.getCenter().getX() + 0.5, box.minY() + 0.5, box.getCenter().getZ() + 0.5, 20,
                box.getXSpan() / 3.0, 0.3, box.getZSpan() / 3.0, 0.0);
    }

    private static void refreshPiece(MinecraftServer server, ModComponents.RoomTarget t) {
        for (ServerLevel l : server.getAllLevels()) {
            if (l.getEntity(t.entity()) instanceof WhitePieceEntity w) w.refreshRoom();
        }
    }

    // ------------------------------------------------------------------ outline

    private static void tick(MinecraftServer server) {
        if (server.getTickCount() % 10 != 0) return;
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            ItemStack s = p.getMainHandItem();
            if (!s.is(ModItems.ROOM_DIVIDER)) s = p.getOffhandItem();
            if (!s.is(ModItems.ROOM_DIVIDER)) continue;
            ModComponents.RoomTarget t = s.get(ModComponents.ROOM_TARGET);
            if (t == null) continue;
            ServerLevel level = p.level();
            BlockPos corner = s.get(ModComponents.ROOM_CORNER);
            if (corner != null) {
                level.sendParticles(p, ParticleTypes.END_ROD, true, false, corner.getX() + 0.5, corner.getY() + 1.1, corner.getZ() + 0.5, 3, 0.1, 0.1, 0.1, 0.0);
            }
            ArmyData.Room room = ArmyData.get(server).room(t.entity());
            if (room != null && room.dimension() == level.dimension()) outline(p, level, room.box());
        }
    }

    private static void outline(ServerPlayer p, ServerLevel level, BoundingBox b) {
        double x0 = b.minX(), y0 = b.minY(), z0 = b.minZ(), x1 = b.maxX() + 1, y1 = b.maxY() + 1, z1 = b.maxZ() + 1;
        double[][] edges = {
                {x0, y0, z0, x1, y0, z0}, {x0, y0, z1, x1, y0, z1}, {x0, y1, z0, x1, y1, z0}, {x0, y1, z1, x1, y1, z1},
                {x0, y0, z0, x0, y0, z1}, {x1, y0, z0, x1, y0, z1}, {x0, y1, z0, x0, y1, z1}, {x1, y1, z0, x1, y1, z1},
                {x0, y0, z0, x0, y1, z0}, {x1, y0, z0, x1, y1, z0}, {x0, y0, z1, x0, y1, z1}, {x1, y0, z1, x1, y1, z1}};
        for (double[] e : edges) {
            double len = Math.sqrt(Math.pow(e[3] - e[0], 2) + Math.pow(e[4] - e[1], 2) + Math.pow(e[5] - e[2], 2));
            int n = Math.max(2, Math.min(32, (int) len));
            for (int i = 0; i <= n; i++) {
                double f = i / (double) n;
                level.sendParticles(p, GOLD, true, false, e[0] + (e[3] - e[0]) * f, e[1] + (e[4] - e[1]) * f, e[2] + (e[5] - e[2]) * f,
                        1, 0, 0, 0, 0);
            }
        }
    }
}
