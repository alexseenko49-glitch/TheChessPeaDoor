package com.thechesspeadoor.entity.army;

import com.thechesspeadoor.entity.piece.PieceAction;
import com.thechesspeadoor.registry.ModBlocks;
import com.thechesspeadoor.registry.ModSounds;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.AABB;

/**
 * v9 §61 «Расширить замок»: builds the outer wall ring (ivory bricks, 4 high + merlons, a 3-wide gate in the middle of
 * every side) along the extended castle box, one column every 10 ticks, the nearest army piece hammering (BUILD).
 */
public final class CastleWall {
    private CastleWall() {}

    public static final int HEIGHT = 4;

    public static void init() {
        ServerTickEvents.END_SERVER_TICK.register(CastleWall::tick);
    }

    /** Wall columns along the box border (clockwise), gates left out. */
    static List<int[]> columns(BoundingBox b) {
        List<int[]> out = new ArrayList<>();
        int cx = (b.minX() + b.maxX()) / 2, cz = (b.minZ() + b.maxZ()) / 2;
        for (int x = b.minX(); x <= b.maxX(); x++) out.add(new int[]{x, b.minZ()});
        for (int z = b.minZ() + 1; z <= b.maxZ(); z++) out.add(new int[]{b.maxX(), z});
        for (int x = b.maxX() - 1; x >= b.minX(); x--) out.add(new int[]{x, b.maxZ()});
        for (int z = b.maxZ() - 1; z > b.minZ(); z--) out.add(new int[]{b.minX(), z});
        out.removeIf(c -> (c[1] == b.minZ() || c[1] == b.maxZ()) && Math.abs(c[0] - cx) <= 1
                || (c[0] == b.minX() || c[0] == b.maxX()) && Math.abs(c[1] - cz) <= 1);
        return out;
    }

    private static void tick(MinecraftServer server) {
        if (server.getTickCount() % 10 != 0) return;
        ArmyData data = ArmyData.get(server);
        for (Map.Entry<UUID, BaseBuild> e : data.builds().entrySet()) {
            BaseBuild b = e.getValue();
            if (b.wallBox == null) continue;
            ServerLevel level = server.getLevel(b.dimension);
            if (level == null) continue;
            List<int[]> cols = columns(b.wallBox);
            if (b.wallProgress >= cols.size()) {
                b.wallBox = null;
                b.wallProgress = 0;
                data.setDirty();
                ServerPlayer p = server.getPlayerList().getPlayer(e.getKey());
                if (p != null) p.displayClientMessage(Component.translatable("gui.thechesspeadoor.base.msg.extend_done").withStyle(ChatFormatting.GOLD), false);
                continue;
            }
            int[] c = cols.get(b.wallProgress);
            if (level.getChunkSource().getChunkNow(c[0] >> 4, c[1] >> 4) == null) continue;
            buildColumn(level, e.getKey(), c[0], c[1], b.wallProgress);
            b.wallProgress++;
            data.setDirty();
        }
    }

    private static void buildColumn(ServerLevel level, UUID owner, int x, int z, int index) {
        int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
        BlockState bricks = ModBlocks.IVORY_BRICKS.defaultBlockState();
        int top = HEIGHT + (index % 2 == 0 ? 1 : 0);
        for (int dy = 0; dy < top; dy++) {
            BlockPos p = new BlockPos(x, y + dy, z);
            BlockState old = level.getBlockState(p);
            if (!old.canBeReplaced() && !old.is(net.minecraft.tags.BlockTags.LEAVES)) continue;
            level.setBlock(p, bricks, Block.UPDATE_ALL);
        }
        level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, bricks), x + 0.5, y + 1.5, z + 0.5, 8, 0.3, 1.0, 0.3, 0.05);
        WhitePieceEntity builder = level.getEntitiesOfClass(WhitePieceEntity.class, new AABB(x, y, z, x + 1, y + 1, z + 1).inflate(48),
                        w -> w.isAlive() && owner.equals(w.ownerUUID()))
                .stream().min(java.util.Comparator.comparingDouble(w -> w.distanceToSqr(x, y, z))).orElse(null);
        if (builder != null) {
            builder.holdAction(PieceAction.BUILD, 10);
            builder.getLookControl().setLookAt(x + 0.5, y + 1.0, z + 0.5);
            if (index % 4 == 0) level.playSound(null, x, y, z, ModSounds.ARMY_BUILD, SoundSource.NEUTRAL, 0.8F, 1.0F);
        }
    }
}
