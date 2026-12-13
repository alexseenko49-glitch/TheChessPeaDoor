package com.thechesspeadoor.command;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.thechesspeadoor.entity.army.ArmyManager;
import com.thechesspeadoor.entity.army.Intellect;
import com.thechesspeadoor.entity.army.KingMenu;
import com.thechesspeadoor.entity.army.WhiteKingEntity;
import com.thechesspeadoor.entity.army.WhitePieceEntity;
import java.util.Comparator;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

/** v9 test commands (ARCHITECTURE.md §59–§62), all op level 2. */
public final class V9Commands {
    private V9Commands() {}

    private static LiteralArgumentBuilder<CommandSourceStack> op(String name) {
        return Commands.literal(name).requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS));
    }

    static void addArmy(LiteralArgumentBuilder<CommandSourceStack> army) {
        army.then(op("intellect").then(Commands.argument("level", IntegerArgumentType.integer(Intellect.MIN, Intellect.MAX))
                .executes(V9Commands::intellect)));
        army.then(op("pages").then(Commands.argument("page", IntegerArgumentType.integer(1, 4)).executes(ctx -> {
            ServerPlayer p = ctx.getSource().getPlayerOrException();
            WhiteKingEntity king = ArmyManager.nearestKing(p);
            if (king == null) {
                ctx.getSource().sendFailure(Component.translatable("commands.thechesspeadoor.army.no_king"));
                return 0;
            }
            KingMenu.send(p, king, IntegerArgumentType.getInteger(ctx, "page"), true);
            return 1;
        })));
    }

    /** {@code /chesspeadoor army intellect <1-5>}: sets the level of the nearest white piece (within 16 blocks). */
    private static int intellect(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        ServerPlayer p = ctx.getSource().getPlayerOrException();
        int level = IntegerArgumentType.getInteger(ctx, "level");
        WhitePieceEntity piece = p.level().getEntitiesOfClass(WhitePieceEntity.class, p.getBoundingBox().inflate(16.0), WhitePieceEntity::isAlive)
                .stream().min(Comparator.comparingDouble(p::distanceToSqr)).orElse(null);
        if (piece == null) {
            ctx.getSource().sendFailure(Component.translatable("commands.thechesspeadoor.army.no_piece"));
            return 0;
        }
        piece.setIntellect(level);
        piece.setHealth(piece.getMaxHealth());
        ctx.getSource().sendSuccess(() -> Component.translatable("commands.thechesspeadoor.army.intellect", piece.getDisplayName(), level), true);
        return 1;
    }
}
