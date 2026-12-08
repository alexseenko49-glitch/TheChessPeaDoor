package com.thechesspeadoor.command;

import com.mojang.brigadier.builder.LiteralArgumentBuilder;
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
