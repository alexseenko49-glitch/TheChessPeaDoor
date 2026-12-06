package com.thechesspeadoor.registry;

import com.thechesspeadoor.TheChessPeaDoor;
import com.thechesspeadoor.block.ChessStatueBlock;
import com.thechesspeadoor.block.GeneratorCoreBlock;
import com.thechesspeadoor.block.GeneratorHatchBlock;
import com.thechesspeadoor.block.GeneratorSwitchBlock;
import com.thechesspeadoor.block.LabConsoleBlock;
import com.thechesspeadoor.block.LabKeypadBlock;
import com.thechesspeadoor.block.LabLampBlock;
import com.thechesspeadoor.block.entity.ChessStatueBlockEntity;
import com.thechesspeadoor.block.entity.LabKeypadBlockEntity;
import net.fabricmc.fabric.api.object.builder.v1.block.entity.FabricBlockEntityTypeBuilder;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.TransparentBlock;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.properties.NoteBlockInstrument;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;

/**
 * Blocks (v2, ids are CONTRACT - ARCHITECTURE.md section 15). Lab fixtures that protect the puzzles (containment
 * glass, keypad, generator switch) are unbreakable in survival; walls and generator casing need a diamond pickaxe.
 */
public final class ModBlocks {
    /** Every block with its block item, in creative-tab order. */
    public static final List<Block> ALL = new ArrayList<>();

