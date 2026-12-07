package com.thechesspeadoor.registry;

import com.thechesspeadoor.TheChessPeaDoor;
import com.thechesspeadoor.block.ChessSaplingBlock;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.DoubleHighBlockItem;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ButtonBlock;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.FenceBlock;
import net.minecraft.world.level.block.FenceGateBlock;
import net.minecraft.world.level.block.PressurePlateBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraft.world.level.block.UntintedParticleLeavesBlock;
import net.minecraft.world.level.block.grower.TreeGrower;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.properties.BlockSetType;
import net.minecraft.world.level.block.state.properties.NoteBlockInstrument;
import net.minecraft.world.level.block.state.properties.WoodType;
import net.minecraft.world.level.levelgen.feature.ConfiguredFeature;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;

import java.util.List;
import java.util.Optional;

/**
 * v5 realm wood set (ARCHITECTURE.md section 34), built exactly like the v4 Chess Oak set with vanilla block classes:
 * logs/wood {@link RotatedPillarBlock} ({@code axis}), planks {@link Block}, leaves {@link UntintedParticleLeavesBlock}
 * ({@code distance/persistent/waterlogged}), sapling {@link ChessSaplingBlock} ({@code stage}), stairs, slab, fence, fence
 * gate, door, trapdoor, button, pressure plate. The sapling grows the configured feature {@code thechesspeadoor:<name>}
 * (or rarely {@code thechesspeadoor:<name>_tall}).
 */
public final class ModWoodSet {
    public final String name;
    public final Block log, wood, strippedLog, strippedWood, planks, leaves, sapling, stairs, slab, fence, fenceGate, door,
            trapdoor, button, pressurePlate;
    public final ResourceKey<ConfiguredFeature<?, ?>> treeFeature, tallTreeFeature;

    public ModWoodSet(String name, MapColor bark, MapColor wood, MapColor leafColor, WoodType woodType, BlockSetType setType) {
        this.name = name;
        this.treeFeature = ResourceKey.create(Registries.CONFIGURED_FEATURE, TheChessPeaDoor.id(name));
        this.tallTreeFeature = ResourceKey.create(Registries.CONFIGURED_FEATURE, TheChessPeaDoor.id(name + "_tall"));
        TreeGrower grower = new TreeGrower("thechesspeadoor_" + name, 0.15F, Optional.empty(), Optional.empty(),
                Optional.of(treeFeature), Optional.of(tallTreeFeature), Optional.empty(), Optional.empty());
        this.log = ModBlocks.register(name + "_log", RotatedPillarBlock::new, log(bark));
        this.wood = ModBlocks.register(name + "_wood", RotatedPillarBlock::new, log(bark));
        this.strippedLog = ModBlocks.register("stripped_" + name + "_log", RotatedPillarBlock::new, log(wood));
        this.strippedWood = ModBlocks.register("stripped_" + name + "_wood", RotatedPillarBlock::new, log(wood));
        this.planks = ModBlocks.register(name + "_planks", Block::new, BlockBehaviour.Properties.of().mapColor(wood)
                .instrument(NoteBlockInstrument.BASS).strength(2.0F, 3.0F).sound(SoundType.WOOD).ignitedByLava());
        this.leaves = ModBlocks.register(name + "_leaves", p -> new UntintedParticleLeavesBlock(0.01F, ParticleTypes.PALE_OAK_LEAVES, p),
                Blocks.leavesProperties(SoundType.GRASS).mapColor(leafColor));
        this.sapling = ModBlocks.register(name + "_sapling", p -> new ChessSaplingBlock(grower, p),
                BlockBehaviour.Properties.of().mapColor(MapColor.PLANT).noCollision().randomTicks().instabreak()
                        .sound(SoundType.GRASS).pushReaction(PushReaction.DESTROY));
        Block planksBlock = this.planks;
        this.stairs = ModBlocks.register(name + "_stairs", p -> new StairBlock(planksBlock.defaultBlockState(), p),
                BlockBehaviour.Properties.ofFullCopy(planks));
        this.slab = ModBlocks.register(name + "_slab", SlabBlock::new, BlockBehaviour.Properties.ofFullCopy(planks));
        this.fence = ModBlocks.register(name + "_fence", FenceBlock::new, BlockBehaviour.Properties.of().mapColor(wood)
                .forceSolidOn().instrument(NoteBlockInstrument.BASS).strength(2.0F, 3.0F).sound(SoundType.WOOD).ignitedByLava());
        this.fenceGate = ModBlocks.register(name + "_fence_gate", p -> new FenceGateBlock(woodType, p),
                BlockBehaviour.Properties.of().mapColor(wood).forceSolidOn().instrument(NoteBlockInstrument.BASS)
                        .strength(2.0F, 3.0F).ignitedByLava());
        this.door = ModBlocks.register(name + "_door", p -> new DoorBlock(setType, p),
                BlockBehaviour.Properties.of().mapColor(wood).instrument(NoteBlockInstrument.BASS).strength(3.0F)
                        .noOcclusion().ignitedByLava().pushReaction(PushReaction.DESTROY),
                DoubleHighBlockItem::new, false);
        this.trapdoor = ModBlocks.register(name + "_trapdoor", p -> new TrapDoorBlock(setType, p),
                BlockBehaviour.Properties.of().mapColor(wood).instrument(NoteBlockInstrument.BASS).strength(3.0F)
                        .noOcclusion().isValidSpawn((s, l, p, t) -> false).ignitedByLava());
        this.button = ModBlocks.register(name + "_button", p -> new ButtonBlock(setType, 30, p), Blocks.buttonProperties());
        this.pressurePlate = ModBlocks.register(name + "_pressure_plate", p -> new PressurePlateBlock(setType, p),
                BlockBehaviour.Properties.of().mapColor(wood).forceSolidOn().instrument(NoteBlockInstrument.BASS)
                        .noCollision().strength(0.5F).ignitedByLava().pushReaction(PushReaction.DESTROY));
    }

    private static BlockBehaviour.Properties log(MapColor color) {
        return BlockBehaviour.Properties.of().mapColor(color).instrument(NoteBlockInstrument.BASS).strength(2.0F)
                .sound(SoundType.WOOD).ignitedByLava();
    }

    /** Logs, wood and their stripped forms (the "logs" of this wood). */
    public List<Block> logs() {
        return List.of(log, wood, strippedLog, strippedWood);
    }

    /** Planks-like blocks that burn like planks. */
    public List<Block> plankBlocks() {
        return List.of(planks, stairs, slab, fence, fenceGate);
    }
}
