package com.thechesspeadoor.entity.army;

import com.thechesspeadoor.entity.army.BaseBuilder.Placement;
import com.thechesspeadoor.entity.piece.PieceAction;
import com.thechesspeadoor.registry.ModBlocks;
import com.thechesspeadoor.registry.ModEntities;
import com.thechesspeadoor.world.ChessRealm;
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
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.FarmBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * v9 §60 L5 city: a level-5 piece lets the king order a whole city next to the base. The plan is deterministic
 * (centre + upgrade list), built a few steps per tick while the chunks are loaded; {@link ArmyData.City#progress()}
 * counts finished steps. Upgrades append their steps to the end of the plan. Also runs the L5 automatic raids.
 */
public final class CityBuilder {
    private CityBuilder() {}

    public record Info(int state, int progress, int[] upgrades, String note) {}

    public static final int UP_HOUSES = 0, UP_FORGE = 1, UP_FARMS = 2, UP_GUARDS = 3;
    private static final int[] MAX = {2, 1, 2, 2};
    private static final int CLEAR_RADIUS = 18;
    private static final int STEPS_PER_TICK = 6;
    private static final long AUTO_RAID_COOLDOWN = 24000L;

    /** 0 block, 1 clear column, 2 citizen, 3 guard. */
    private record Step(int kind, BlockPos pos, @Nullable BlockState state, @Nullable BlockPos pos2, @Nullable BlockState state2) {
        static Step block(BlockPos p, BlockState s) { return new Step(0, p, s, null, null); }
    }

    private record CachedPlan(BlockPos center, int upgrades, List<Step> steps) {}
    private static final Map<UUID, CachedPlan> PLANS = new HashMap<>();

    public static void init() {
        ServerTickEvents.END_SERVER_TICK.register(CityBuilder::tick);
        net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents.SERVER_STOPPED.register(s -> PLANS.clear());
    }

    // ------------------------------------------------------------------ queries

    @Nullable
    public static BlockPos cityCenter(ServerLevel level, UUID owner) {
        ArmyData.City c = ArmyData.get(level.getServer()).city(owner);
        return c == null || c.dimension() != level.dimension() ? null : c.center();
    }

    /** Where a prisoner of {@code owner} goes: the city jail while no raid is running, otherwise the owner's king. */
    @Nullable
    public static BlockPos prisonerDestination(ServerLevel level, UUID owner) {
        WhiteKingEntity king = ArmyManager.kingOf(level, owner);
        ArmyData.City c = ArmyData.get(level.getServer()).city(owner);
        boolean jailReady = c != null && c.dimension() == level.dimension() && c.progress() >= plan(owner, c).size();
        if (jailReady && (king == null || king.getRaid() == null)) return jailInside(c.center());
        return king == null ? null : king.blockPosition();
    }

    public static Info info(ServerLevel level, WhiteKingEntity king) {
        UUID owner = king.ownerUUID();
        ArmyData.City c = owner == null ? null : ArmyData.get(level.getServer()).city(owner);
        if (c == null) return new Info(0, 0, new int[4], "");
        int total = Math.max(1, plan(owner, c).size());
        int[] ups = new int[4];
        for (int u : c.upgrades()) if (u >= 0 && u < 4) ups[u]++;
        boolean done = c.progress() >= total;
        return new Info(done ? 2 : 1, Math.min(100, c.progress() * 100 / total), ups, "");
    }

    private static int bestIntellect(ServerLevel level, WhiteKingEntity king) {
        int best = 0;
        for (WhitePieceEntity p : ArmyManager.members(level, king)) best = Math.max(best, p.getIntellect());
        return best;
    }

    // ------------------------------------------------------------------ orders

    public static String order(ServerPlayer player, WhiteKingEntity king) {
        ServerLevel level = (ServerLevel) king.level();
        UUID owner = king.ownerUUID();
        if (owner == null) return "gui.thechesspeadoor.city.msg.need_l5";
        ArmyData data = ArmyData.get(level.getServer());
        if (data.city(owner) != null) return "gui.thechesspeadoor.city.msg.already";
        if (bestIntellect(level, king) < 5) return "gui.thechesspeadoor.city.msg.need_l5";
        BlockPos at = king.getBase() != null ? king.getBase().offset(56, 0, 0) : king.blockPosition();
        int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, at.getX(), at.getZ()) - 1;
        if (!level.isLoaded(at)) y = at.getY() - 1;
        BlockPos center = new BlockPos(at.getX(), Math.max(level.getMinY() + 4, y), at.getZ());
        data.setCity(owner, new ArmyData.City(level.dimension(), center, List.of(), 0));
        PLANS.remove(owner);
        level.playSound(null, king.blockPosition(), SoundEvents.ANVIL_USE, SoundSource.NEUTRAL, 0.8F, 1.2F);
        return "gui.thechesspeadoor.city.msg.started";
    }

    public static String upgrade(ServerPlayer player, WhiteKingEntity king, int which) {
        ServerLevel level = (ServerLevel) king.level();
        UUID owner = king.ownerUUID();
        ArmyData data = ArmyData.get(level.getServer());
        ArmyData.City c = owner == null ? null : data.city(owner);
        if (c == null) return "gui.thechesspeadoor.city.msg.no_city";
        if (c.progress() < plan(owner, c).size()) return "gui.thechesspeadoor.city.msg.busy";
        if (which < 0 || which >= 4) return "gui.thechesspeadoor.city.msg.max";
        long have = c.upgrades().stream().filter(u -> u == which).count();
        if (have >= MAX[which]) return "gui.thechesspeadoor.city.msg.max";
        if (!player.getAbilities().instabuild) {
            if (Intellect.count(player, Items.EMERALD) < 16 || Intellect.count(player, Items.IRON_INGOT) < 32) {
                return "gui.thechesspeadoor.city.msg.cost";
            }
            take(player, Items.EMERALD, 16);
            take(player, Items.IRON_INGOT, 32);
        }
        List<Integer> ups = new ArrayList<>(c.upgrades());
        ups.add(which);
        data.setCity(owner, new ArmyData.City(c.dimension(), c.center(), List.copyOf(ups), c.progress()));
        PLANS.remove(owner);
        return "gui.thechesspeadoor.city.msg.upgraded";
    }

    private static void take(ServerPlayer player, net.minecraft.world.item.Item item, int n) {
        var inv = player.getInventory();
        for (int i = 0; i < inv.getContainerSize() && n > 0; i++) {
            ItemStack s = inv.getItem(i);
            if (!s.is(item)) continue;
            int t = Math.min(n, s.getCount());
            s.shrink(t);
            n -= t;
        }
    }

    // ------------------------------------------------------------------ tick

    private static void tick(MinecraftServer server) {
        ArmyData data = ArmyData.get(server);
        if (!data.cities().isEmpty()) {
            for (Map.Entry<UUID, ArmyData.City> e : List.copyOf(data.cities().entrySet())) build(server, data, e.getKey(), e.getValue());
        }
        if (server.getTickCount() % 600 == 0) autoRaids(server, data);
    }

    private static void build(MinecraftServer server, ArmyData data, UUID owner, ArmyData.City c) {
        List<Step> steps = plan(owner, c);
        if (c.progress() >= steps.size()) return;
        ServerLevel level = server.getLevel(c.dimension());
        if (level == null) return;
        int progress = c.progress();
        for (int n = 0; n < STEPS_PER_TICK && progress < steps.size(); n++) {
            Step s = steps.get(progress);
            if (!level.isLoaded(s.pos())) break;
            run(level, c.center(), s);
            progress++;
        }
        if (progress == c.progress()) return;
        data.setCity(owner, new ArmyData.City(c.dimension(), c.center(), c.upgrades(), progress));
        if (server.getTickCount() % 20 == 0) {
            for (WhitePieceEntity p : level.getEntitiesOfClass(WhitePieceEntity.class, new net.minecraft.world.phys.AABB(c.center()).inflate(40),
                    p -> p.isTame() && owner.equals(p.ownerUUID()) && p.getIntellect() >= 5 && !p.isPieceSleeping())) {
                p.setAction(PieceAction.BUILD);
            }
        }
        if (progress >= steps.size()) {
            ServerPlayer player = server.getPlayerList().getPlayer(owner);
            if (player != null) player.displayClientMessage(Component.translatable("gui.thechesspeadoor.city.msg.done").withStyle(ChatFormatting.GOLD), false);
            level.playSound(null, c.center(), SoundEvents.PLAYER_LEVELUP, SoundSource.NEUTRAL, 1.0F, 1.0F);
        }
    }

    private static void run(ServerLevel level, BlockPos center, Step s) {
        switch (s.kind()) {
            case 0 -> {
                if (s.state() == null) return;
                BaseBuilder.place(level, new Placement(s.pos(), s.state(), s.pos2(), s.state2(), false));
            }
            case 1 -> clearColumn(level, center, s.pos());
            case 2 -> {
                var mob = spawn(level, ModEntities.CHESS_CITIZEN, s.pos());
                if (mob != null) {
                    mob.setHome(s.pos());
                    mob.setTrade(level.random.nextInt(com.thechesspeadoor.entity.city.ChessCitizenEntity.TRADES));
                }
            }
            case 3 -> {
                var mob = spawn(level, ModEntities.ROOK_GUARD, s.pos());
                if (mob != null) mob.setPost(s.pos());
            }
            default -> {}
        }
    }

    @Nullable
    private static <T extends Mob> T spawn(ServerLevel level, net.minecraft.world.entity.EntityType<T> type, BlockPos pos) {
        T mob = type.create(level, EntitySpawnReason.EVENT);
        if (mob == null) return null;
        mob.snapTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, level.random.nextFloat() * 360.0F, 0.0F);
        mob.setPersistenceRequired();
        level.addFreshEntity(mob);
        return mob;
    }

    private static void clearColumn(ServerLevel level, BlockPos center, BlockPos p) {
        int dx = p.getX() - center.getX(), dz = p.getZ() - center.getZ();
        boolean street = Math.abs(dx) <= 1 || Math.abs(dz) <= 1;
        for (int dy = 1; dy <= 10; dy++) {
            BlockPos q = p.above(dy);
            BlockState st = level.getBlockState(q);
            if (st.isAir() || level.getBlockEntity(q) != null || st.is(net.minecraft.tags.BlockTags.WITHER_IMMUNE)) continue;
            level.setBlock(q, Blocks.AIR.defaultBlockState(), net.minecraft.world.level.block.Block.UPDATE_CLIENTS);
        }
        for (int dy = -1; dy >= -3; dy--) {
            BlockPos q = p.above(dy);
            BlockState st = level.getBlockState(q);
            if (st.isAir() || st.canBeReplaced() || !st.getFluidState().isEmpty()) level.setBlock(q, Blocks.DIRT.defaultBlockState(), net.minecraft.world.level.block.Block.UPDATE_ALL);
        }
        if (level.getBlockEntity(p) == null) {
            BlockState ground = street ? ModBlocks.CHESS_TILES.defaultBlockState()
                    : level.dimension() == ChessRealm.REALM ? ModBlocks.IVORY_GRASS_BLOCK.defaultBlockState() : Blocks.GRASS_BLOCK.defaultBlockState();
            level.setBlock(p, ground, net.minecraft.world.level.block.Block.UPDATE_ALL);
        }
    }

    // ------------------------------------------------------------------ plan

    private static List<Step> plan(UUID owner, ArmyData.City c) {
        CachedPlan cp = PLANS.get(owner);
        if (cp != null && cp.center().equals(c.center()) && cp.upgrades() == c.upgrades().size()) return cp.steps();
        List<Step> steps = makePlan(c.center(), c.upgrades());
        PLANS.put(owner, new CachedPlan(c.center(), c.upgrades().size(), steps));
        return steps;
    }

    private static BlockPos jailInside(BlockPos c) { return c.offset(14, 1, 14); }

    static List<Step> makePlan(BlockPos c, List<Integer> upgrades) {
        List<Step> out = new ArrayList<>();
        // 1. clear the area, spiral-ish order (rows)
        for (int dz = -CLEAR_RADIUS; dz <= CLEAR_RADIUS; dz++) {
            for (int dx = -CLEAR_RADIUS; dx <= CLEAR_RADIUS; dx++) out.add(new Step(1, c.offset(dx, 0, dz), null, null, null));
        }
        // 2. four houses around the crossing
        house(out, c.offset(3, 0, 3), Direction.NORTH);
        house(out, c.offset(-7, 0, 3), Direction.NORTH);
        house(out, c.offset(3, 0, -7), Direction.SOUTH);
        house(out, c.offset(-7, 0, -7), Direction.SOUTH);
        // 3. smithy
        smithy(out, c.offset(-7, 0, 10));
        // 4. farm
        farm(out, c.offset(3, 0, 10));
        // 5. guard towers
        tower(out, c.offset(-7, 0, -17));
        tower(out, c.offset(-13, 0, -17));
        // 6. jail
        jail(out, c.offset(13, 0, 13));
        // upgrades in purchase order
        int houses = 0, farms = 0, guards = 0;
        for (int u : upgrades) {
            switch (u) {
                case UP_HOUSES -> {
                    if (houses++ == 0) {
                        house(out, c.offset(9, 0, 3), Direction.NORTH);
                        house(out, c.offset(-13, 0, 3), Direction.NORTH);
                    } else {
                        house(out, c.offset(9, 0, -7), Direction.SOUTH);
                        house(out, c.offset(-13, 0, -7), Direction.SOUTH);
                    }
                }
                case UP_FORGE -> forge(out, c.offset(-7, 0, 10));
                case UP_FARMS -> farm(out, farms++ == 0 ? c.offset(3, 0, -18) : c.offset(-17, 0, 10));
                case UP_GUARDS -> {
                    if (guards++ == 0) {
                        tower(out, c.offset(13, 0, -17));
                        tower(out, c.offset(15, 0, 3));
                    } else {
                        tower(out, c.offset(-17, 0, -1));
                        tower(out, c.offset(15, 0, -1));
                    }
                }
                default -> {}
            }
        }
        return out;
    }

    private static void house(List<Step> out, BlockPos o, Direction facing) {
        for (Placement p : BaseBuilder.housePlan(o, facing, true)) out.add(new Step(0, p.pos(), p.state(), p.pos2(), p.state2()));
        out.add(new Step(2, o.offset(2, 1, 2), null, null, null));
    }

    private static void smithy(List<Step> out, BlockPos o) {
        BlockState floor = Blocks.STONE_BRICKS.defaultBlockState();
        BlockState post = Blocks.OAK_LOG.defaultBlockState();
        BlockState roof = ModBlocks.CHESS_OAK_PLANKS.defaultBlockState();
        for (int x = 0; x <= 4; x++) for (int z = 0; z <= 4; z++) out.add(Step.block(o.offset(x, 0, z), floor));
        for (int y = 1; y <= 3; y++) for (int[] k : new int[][]{{0, 0}, {4, 0}, {0, 4}, {4, 4}}) out.add(Step.block(o.offset(k[0], y, k[1]), post));
        for (int x = 0; x <= 4; x++) for (int z = 0; z <= 4; z++) out.add(Step.block(o.offset(x, 4, z), roof));
        out.add(Step.block(o.offset(1, 1, 3), Blocks.ANVIL.defaultBlockState()));
        out.add(Step.block(o.offset(2, 1, 3), Blocks.FURNACE.defaultBlockState()));
        out.add(Step.block(o.offset(3, 1, 3), Blocks.CRAFTING_TABLE.defaultBlockState()));
        out.add(Step.block(o.offset(3, 1, 1), Blocks.CHEST.defaultBlockState()));
        out.add(new Step(2, o.offset(2, 1, 1), null, null, null));
    }

    private static void forge(List<Step> out, BlockPos o) {
        out.add(Step.block(o.offset(2, 1, 3), Blocks.BLAST_FURNACE.defaultBlockState()));
        out.add(Step.block(o.offset(1, 1, 1), Blocks.SMITHING_TABLE.defaultBlockState()));
        out.add(Step.block(o.offset(1, 1, 2), Blocks.GRINDSTONE.defaultBlockState()));
        out.add(Step.block(o.offset(3, 1, 2), Blocks.LAVA_CAULDRON.defaultBlockState()));
    }

    private static void farm(List<Step> out, BlockPos o) {
        BlockState farmland = Blocks.FARMLAND.defaultBlockState().setValue(FarmBlock.MOISTURE, FarmBlock.MAX_MOISTURE);
        for (int x = 0; x <= 8; x++) for (int z = 0; z <= 8; z++) {
            BlockPos p = o.offset(x, 0, z);
            boolean border = x == 0 || x == 8 || z == 0 || z == 8;
            if (border) {
                out.add(Step.block(p, Blocks.OAK_LOG.defaultBlockState()));
            } else if (x == 4 && z == 4) {
                out.add(Step.block(p, Blocks.WATER.defaultBlockState()));
            } else {
                out.add(Step.block(p, farmland));
                out.add(Step.block(p.above(), Blocks.WHEAT.defaultBlockState().setValue(CropBlock.AGE, (x * 3 + z) % 8)));
            }
        }
        out.add(Step.block(o.offset(4, 1, 4), Blocks.LILY_PAD.defaultBlockState()));
    }

    private static void tower(List<Step> out, BlockPos o) {
        BlockState wall = Blocks.COBBLESTONE.defaultBlockState();
        for (int y = 0; y <= 4; y++) for (int x = 0; x <= 2; x++) for (int z = 0; z <= 2; z++) {
            if (y > 0 && x == 1 && z == 1) continue;
            out.add(Step.block(o.offset(x, y, z), wall));
        }
        out.add(Step.block(o.offset(1, 4, 1), Blocks.LANTERN.defaultBlockState()));
        out.add(new Step(3, o.offset(1, 1, -1), null, null, null));
    }

    private static void jail(List<Step> out, BlockPos o) {
        BlockState floor = Blocks.STONE_BRICKS.defaultBlockState();
        BlockState bars = Blocks.IRON_BARS.defaultBlockState();
        for (int x = 0; x <= 2; x++) for (int z = 0; z <= 2; z++) {
            out.add(Step.block(o.offset(x, 0, z), floor));
            out.add(Step.block(o.offset(x, 4, z), floor));
        }
        for (int y = 1; y <= 3; y++) for (int x = 0; x <= 2; x++) for (int z = 0; z <= 2; z++) {
            boolean edge = x != 1 || z != 1;
            boolean gate = x == 0 && z == 1 && y <= 2; // open entrance on the west side: prisoners walk in
            if (edge && !gate) out.add(Step.block(o.offset(x, y, z), bars));
        }
    }

    // ------------------------------------------------------------------ automatic raids (L5)

    private static void autoRaids(MinecraftServer server, ArmyData data) {
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            ServerLevel level = (ServerLevel) player.level();
            WhiteKingEntity king = ArmyManager.kingOf(level, player.getUUID());
            if (king == null || king.getRaid() != null || king.getOrder() != ArmyOrder.GUARD) continue;
            long now = level.getGameTime();
            if (now - data.lastAutoRaid(player.getUUID()) < AUTO_RAID_COOLDOWN) continue;
            if (bestIntellect(level, king) < 5) continue;
            boolean realm = level.dimension() == ChessRealm.REALM;
            int target = realm && !Negotiation.atPeace(level, player.getUUID()) ? 0 : 1;
            String result = ArmyManager.command(player, king, ArmyOrder.RAID.ordinal(), target);
            if ("gui.thechesspeadoor.army.msg.raid".equals(result)) {
                data.setLastAutoRaid(player.getUUID(), now);
                player.displayClientMessage(Component.translatable("gui.thechesspeadoor.city.msg.auto_raid").withStyle(ChatFormatting.GOLD), false);
            } else {
                data.setLastAutoRaid(player.getUUID(), now - AUTO_RAID_COOLDOWN + 6000L); // try again in 5 min
            }
        }
    }
}
