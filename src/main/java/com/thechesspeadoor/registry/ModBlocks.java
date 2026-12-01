package com.thechesspeadoor.registry;

import com.thechesspeadoor.TheChessPeaDoor;
import com.thechesspeadoor.block.ChessStatueBlock;
import com.thechesspeadoor.block.entity.ChessStatueBlockEntity;
import net.fabricmc.fabric.api.object.builder.v1.block.entity.FabricBlockEntityTypeBuilder;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;

import java.util.function.Function;

/**
 * Blocks (v2). The Code side registers the remaining lab blocks here with the ids from ARCHITECTURE.md §11.
 */
public final class ModBlocks {
    public static final Block CHESS_STATUE = register("chess_monster_statue", ChessStatueBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.STONE).strength(30.0F, 1200.0F)
                    .requiresCorrectToolForDrops().sound(SoundType.STONE).noOcclusion());

    public static final BlockEntityType<ChessStatueBlockEntity> CHESS_STATUE_BLOCK_ENTITY = Registry.register(
            BuiltInRegistries.BLOCK_ENTITY_TYPE, TheChessPeaDoor.id("chess_monster_statue"),
            FabricBlockEntityTypeBuilder.create(ChessStatueBlockEntity::new, CHESS_STATUE).build());

    private ModBlocks() {}

    public static Block register(String name, Function<BlockBehaviour.Properties, Block> factory, BlockBehaviour.Properties props) {
        ResourceKey<Block> key = ResourceKey.create(Registries.BLOCK, TheChessPeaDoor.id(name));
        Block block = Registry.register(BuiltInRegistries.BLOCK, key, factory.apply(props.setId(key)));
        ResourceKey<Item> itemKey = ResourceKey.create(Registries.ITEM, TheChessPeaDoor.id(name));
        Registry.register(BuiltInRegistries.ITEM, itemKey,
                new BlockItem(block, new Item.Properties().setId(itemKey).useBlockDescriptionPrefix()));
        return block;
    }

    public static void init() {}
}
