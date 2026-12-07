package com.thechesspeadoor.world;

import com.thechesspeadoor.registry.ModBlocks;
import net.fabricmc.fabric.api.registry.CompostingChanceRegistry;
import net.fabricmc.fabric.api.registry.FlammableBlockRegistry;
import net.fabricmc.fabric.api.registry.StrippableBlockRegistry;

/**
 * v4 Chess Oak behaviour registries (ARCHITECTURE.md section 29): axe stripping, fire spread like oak, composting of
 * leaves/saplings. Fuel values come from the vanilla item tags ({@code #logs}, {@code #planks}, {@code #wooden_*},
 * {@code #saplings}...) that the wood set is part of.
 */
public final class ModWoodRegistries {
    private ModWoodRegistries() {}

    public static void init() {
        StrippableBlockRegistry.register(ModBlocks.CHESS_OAK_LOG, ModBlocks.STRIPPED_CHESS_OAK_LOG);
        StrippableBlockRegistry.register(ModBlocks.CHESS_OAK_WOOD, ModBlocks.STRIPPED_CHESS_OAK_WOOD);

        FlammableBlockRegistry fire = FlammableBlockRegistry.getDefaultInstance();
        fire.add(ModBlocks.CHESS_OAK_LOG, 5, 5);
        fire.add(ModBlocks.CHESS_OAK_WOOD, 5, 5);
        fire.add(ModBlocks.STRIPPED_CHESS_OAK_LOG, 5, 5);
        fire.add(ModBlocks.STRIPPED_CHESS_OAK_WOOD, 5, 5);
        fire.add(ModBlocks.CHESS_OAK_PLANKS, 5, 20);
        fire.add(ModBlocks.CHESS_OAK_STAIRS, 5, 20);
        fire.add(ModBlocks.CHESS_OAK_SLAB, 5, 20);
        fire.add(ModBlocks.CHESS_OAK_FENCE, 5, 20);
        fire.add(ModBlocks.CHESS_OAK_FENCE_GATE, 5, 20);
        fire.add(ModBlocks.CHESS_OAK_LEAVES, 30, 60);

        CompostingChanceRegistry.INSTANCE.add(ModBlocks.CHESS_OAK_LEAVES, 0.3F);
        CompostingChanceRegistry.INSTANCE.add(ModBlocks.CHESS_OAK_SAPLING, 0.3F);

        // v5 realm woods (same values as oak)
        for (com.thechesspeadoor.registry.ModWoodSet set : ModBlocks.WOOD_SETS) {
            StrippableBlockRegistry.register(set.log, set.strippedLog);
            StrippableBlockRegistry.register(set.wood, set.strippedWood);
            for (net.minecraft.world.level.block.Block b : set.logs()) fire.add(b, 5, 5);
            for (net.minecraft.world.level.block.Block b : set.plankBlocks()) fire.add(b, 5, 20);
            fire.add(set.leaves, 30, 60);
            CompostingChanceRegistry.INSTANCE.add(set.leaves, 0.3F);
            CompostingChanceRegistry.INSTANCE.add(set.sapling, 0.3F);
        }
        CompostingChanceRegistry.INSTANCE.add(ModBlocks.EBONY_MOSS, 0.65F);
    }
}
