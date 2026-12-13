package com.thechesspeadoor.command;

import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.thechesspeadoor.entity.army.ArmyManager;
import com.thechesspeadoor.entity.army.ArmyRaid;
import com.thechesspeadoor.entity.army.WhiteKingEntity;
import com.thechesspeadoor.world.structure.RealmBuilder;
import com.thechesspeadoor.world.structure.RealmStructure;
import com.thechesspeadoor.world.structure.RealmStructures;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.levelgen.structure.BoundingBox;

/** v7 op test commands: {@code /chesspeadoor place <structure>} and {@code /chesspeadoor army <order>}. */
public final class V7Commands {
    private V7Commands() {}

    /** {@code /chesspeadoor place <black_outpost|black_castle|fallen_crypt|trian_shrine|chess_city>}. */
    public static LiteralArgumentBuilder<CommandSourceStack> place() {
        LiteralArgumentBuilder<CommandSourceStack> root = Commands.literal("place")
                .requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS));
        for (RealmStructures.Kind kind : RealmStructures.Kind.values()) {
            root.then(Commands.literal(kind.id()).executes(ctx -> {
                ServerPlayer p = ctx.getSource().getPlayerOrException();
                BlockPos origin = placeStructure(p.level(), kind, p.blockPosition());
                ctx.getSource().sendSuccess(() -> Component.translatable("commands.thechesspeadoor.place.success",
                        Component.translatable(kind.translationKey()), origin.toShortString()), true);
                return 1;
            }));
        }
        return root;
    }

    /**
     * {@code /chesspeadoor army <follow|stay|guard|mine|raid_castle|raid_village|cancel|status|spawn>}: orders the
     * nearest tamed White King (within 96 blocks) of the executing player, as the Army Command screen does.
     */
    public static LiteralArgumentBuilder<CommandSourceStack> army(net.minecraft.commands.CommandBuildContext buildContext) {
        // v8: the root is open (the §54 «Не надо мне» link runs "army decline" at permission level 0); every test
        // sub-command still needs level 2.
        LiteralArgumentBuilder<CommandSourceStack> root = Commands.literal("army");
        String[] names = {"follow", "stay", "guard", "mine", "raid_castle", "raid_village", "cancel"};
        int[][] codes = {{0, 0}, {1, 0}, {2, 0}, {3, 0}, {4, 0}, {4, 1}, {com.thechesspeadoor.network.ModPayloads.ArmyCommand.CANCEL, 0}};
        for (int i = 0; i < names.length; i++) {
            int order = codes[i][0], target = codes[i][1];
            root.then(Commands.literal(names[i]).requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS)).executes(ctx -> {
                ServerPlayer p = ctx.getSource().getPlayerOrException();
                WhiteKingEntity king = ArmyManager.nearestKing(p);
                if (king == null) {
                    ctx.getSource().sendFailure(Component.translatable("commands.thechesspeadoor.army.no_king"));
                    return 0;
                }
                String result = ArmyManager.command(p, king, order, target);
                ctx.getSource().sendSuccess(() -> Component.translatable(result), false);
                return 1;
            }));
        }
        root.then(Commands.literal("status").requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS)).executes(ctx -> {
            ServerPlayer p = ctx.getSource().getPlayerOrException();
            WhiteKingEntity king = ArmyManager.nearestKing(p);
            if (king == null) {
                ctx.getSource().sendFailure(Component.translatable("commands.thechesspeadoor.army.no_king"));
                return 0;
            }
            ArmyRaid r = king.getRaid();
            int n = ArmyManager.members(p.level(), king).size();
            ctx.getSource().sendSuccess(() -> Component.translatable("commands.thechesspeadoor.army.status", n,
                    Component.translatable("gui.thechesspeadoor.army.order." + king.getOrder().name().toLowerCase(java.util.Locale.ROOT)),
                    king.getBase() == null ? "-" : king.getBase().toShortString(),
                    r == null ? Component.literal("-") : Component.translatable(r.phase.key())), false);
            return n;
        }));
        root.then(Commands.literal("spawn").requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS)).executes(ctx -> {
            ServerPlayer p = ctx.getSource().getPlayerOrException();
            WhiteKingEntity king = ArmyManager.spawnTestArmy(p);
            ctx.getSource().sendSuccess(() -> Component.translatable("commands.thechesspeadoor.army.spawned"), true);
            return king == null ? 0 : 1;
        }));
        V8Commands.addArmy(root, buildContext);
        V9Commands.addArmy(root);
        return root;
    }

    /**
     * Builds {@code kind} so that its north-west corner is 2 blocks south-east of {@code feet}; the floor is one block
     * under the feet (the crypt's floor is {@link RealmStructure#CRYPT_DEPTH} lower, its shaft hut at the feet).
     */
    public static BlockPos placeStructure(ServerLevel level, RealmStructures.Kind kind, BlockPos feet) {
        int floor = feet.getY() - 1;
        int entranceTop = floor;
        if (kind.underground) floor -= RealmStructure.CRYPT_DEPTH;
        BlockPos origin = new BlockPos(feet.getX() + 2, floor, feet.getZ() + 2);
        int clearTop = RealmBuilder.height(kind) + 8;
        new RealmBuilder(level, kind, origin, BoundingBox.infinite(), clearTop, entranceTop, level.getRandom().nextLong()).build();
        return origin;
    }
}
