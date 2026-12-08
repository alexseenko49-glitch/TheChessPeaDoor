package com.thechesspeadoor.command;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.thechesspeadoor.entity.army.ArmyData;
import com.thechesspeadoor.entity.army.ArmyManager;
import com.thechesspeadoor.entity.army.BaseManager;
import com.thechesspeadoor.registry.ModComponents;
import com.thechesspeadoor.registry.ModItems;
import com.thechesspeadoor.world.structure.RealmStructures;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import com.thechesspeadoor.entity.army.WhiteKingEntity;
import com.thechesspeadoor.entity.army.WhitePieceEntity;
import java.util.Comparator;
import java.util.List;
import net.minecraft.commands.CommandBuildContext;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.item.ItemArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

/**
 * v8 commands (ARCHITECTURE.md §50–§56). {@code /chesspeadoor army decline <id>} is the target of the clickable
 * «Не надо мне» chat line (permission level 0, owner only); everything else is an op test helper.
 */
public final class V8Commands {
    private V8Commands() {}

    private static LiteralArgumentBuilder<CommandSourceStack> op(String name) {
        return Commands.literal(name).requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS));
    }

    /** Adds the v8 sub-commands to {@code /chesspeadoor army}. */
    static void addArmy(LiteralArgumentBuilder<CommandSourceStack> army, CommandBuildContext buildContext) {
        army.then(Commands.literal("decline")
                .then(Commands.argument("id", IntegerArgumentType.integer()).executes(V8Commands::decline)));
        army.then(op("give_loot").then(Commands.argument("item", ItemArgument.item(buildContext))
                .executes(ctx -> giveLoot(ctx, 1))
                .then(Commands.argument("count", IntegerArgumentType.integer(1, 64 * WhitePieceEntity.BAG_SIZE))
                        .executes(ctx -> giveLoot(ctx, IntegerArgumentType.getInteger(ctx, "count"))))));
        army.then(op("deliver").executes(V8Commands::deliver));
        army.then(op("craft").executes(V8Commands::craft));
        army.then(op("capture_castle").executes(ctx -> order(ctx, com.thechesspeadoor.entity.army.ArmyOrder.RAID.ordinal(),
                com.thechesspeadoor.network.ModPayloads.ArmyCommand.CAPTURE_BIT)));
        army.then(op("capture_village").executes(ctx -> order(ctx, com.thechesspeadoor.entity.army.ArmyOrder.RAID.ordinal(),
                com.thechesspeadoor.network.ModPayloads.ArmyCommand.CAPTURE_BIT | 1)));
        army.then(op("territories").executes(V8Commands::territories));
        army.then(op("release").then(Commands.argument("id", IntegerArgumentType.integer(1)).executes(ctx -> {
            ServerPlayer p = ctx.getSource().getPlayerOrException();
            boolean ok = com.thechesspeadoor.entity.army.TerritoryManager.release(p.level().getServer(), p.getUUID(), IntegerArgumentType.getInteger(ctx, "id"));
            ctx.getSource().sendSuccess(() -> Component.translatable(ok ? "gui.thechesspeadoor.army.msg.released" : "gui.thechesspeadoor.army.msg.release_failed"), false);
            return ok ? 1 : 0;
        })));
        army.then(op("delivery")
                .then(Commands.literal("player").executes(ctx -> setDelivery(ctx, true)))
                .then(Commands.literal("chest").executes(ctx -> setDelivery(ctx, false))));
    }

    /** {@code /chesspeadoor base ...} — acts as the Black Crown menu at the player's position (§51). */
    static LiteralArgumentBuilder<CommandSourceStack> base() {
        return op("base")
                .then(Commands.literal("claim").executes(ctx -> baseAction(ctx, p -> BaseManager.claim(p, p.blockPosition()))))
                .then(Commands.literal("rebuild").executes(ctx -> baseAction(ctx, BaseManager::rebuild)))
                .then(Commands.literal("house").executes(ctx -> baseAction(ctx, p -> BaseManager.house(p, 1)))
                        .then(Commands.argument("count", IntegerArgumentType.integer(1, 5))
                                .executes(ctx -> baseAction(ctx, p -> BaseManager.house(p, IntegerArgumentType.getInteger(ctx, "count"))))))
                .then(Commands.literal("stop").executes(ctx -> baseAction(ctx, BaseManager::stop)))
                .then(Commands.literal("menu").executes(ctx -> {
                    ServerPlayer p = ctx.getSource().getPlayerOrException();
                    BaseManager.sendStatus(p, p.blockPosition(), true);
                    return 1;
                }))
                .then(Commands.literal("crown").executes(V8Commands::crown));
    }

    private static int baseAction(CommandContext<CommandSourceStack> ctx, java.util.function.Function<ServerPlayer, String> action)
            throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        ServerPlayer p = ctx.getSource().getPlayerOrException();
        String key = action.apply(p);
        ctx.getSource().sendSuccess(() -> Component.translatable(key), false);
        return 1;
    }

    /** {@code /chesspeadoor base crown}: a Black Crown that knows the castle the player stands in (test helper). */
    private static int crown(CommandContext<CommandSourceStack> ctx) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        ServerPlayer p = ctx.getSource().getPlayerOrException();
        ServerLevel level = p.level();
        BlockPos at = p.blockPosition();
        var start = RealmStructures.startContaining(level, at, RealmStructures.Kind.BLACK_CASTLE);
        BoundingBox box = start != null ? start.getBoundingBox()
                : new BoundingBox(at.getX() - 26, at.getY() - 6, at.getZ() - 26, at.getX() + 26, at.getY() + 18, at.getZ() + 26);
        ItemStack crown = new ItemStack(ModItems.BLACK_CROWN);
        crown.set(ModComponents.CROWN_CASTLE, new ModComponents.CrownCastle(level.dimension(), box, box.getCenter()));
        if (!p.getInventory().add(crown)) p.drop(crown, false);
        ctx.getSource().sendSuccess(() -> Component.translatable("commands.thechesspeadoor.base.crown", box.getCenter().toShortString()), false);
        return 1;
    }

    // ------------------------------------------------------------------ army

    private static int order(CommandContext<CommandSourceStack> ctx, int order, int target) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        ServerPlayer p = ctx.getSource().getPlayerOrException();
        WhiteKingEntity king = ArmyManager.nearestKing(p);
        if (king == null) {
            ctx.getSource().sendFailure(Component.translatable("commands.thechesspeadoor.army.no_king"));
            return 0;
        }
        String result = ArmyManager.command(p, king, order, target);
        ctx.getSource().sendSuccess(() -> Component.translatable(result), false);
        return 1;
    }

    private static int territories(CommandContext<CommandSourceStack> ctx) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        ServerPlayer p = ctx.getSource().getPlayerOrException();
        var list = com.thechesspeadoor.entity.army.Territories.get(p.level().getServer()).ofOwner(p.getUUID());
        if (list.isEmpty()) ctx.getSource().sendSuccess(() -> Component.translatable("gui.thechesspeadoor.army.territories.none"), false);
        for (var t : list) {
            ctx.getSource().sendSuccess(() -> Component.literal("#" + t.id() + " ").append(Component.translatable(t.kind().key()))
                    .append(" " + t.dimension().identifier() + " " + t.center().toShortString()), false);
        }
        return list.size();
    }

    private static int decline(CommandContext<CommandSourceStack> ctx) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        ServerPlayer p = ctx.getSource().getPlayerOrException();
        int id = IntegerArgumentType.getInteger(ctx, "id");
        WhitePieceEntity piece = null;
        for (ServerLevel l : p.level().getServer().getAllLevels()) {
            Entity e = l.getEntity(id);
            if (e instanceof WhitePieceEntity w) { piece = w; break; }
        }
        if (piece == null || !piece.isAlive() || !piece.isOwnedBy(p)) {
            ctx.getSource().sendFailure(Component.translatable("commands.thechesspeadoor.army.decline.none"));
            return 0;
        }
        if (!piece.decline()) {
            ctx.getSource().sendFailure(Component.translatable("commands.thechesspeadoor.army.decline.nothing"));
            return 0;
        }
        WhitePieceEntity w = piece;
        ctx.getSource().sendSuccess(() -> Component.translatable("gui.thechesspeadoor.army.deliver.declined", w.getDisplayName()), false);
        return 1;
    }

    /** The player's tamed pieces within 32 blocks, nearest first. */
    private static List<WhitePieceEntity> ownPieces(ServerPlayer p, double range) {
        List<WhitePieceEntity> list = p.level().getEntitiesOfClass(WhitePieceEntity.class, p.getBoundingBox().inflate(range),
                w -> w.isAlive() && w.isTame() && w.isOwnedBy(p));
        list.sort(Comparator.comparingDouble(w -> w.distanceToSqr(p)));
        return list;
    }

    @Nullable
    private static WhitePieceEntity nearestPiece(ServerPlayer p) {
        List<WhitePieceEntity> list = ownPieces(p, 32);
        // prefer a non-king piece (the king leads raids)
        for (WhitePieceEntity w : list) if (!(w instanceof WhiteKingEntity)) return w;
        return list.isEmpty() ? null : list.get(0);
    }

    private static int giveLoot(CommandContext<CommandSourceStack> ctx, int count) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        ServerPlayer p = ctx.getSource().getPlayerOrException();
        WhitePieceEntity w = nearestPiece(p);
        if (w == null) {
            ctx.getSource().sendFailure(Component.translatable("commands.thechesspeadoor.army.no_piece"));
            return 0;
        }
        var input = ItemArgument.getItem(ctx, "item");
        int left = count, added = 0;
        while (left > 0) {
            ItemStack s = input.createItemStack(1, false);
            int n = Math.min(left, s.getMaxStackSize());
            s.setCount(n);
            left -= n;
            ItemStack rest = w.bag().addItem(s);
            added += n - rest.getCount();
            if (!rest.isEmpty()) break;
        }
        int a = added;
        ctx.getSource().sendSuccess(() -> Component.translatable("commands.thechesspeadoor.army.give_loot", a, w.getDisplayName()), false);
        return a;
    }

    private static int deliver(CommandContext<CommandSourceStack> ctx) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        ServerPlayer p = ctx.getSource().getPlayerOrException();
        WhiteKingEntity king = ArmyManager.nearestKing(p);
        List<WhitePieceEntity> army = king != null ? ArmyManager.members(p.level(), king) : ownPieces(p, 96);
        int n = 0;
        for (WhitePieceEntity w : army) {
            if (w.bag().isEmpty() || w.crafter().active()) continue;
            w.setDepositPending(true);
            n++;
        }
        int c = n;
        ctx.getSource().sendSuccess(() -> Component.translatable("commands.thechesspeadoor.army.deliver", c), false);
        return n;
    }

    private static int craft(CommandContext<CommandSourceStack> ctx) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        ServerPlayer p = ctx.getSource().getPlayerOrException();
        for (WhitePieceEntity w : ownPieces(p, 32)) {
            if (w.decline()) {
                ctx.getSource().sendSuccess(() -> Component.translatable("gui.thechesspeadoor.army.deliver.declined", w.getDisplayName()), false);
                return 1;
            }
        }
        ctx.getSource().sendFailure(Component.translatable("commands.thechesspeadoor.army.decline.nothing"));
        return 0;
    }

    private static int setDelivery(CommandContext<CommandSourceStack> ctx, boolean toPlayer) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        ServerPlayer p = ctx.getSource().getPlayerOrException();
        ArmyData.get(p.level().getServer()).setDeliverToPlayer(p.getUUID(), toPlayer);
        ctx.getSource().sendSuccess(() -> Component.translatable(toPlayer ? "gui.thechesspeadoor.army.msg.deliver_player"
                : "gui.thechesspeadoor.army.msg.deliver_chest"), false);
        return 1;
    }
}