    public static final Block CHESS_STATUE = register("chess_monster_statue", ChessStatueBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.STONE).strength(30.0F, 1200.0F)
                    .requiresCorrectToolForDrops().sound(SoundType.STONE).noOcclusion().pushReaction(PushReaction.BLOCK));

    public static final BlockEntityType<ChessStatueBlockEntity> CHESS_STATUE_BLOCK_ENTITY = Registry.register(
            BuiltInRegistries.BLOCK_ENTITY_TYPE, TheChessPeaDoor.id("chess_monster_statue"),
            FabricBlockEntityTypeBuilder.create(ChessStatueBlockEntity::new, CHESS_STATUE).build());

    public static final Block LAB_WALL = register("lab_wall", Block::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.QUARTZ).instrument(NoteBlockInstrument.BASEDRUM)
                    .strength(50.0F, 1200.0F).requiresCorrectToolForDrops().sound(SoundType.STONE));

    public static final Block LAB_FLOOR = register("lab_floor", Block::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.TERRACOTTA_WHITE).instrument(NoteBlockInstrument.BASEDRUM)
                    .strength(50.0F, 1200.0F).requiresCorrectToolForDrops().sound(SoundType.STONE));

    public static final Block LAB_LAMP = register("lab_lamp", LabLampBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.SNOW).strength(1.5F).sound(SoundType.GLASS).randomTicks()
                    .lightLevel(s -> s.getValue(LabLampBlock.LIT) ? 14 : 0));

    public static final Block LAB_CONSOLE = register("lab_console", LabConsoleBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_GRAY).strength(3.5F, 6.0F).requiresCorrectToolForDrops()
                    .sound(SoundType.METAL).noOcclusion().lightLevel(s -> 4));

    public static final Block LAB_GLASS = register("lab_glass", TransparentBlock::new,
            glass().strength(-1.0F, 3600000.0F).noLootTable());

    public static final Block CRACKED_LAB_GLASS = register("cracked_lab_glass", TransparentBlock::new,
            glass().strength(0.6F, 2.0F));

    public static final Block LAB_KEYPAD = register("lab_keypad", LabKeypadBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.METAL).strength(-1.0F, 3600000.0F).noLootTable()
                    .sound(SoundType.METAL).noOcclusion().noCollision().pushReaction(PushReaction.BLOCK).lightLevel(s -> 3));

    public static final BlockEntityType<LabKeypadBlockEntity> LAB_KEYPAD_BLOCK_ENTITY = Registry.register(
            BuiltInRegistries.BLOCK_ENTITY_TYPE, TheChessPeaDoor.id("lab_keypad"),
            FabricBlockEntityTypeBuilder.create(LabKeypadBlockEntity::new, LAB_KEYPAD).build());

    public static final Block GENERATOR_CASING = register("generator_casing", Block::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_BLACK).instrument(NoteBlockInstrument.IRON_XYLOPHONE)
                    .strength(50.0F, 1200.0F).requiresCorrectToolForDrops().sound(SoundType.NETHERITE_BLOCK));

    public static final Block GENERATOR_CORE = register("generator_core", GeneratorCoreBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_LIGHT_BLUE).strength(50.0F, 1200.0F)
                    .requiresCorrectToolForDrops().sound(SoundType.METAL)
                    .lightLevel(s -> s.getValue(GeneratorCoreBlock.ACTIVE) ? 15 : 2)
                    .emissiveRendering((s, l, p) -> s.getValue(GeneratorCoreBlock.ACTIVE)));

    public static final Block GENERATOR_HATCH = register("generator_hatch", GeneratorHatchBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.METAL).strength(5.0F, 6.0F).requiresCorrectToolForDrops()
                    .sound(SoundType.METAL).noOcclusion().isValidSpawn((s, l, p, t) -> false));

    public static final Block GENERATOR_SWITCH = register("generator_switch", GeneratorSwitchBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.METAL).strength(-1.0F, 3600000.0F).noLootTable()
                    .sound(SoundType.METAL).noOcclusion().pushReaction(PushReaction.BLOCK));

    // ---------------------------------------------------------------- v3 Chess Infection (ARCHITECTURE.md section 24)

    /** Glue placement sound = {@code glue.place}, the rest is honey. */
    public static final SoundType GLUE_SOUND = new SoundType(1.0F, 1.0F, net.minecraft.sounds.SoundEvents.HONEY_BLOCK_BREAK,
            net.minecraft.sounds.SoundEvents.HONEY_BLOCK_STEP, ModSounds.GLUE_PLACE, net.minecraft.sounds.SoundEvents.HONEY_BLOCK_HIT,
            net.minecraft.sounds.SoundEvents.HONEY_BLOCK_FALL);

    public static final Block INFECTED_GROUND = register("infected_ground", com.thechesspeadoor.block.InfectedBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_PURPLE).strength(0.8F).sound(SoundType.ROOTED_DIRT));

    public static final Block INFECTED_STONE = register("infected_stone", com.thechesspeadoor.block.InfectedBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_BLACK).instrument(NoteBlockInstrument.BASEDRUM)
                    .strength(1.8F, 6.0F).requiresCorrectToolForDrops().sound(SoundType.DEEPSLATE));

    public static final Block CHESS_CRYSTAL = register("chess_crystal", com.thechesspeadoor.block.ChessCrystalBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_PURPLE).strength(3.0F, 6.0F).requiresCorrectToolForDrops()
                    .sound(SoundType.AMETHYST).noOcclusion().lightLevel(s -> 7)
                    .isValidSpawn((s, l, p, t) -> false).isRedstoneConductor((s, l, p) -> false)
                    .isSuffocating((s, l, p) -> false).isViewBlocking((s, l, p) -> false));

    public static final Block CHESS_CRYSTAL_CORE = register("chess_crystal_core", com.thechesspeadoor.block.ChessCrystalCoreBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_MAGENTA).strength(25.0F, 1200.0F).requiresCorrectToolForDrops()
                    .sound(SoundType.AMETHYST).lightLevel(s -> 15).emissiveRendering((s, l, p) -> true)
                    .pushReaction(PushReaction.BLOCK));

    public static final BlockEntityType<com.thechesspeadoor.block.entity.ChessCrystalCoreBlockEntity> CHESS_CRYSTAL_CORE_BLOCK_ENTITY =
            Registry.register(BuiltInRegistries.BLOCK_ENTITY_TYPE, TheChessPeaDoor.id("chess_crystal_core"),
                    FabricBlockEntityTypeBuilder.create(com.thechesspeadoor.block.entity.ChessCrystalCoreBlockEntity::new,
                            CHESS_CRYSTAL_CORE).build());

    /** Sticky glue: slows and the infection never crosses it. */
    public static final Block CHESS_GLUE = register("chess_glue", Block::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_YELLOW).strength(1.0F, 3.0F).speedFactor(0.4F)
                    .jumpFactor(0.5F).sound(GLUE_SOUND));

    private ModBlocks() {}

    private static BlockBehaviour.Properties glass() {
        return BlockBehaviour.Properties.of().instrument(NoteBlockInstrument.HAT).sound(SoundType.GLASS).noOcclusion()
                .isValidSpawn((s, l, p, t) -> false).isRedstoneConductor((s, l, p) -> false)
                .isSuffocating((s, l, p) -> false).isViewBlocking((s, l, p) -> false);
    }

    public static Block register(String name, Function<BlockBehaviour.Properties, Block> factory, BlockBehaviour.Properties props) {
        ResourceKey<Block> key = ResourceKey.create(Registries.BLOCK, TheChessPeaDoor.id(name));
        Block block = Registry.register(BuiltInRegistries.BLOCK, key, factory.apply(props.setId(key)));
        ResourceKey<Item> itemKey = ResourceKey.create(Registries.ITEM, TheChessPeaDoor.id(name));
        Registry.register(BuiltInRegistries.ITEM, itemKey,
                new BlockItem(block, new Item.Properties().setId(itemKey).useBlockDescriptionPrefix()));
        ALL.add(block);
        return block;
    }

    public static void init() {}
}
