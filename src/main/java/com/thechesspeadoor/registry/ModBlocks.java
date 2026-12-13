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

    // ---------------------------------------------------------------- v4 Chess Realm surface (ARCHITECTURE.md section 28)

    public static final Block CHESS_GRASS_BLOCK = register("chess_grass_block", Block::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_PURPLE).strength(0.6F).sound(SoundType.GRASS));

    public static final Block CHESS_DIRT = register("chess_dirt", Block::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_BLACK).strength(0.5F).sound(SoundType.ROOTED_DIRT));

    public static final Block CHESS_STONE = register("chess_stone", Block::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_GRAY).instrument(NoteBlockInstrument.BASEDRUM)
                    .strength(1.5F, 6.0F).requiresCorrectToolForDrops().sound(SoundType.STONE));

    public static final Block CHESS_TILES = register("chess_tiles", Block::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.QUARTZ).instrument(NoteBlockInstrument.BASEDRUM)
                    .strength(2.0F, 6.0F).requiresCorrectToolForDrops().sound(SoundType.POLISHED_DEEPSLATE));

    /** The oak-log ring portal to/from the realm (no item; created by pouring water into the ring). */
    public static final Block CHESS_PORTAL = registerNoItem("chess_portal", com.thechesspeadoor.block.ChessPortalBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_PURPLE).noCollision().strength(-1.0F, 3600000.0F)
                    .noLootTable().sound(SoundType.GLASS).lightLevel(s -> 11).pushReaction(PushReaction.BLOCK)
                    .isValidSpawn((s, l, p, t) -> false));

    // ---------------------------------------------------------------- v4 Chess Oak (ARCHITECTURE.md section 29)

    public static final Block CHESS_OAK_LOG = register("chess_oak_log", net.minecraft.world.level.block.RotatedPillarBlock::new,
            log(MapColor.COLOR_BLACK));
    public static final Block CHESS_OAK_WOOD = register("chess_oak_wood", net.minecraft.world.level.block.RotatedPillarBlock::new,
            log(MapColor.COLOR_BLACK));
    public static final Block STRIPPED_CHESS_OAK_LOG = register("stripped_chess_oak_log", net.minecraft.world.level.block.RotatedPillarBlock::new,
            log(MapColor.QUARTZ));
    public static final Block STRIPPED_CHESS_OAK_WOOD = register("stripped_chess_oak_wood", net.minecraft.world.level.block.RotatedPillarBlock::new,
            log(MapColor.QUARTZ));
    public static final Block CHESS_OAK_PLANKS = register("chess_oak_planks", Block::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.QUARTZ).instrument(NoteBlockInstrument.BASS).strength(2.0F, 3.0F)
                    .sound(SoundType.WOOD).ignitedByLava());
    public static final Block CHESS_OAK_LEAVES = register("chess_oak_leaves",
            p -> new net.minecraft.world.level.block.UntintedParticleLeavesBlock(0.01F,
                    net.minecraft.core.particles.ParticleTypes.PALE_OAK_LEAVES, p),
            net.minecraft.world.level.block.Blocks.leavesProperties(SoundType.GRASS).mapColor(MapColor.COLOR_PURPLE));
    public static final Block CHESS_OAK_SAPLING = register("chess_oak_sapling",
            p -> new net.minecraft.world.level.block.SaplingBlock(com.thechesspeadoor.world.ChessOakGrower.CHESS_OAK, p),
            BlockBehaviour.Properties.of().mapColor(MapColor.PLANT).noCollision().randomTicks().instabreak()
                    .sound(SoundType.GRASS).pushReaction(PushReaction.DESTROY));
    public static final Block CHESS_OAK_STAIRS = register("chess_oak_stairs",
            p -> new net.minecraft.world.level.block.StairBlock(CHESS_OAK_PLANKS.defaultBlockState(), p),
            BlockBehaviour.Properties.ofFullCopy(CHESS_OAK_PLANKS));
    public static final Block CHESS_OAK_SLAB = register("chess_oak_slab", net.minecraft.world.level.block.SlabBlock::new,
            BlockBehaviour.Properties.ofFullCopy(CHESS_OAK_PLANKS));
    public static final Block CHESS_OAK_FENCE = register("chess_oak_fence", net.minecraft.world.level.block.FenceBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.QUARTZ).forceSolidOn().instrument(NoteBlockInstrument.BASS)
                    .strength(2.0F, 3.0F).sound(SoundType.WOOD).ignitedByLava());
    public static final Block CHESS_OAK_FENCE_GATE = register("chess_oak_fence_gate",
            p -> new net.minecraft.world.level.block.FenceGateBlock(net.minecraft.world.level.block.state.properties.WoodType.OAK, p),
            BlockBehaviour.Properties.of().mapColor(MapColor.QUARTZ).forceSolidOn().instrument(NoteBlockInstrument.BASS)
                    .strength(2.0F, 3.0F).ignitedByLava());
    public static final Block CHESS_OAK_DOOR = register("chess_oak_door",
            p -> new net.minecraft.world.level.block.DoorBlock(net.minecraft.world.level.block.state.properties.BlockSetType.OAK, p),
            BlockBehaviour.Properties.of().mapColor(MapColor.QUARTZ).instrument(NoteBlockInstrument.BASS).strength(3.0F)
                    .noOcclusion().ignitedByLava().pushReaction(PushReaction.DESTROY),
            net.minecraft.world.item.DoubleHighBlockItem::new, false);
    public static final Block CHESS_OAK_TRAPDOOR = register("chess_oak_trapdoor",
            p -> new net.minecraft.world.level.block.TrapDoorBlock(net.minecraft.world.level.block.state.properties.BlockSetType.OAK, p),
            BlockBehaviour.Properties.of().mapColor(MapColor.QUARTZ).instrument(NoteBlockInstrument.BASS).strength(3.0F)
                    .noOcclusion().isValidSpawn((s, l, p, t) -> false).ignitedByLava());
    public static final Block CHESS_OAK_BUTTON = register("chess_oak_button",
            p -> new net.minecraft.world.level.block.ButtonBlock(net.minecraft.world.level.block.state.properties.BlockSetType.OAK, 30, p),
            net.minecraft.world.level.block.Blocks.buttonProperties());
    public static final Block CHESS_OAK_PRESSURE_PLATE = register("chess_oak_pressure_plate",
            p -> new net.minecraft.world.level.block.PressurePlateBlock(net.minecraft.world.level.block.state.properties.BlockSetType.OAK, p),
            BlockBehaviour.Properties.of().mapColor(MapColor.QUARTZ).forceSolidOn().instrument(NoteBlockInstrument.BASS)
                    .noCollision().strength(0.5F).ignitedByLava().pushReaction(PushReaction.DESTROY));

    // ---------------------------------------------------------------- v4 Rookite (ARCHITECTURE.md section 30)

    public static final Block ROOKITE_ORE = register("rookite_ore",
            p -> new net.minecraft.world.level.block.DropExperienceBlock(net.minecraft.util.valueproviders.UniformInt.of(4, 8), p),
            BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_GRAY).instrument(NoteBlockInstrument.BASEDRUM)
                    .strength(4.5F, 6.0F).requiresCorrectToolForDrops().sound(SoundType.DEEPSLATE),
            BlockItem::new, true);
    public static final Block ROOKITE_BLOCK = register("rookite_block", Block::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_BLACK).instrument(NoteBlockInstrument.IRON_XYLOPHONE)
                    .strength(50.0F, 1200.0F).requiresCorrectToolForDrops().sound(SoundType.NETHERITE_BLOCK),
            BlockItem::new, true);

    // ---------------------------------------------------------------- v5 chess-stone ores (ARCHITECTURE.md section 35)

    public static final Block CHESS_COAL_ORE = ore("chess_coal_ore", net.minecraft.util.valueproviders.UniformInt.of(0, 2), MapColor.COLOR_GRAY);
    public static final Block CHESS_IRON_ORE = ore("chess_iron_ore", net.minecraft.util.valueproviders.ConstantInt.of(0), MapColor.COLOR_GRAY);
    public static final Block CHESS_COPPER_ORE = ore("chess_copper_ore", net.minecraft.util.valueproviders.ConstantInt.of(0), MapColor.COLOR_GRAY);
    public static final Block CHESS_GOLD_ORE = ore("chess_gold_ore", net.minecraft.util.valueproviders.ConstantInt.of(0), MapColor.COLOR_GRAY);
    /** Like vanilla redstone ore: {@code lit} when touched / clicked, glows 9, random-ticks back off. */
    public static final Block CHESS_REDSTONE_ORE = register("chess_redstone_ore", net.minecraft.world.level.block.RedStoneOreBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_GRAY).instrument(NoteBlockInstrument.BASEDRUM)
                    .requiresCorrectToolForDrops().randomTicks()
                    .lightLevel(st -> st.getValue(net.minecraft.world.level.block.RedStoneOreBlock.LIT) ? 9 : 0)
                    .strength(3.0F, 3.0F).sound(SoundType.STONE));
    public static final Block CHESS_LAPIS_ORE = ore("chess_lapis_ore", net.minecraft.util.valueproviders.UniformInt.of(2, 5), MapColor.COLOR_GRAY);
    public static final Block CHESS_DIAMOND_ORE = ore("chess_diamond_ore", net.minecraft.util.valueproviders.UniformInt.of(3, 7), MapColor.COLOR_GRAY);
    public static final Block CHESS_EMERALD_ORE = ore("chess_emerald_ore", net.minecraft.util.valueproviders.UniformInt.of(3, 7), MapColor.COLOR_GRAY);

    // ---------------------------------------------------------------- v5 realm grounds & woods (ARCHITECTURE.md section 34)

    public static final Block ROOK_STONE = register("rook_stone", Block::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_LIGHT_GRAY).instrument(NoteBlockInstrument.BASEDRUM)
                    .strength(1.5F, 6.0F).requiresCorrectToolForDrops().sound(SoundType.STONE));
    /** Falls like gravel. */
    public static final Block ROOK_GRAVEL = register("rook_gravel",
            p -> new net.minecraft.world.level.block.ColoredFallingBlock(new net.minecraft.util.ColorRGBA(0xFF6B6672), p),
            BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_GRAY).instrument(NoteBlockInstrument.SNARE).strength(0.6F)
                    .sound(SoundType.GRAVEL));
    /** Falls like sand. */
    public static final Block IVORY_SAND = register("ivory_sand",
            p -> new net.minecraft.world.level.block.ColoredFallingBlock(new net.minecraft.util.ColorRGBA(0xFFEDE6D2), p),
            BlockBehaviour.Properties.of().mapColor(MapColor.SAND).instrument(NoteBlockInstrument.SNARE).strength(0.5F)
                    .sound(SoundType.SAND));
    /** Plain block (no {@code snowy} property). */
    public static final Block IVORY_GRASS_BLOCK = register("ivory_grass_block", Block::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.SNOW).strength(0.6F).sound(SoundType.GRASS));
    /** Vanilla mud behaviour (slightly sunken collision, no properties). */
    public static final Block EBONY_MUD = register("ebony_mud", net.minecraft.world.level.block.MudBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_BLACK).strength(0.5F).sound(SoundType.MUD)
                    .isValidSpawn((s, l, p, t) -> true).isRedstoneConductor((s, l, p) -> true)
                    .isViewBlocking((s, l, p) -> true).isSuffocating((s, l, p) -> true));
    /** Plain block (no properties). */
    public static final Block EBONY_MOSS = register("ebony_moss", Block::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_BLACK).strength(0.1F).sound(SoundType.MOSS));

    public static final ModWoodSet IVORY_BIRCH = new ModWoodSet("ivory_birch", MapColor.QUARTZ, MapColor.SAND, MapColor.SNOW,
            net.minecraft.world.level.block.state.properties.WoodType.BIRCH,
            net.minecraft.world.level.block.state.properties.BlockSetType.BIRCH);
    public static final ModWoodSet EBONY_PINE = new ModWoodSet("ebony_pine", MapColor.COLOR_BLACK, MapColor.COLOR_BLACK,
            MapColor.COLOR_GREEN, net.minecraft.world.level.block.state.properties.WoodType.SPRUCE,
            net.minecraft.world.level.block.state.properties.BlockSetType.SPRUCE);
    public static final ModWoodSet EBONY_WILLOW = new ModWoodSet("ebony_willow", MapColor.COLOR_PURPLE, MapColor.TERRACOTTA_PURPLE,
            MapColor.COLOR_PURPLE, net.minecraft.world.level.block.state.properties.WoodType.MANGROVE,
            net.minecraft.world.level.block.state.properties.BlockSetType.MANGROVE);
    public static final java.util.List<ModWoodSet> WOOD_SETS = java.util.List.of(IVORY_BIRCH, EBONY_PINE, EBONY_WILLOW);

    // ---------------------------------------------------------------- v7 (ARCHITECTURE.md sections 42-45)

    public static final Block BLACK_BRICKS = register("black_bricks", Block::new, bricks(MapColor.COLOR_BLACK));
    public static final Block BLACK_BRICK_STAIRS = register("black_brick_stairs",
            p -> new net.minecraft.world.level.block.StairBlock(BLACK_BRICKS.defaultBlockState(), p), BlockBehaviour.Properties.ofFullCopy(BLACK_BRICKS));
    public static final Block BLACK_BRICK_SLAB = register("black_brick_slab", net.minecraft.world.level.block.SlabBlock::new,
            BlockBehaviour.Properties.ofFullCopy(BLACK_BRICKS));
    public static final Block BLACK_BRICK_WALL = register("black_brick_wall", net.minecraft.world.level.block.WallBlock::new,
            BlockBehaviour.Properties.ofFullCopy(BLACK_BRICKS).forceSolidOn());
    public static final Block CRACKED_BLACK_BRICKS = register("cracked_black_bricks", Block::new, bricks(MapColor.COLOR_BLACK));

    public static final Block IVORY_BRICKS = register("ivory_bricks", Block::new, bricks(MapColor.QUARTZ));
    public static final Block IVORY_BRICK_STAIRS = register("ivory_brick_stairs",
            p -> new net.minecraft.world.level.block.StairBlock(IVORY_BRICKS.defaultBlockState(), p), BlockBehaviour.Properties.ofFullCopy(IVORY_BRICKS));
    public static final Block IVORY_BRICK_SLAB = register("ivory_brick_slab", net.minecraft.world.level.block.SlabBlock::new,
            BlockBehaviour.Properties.ofFullCopy(IVORY_BRICKS));
    public static final Block IVORY_BRICK_WALL = register("ivory_brick_wall", net.minecraft.world.level.block.WallBlock::new,
            BlockBehaviour.Properties.ofFullCopy(IVORY_BRICKS).forceSolidOn());

    /** Trian shrine altar: {@code lit} during the Trian (light 13, emissive), else a faint 4. */
    public static final Block TRIAN_ALTAR = register("trian_altar", com.thechesspeadoor.block.TrianAltarBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_LIGHT_GREEN).instrument(NoteBlockInstrument.BASEDRUM)
                    .strength(3.0F, 9.0F).requiresCorrectToolForDrops().sound(SoundType.POLISHED_DEEPSLATE)
                    .lightLevel(s -> s.getValue(com.thechesspeadoor.block.TrianAltarBlock.LIT) ? 13 : 4)
                    .emissiveRendering((s, l, p) -> s.getValue(com.thechesspeadoor.block.TrianAltarBlock.LIT)));
    public static final BlockEntityType<com.thechesspeadoor.block.entity.TrianAltarBlockEntity> TRIAN_ALTAR_BLOCK_ENTITY =
            Registry.register(BuiltInRegistries.BLOCK_ENTITY_TYPE, TheChessPeaDoor.id("trian_altar"),
                    FabricBlockEntityTypeBuilder.create(com.thechesspeadoor.block.entity.TrianAltarBlockEntity::new, TRIAN_ALTAR).build());

    /** Green lantern (like the vanilla lantern: standing / {@code hanging}), light 15. */
    public static final Block TRIAN_LANTERN = register("trian_lantern", net.minecraft.world.level.block.LanternBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_LIGHT_GREEN).forceSolidOn().strength(3.5F).sound(SoundType.LANTERN)
                    .lightLevel(s -> 15).noOcclusion().pushReaction(PushReaction.DESTROY));

    /** Chess berry bush (no block item: planted with {@code chess_berries}). */
    public static final Block CHESS_BERRY_BUSH = registerNoItem("chess_berry_bush", com.thechesspeadoor.block.ChessBerryBushBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.PLANT).randomTicks().noCollision().sound(SoundType.SWEET_BERRY_BUSH)
                    .pushReaction(PushReaction.DESTROY));

    // ------------------------------------------------------------------ v8
    /** Mine flag (§50): horizontal {@code facing}; block entity = owner. */
    public static final Block MINE_FLAG = register("mine_flag", com.thechesspeadoor.block.MineFlagBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.WOOL).strength(0.5F).sound(SoundType.WOOD).noOcclusion()
                    .noCollision().pushReaction(PushReaction.DESTROY));
    public static final BlockEntityType<com.thechesspeadoor.block.entity.MineFlagBlockEntity> MINE_FLAG_BLOCK_ENTITY =
            Registry.register(BuiltInRegistries.BLOCK_ENTITY_TYPE, TheChessPeaDoor.id("mine_flag"),
                    FabricBlockEntityTypeBuilder.create(com.thechesspeadoor.block.entity.MineFlagBlockEntity::new, MINE_FLAG).build());

    // ------------------------------------------------------------------ v9
    /** Country flag (§62): property {@code owner} white|black|grey. */
    public static final Block COUNTRY_FLAG = register("country_flag", com.thechesspeadoor.block.CountryFlagBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.WOOL).strength(1.0F).sound(SoundType.WOOD).noOcclusion()
                    .pushReaction(PushReaction.DESTROY));

    private static BlockBehaviour.Properties bricks(MapColor color) {
        return BlockBehaviour.Properties.of().mapColor(color).instrument(NoteBlockInstrument.BASEDRUM).strength(2.0F, 6.0F)
                .requiresCorrectToolForDrops().sound(SoundType.STONE);
    }

    private ModBlocks() {}

    private static Block ore(String name, net.minecraft.util.valueproviders.IntProvider xp, MapColor color) {
        return register(name, p -> new net.minecraft.world.level.block.DropExperienceBlock(xp, p),
                BlockBehaviour.Properties.of().mapColor(color).instrument(NoteBlockInstrument.BASEDRUM)
                        .requiresCorrectToolForDrops().strength(3.0F, 3.0F).sound(SoundType.STONE));
    }

    private static BlockBehaviour.Properties log(MapColor color) {
        return BlockBehaviour.Properties.of().mapColor(color).instrument(NoteBlockInstrument.BASS).strength(2.0F)
                .sound(SoundType.WOOD).ignitedByLava();
    }

    private static BlockBehaviour.Properties glass() {
        return BlockBehaviour.Properties.of().instrument(NoteBlockInstrument.HAT).sound(SoundType.GLASS).noOcclusion()
                .isValidSpawn((s, l, p, t) -> false).isRedstoneConductor((s, l, p) -> false)
                .isSuffocating((s, l, p) -> false).isViewBlocking((s, l, p) -> false);
    }

    public static Block register(String name, Function<BlockBehaviour.Properties, Block> factory, BlockBehaviour.Properties props) {
        return register(name, factory, props, BlockItem::new, false);
    }

    /** Registers a block and its item ({@code itemFactory}, e.g. a double-high door item; optionally fire-resistant). */
    public static Block register(String name, Function<BlockBehaviour.Properties, Block> factory, BlockBehaviour.Properties props,
            java.util.function.BiFunction<Block, Item.Properties, Item> itemFactory, boolean fireResistant) {
        Block block = registerNoItem(name, factory, props);
        ResourceKey<Item> itemKey = ResourceKey.create(Registries.ITEM, TheChessPeaDoor.id(name));
        Item.Properties ip = new Item.Properties().setId(itemKey).useBlockDescriptionPrefix();
        if (fireResistant) ip = ip.fireResistant();
        Registry.register(BuiltInRegistries.ITEM, itemKey, itemFactory.apply(block, ip));
        ALL.add(block);
        return block;
    }

    public static Block registerNoItem(String name, Function<BlockBehaviour.Properties, Block> factory, BlockBehaviour.Properties props) {
        ResourceKey<Block> key = ResourceKey.create(Registries.BLOCK, TheChessPeaDoor.id(name));
        return Registry.register(BuiltInRegistries.BLOCK, key, factory.apply(props.setId(key)));
    }

    public static void init() {}
}
