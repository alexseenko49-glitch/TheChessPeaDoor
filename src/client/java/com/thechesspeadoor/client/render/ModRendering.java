package com.thechesspeadoor.client.render;

import com.thechesspeadoor.client.render.entity.BishopRenderer;
import com.thechesspeadoor.client.render.entity.ChessMonsterRenderer;
import com.thechesspeadoor.client.render.entity.KingRenderer;
import com.thechesspeadoor.client.render.entity.KnightRenderer;
import com.thechesspeadoor.client.render.entity.CompanionKnightRenderer;
import com.thechesspeadoor.client.render.entity.MonsterArmRenderer;
import com.thechesspeadoor.client.render.model.CompanionKnightModel;
import com.thechesspeadoor.client.render.model.ChessSpiderModel;
import com.thechesspeadoor.client.render.model.CopperBishopMinerModel;
import com.thechesspeadoor.client.render.model.DiamondBirdModel;
import com.thechesspeadoor.client.render.model.DiamondRookMinerModel;
import com.thechesspeadoor.client.render.model.GoldenKnightMinerModel;
import com.thechesspeadoor.client.render.model.GoldenRookModel;
import com.thechesspeadoor.client.render.model.PawnMinerModel;
import com.thechesspeadoor.client.render.entity.GoldenRookRenderer;
import com.thechesspeadoor.client.render.entity.GiantChessMonsterRenderer;
import com.thechesspeadoor.client.render.entity.CannonShotRenderer;
import com.thechesspeadoor.client.render.entity.ChessSpiderRenderer;
import com.thechesspeadoor.client.render.entity.DiamondBirdRenderer;
import com.thechesspeadoor.client.render.entity.MinerRenderer;
import com.thechesspeadoor.client.render.model.MonsterArmModel;
import com.thechesspeadoor.client.render.entity.PawnRenderer;
import com.thechesspeadoor.client.render.entity.QueenRenderer;
import com.thechesspeadoor.client.render.entity.RookRenderer;
import com.thechesspeadoor.client.render.hud.HorrorOverlay;
import com.thechesspeadoor.client.render.model.BishopModel;
import com.thechesspeadoor.client.render.model.ChessMonsterModel;
import com.thechesspeadoor.client.render.model.KingModel;
import com.thechesspeadoor.client.render.model.KnightModel;
import com.thechesspeadoor.client.render.model.PawnModel;
import com.thechesspeadoor.client.render.model.QueenModel;
import com.thechesspeadoor.client.render.model.RookModel;
import com.thechesspeadoor.client.render.particle.ChessShardParticle;
import com.thechesspeadoor.client.render.particle.VoidMoteParticle;
import com.thechesspeadoor.client.render.particle.CannonLightParticle;
import com.thechesspeadoor.client.render.particle.InfectionSporeParticle;
import net.minecraft.core.particles.ParticleType;
import net.minecraft.core.particles.SimpleParticleType;
import com.thechesspeadoor.client.render.block.ChessStatueRenderer;
import com.thechesspeadoor.registry.ModBlocks;
import com.thechesspeadoor.registry.ModEntities;
import com.thechesspeadoor.TheChessPeaDoor;
import java.util.Optional;
import net.fabricmc.fabric.api.client.rendering.v1.BlockRenderLayerMap;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderers;
import net.minecraft.client.renderer.chunk.ChunkSectionLayer;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.block.Block;
import com.thechesspeadoor.registry.ModParticles;
import net.fabricmc.fabric.api.client.particle.v1.ParticleFactoryRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.EntityModelLayerRegistry;
import net.minecraft.client.renderer.entity.EntityRenderers;

/**
 * OWNED BY THE TEXTURE/VISUAL SIDE. Registers model layers, entity renderers,
 * particle providers and the horror HUD overlay.
 */
public final class ModRendering {
    private ModRendering() {}

    public static void init() {
        // model layers
        EntityModelLayerRegistry.registerModelLayer(ModModelLayers.CHESS_MONSTER, ChessMonsterModel::createBodyLayer);
        EntityModelLayerRegistry.registerModelLayer(ModModelLayers.PAWN, PawnModel::createBodyLayer);
        EntityModelLayerRegistry.registerModelLayer(ModModelLayers.KNIGHT, KnightModel::createBodyLayer);
        EntityModelLayerRegistry.registerModelLayer(ModModelLayers.BISHOP, BishopModel::createBodyLayer);
        EntityModelLayerRegistry.registerModelLayer(ModModelLayers.ROOK, RookModel::createBodyLayer);
        EntityModelLayerRegistry.registerModelLayer(ModModelLayers.QUEEN, QueenModel::createBodyLayer);
        EntityModelLayerRegistry.registerModelLayer(ModModelLayers.KING, KingModel::createBodyLayer);
        EntityModelLayerRegistry.registerModelLayer(ModModelLayers.MONSTER_ARM, MonsterArmModel::createBodyLayer);
        EntityModelLayerRegistry.registerModelLayer(ModModelLayers.COMPANION_KNIGHT, CompanionKnightModel::createBodyLayer);
        EntityModelLayerRegistry.registerModelLayer(ModModelLayers.DIAMOND_ROOK_MINER, DiamondRookMinerModel::createBodyLayer);
        EntityModelLayerRegistry.registerModelLayer(ModModelLayers.GOLDEN_KNIGHT_MINER, GoldenKnightMinerModel::createBodyLayer);
        EntityModelLayerRegistry.registerModelLayer(ModModelLayers.COPPER_BISHOP_MINER, CopperBishopMinerModel::createBodyLayer);
        EntityModelLayerRegistry.registerModelLayer(ModModelLayers.DIAMOND_BIRD, DiamondBirdModel::createBodyLayer);
        EntityModelLayerRegistry.registerModelLayer(ModModelLayers.CHESS_SPIDER, ChessSpiderModel::createBodyLayer);
        EntityModelLayerRegistry.registerModelLayer(ModModelLayers.PAWN_MINER, PawnMinerModel::createBodyLayer);
        EntityModelLayerRegistry.registerModelLayer(ModModelLayers.GOLDEN_ROOK, GoldenRookModel::createBodyLayer);

        // entity renderers
        EntityRenderers.register(ModEntities.CHESS_MONSTER, ChessMonsterRenderer::new);
        EntityRenderers.register(ModEntities.PAWN, PawnRenderer::new);
        EntityRenderers.register(ModEntities.KNIGHT, KnightRenderer::new);
        EntityRenderers.register(ModEntities.BISHOP, BishopRenderer::new);
        EntityRenderers.register(ModEntities.ROOK, RookRenderer::new);
        EntityRenderers.register(ModEntities.QUEEN, QueenRenderer::new);
        EntityRenderers.register(ModEntities.KING, KingRenderer::new);
        EntityRenderers.register(ModEntities.MONSTER_ARM, MonsterArmRenderer::new);
        EntityRenderers.register(ModEntities.COMPANION_KNIGHT, CompanionKnightRenderer::new);
        // v3
        EntityRenderers.register(ModEntities.DIAMOND_ROOK_MINER, ctx -> new MinerRenderer<>(ctx,
                new DiamondRookMinerModel(ctx.bakeLayer(ModModelLayers.DIAMOND_ROOK_MINER)), 0.55F, "diamond_rook_miner", true, 2.1F));
        EntityRenderers.register(ModEntities.GOLDEN_KNIGHT_MINER, ctx -> new MinerRenderer<>(ctx,
                new GoldenKnightMinerModel(ctx.bakeLayer(ModModelLayers.GOLDEN_KNIGHT_MINER)), 0.45F, "golden_knight_miner", true, 1.75F));
        EntityRenderers.register(ModEntities.COPPER_BISHOP_MINER, ctx -> new MinerRenderer<>(ctx,
                new CopperBishopMinerModel(ctx.bakeLayer(ModModelLayers.COPPER_BISHOP_MINER)), 0.45F, "copper_bishop_miner", false, 2.05F));
        EntityRenderers.register(ModEntities.DIAMOND_BIRD, DiamondBirdRenderer::new);
        EntityRenderers.register(ModEntities.CHESS_SPIDER, ChessSpiderRenderer::new);
        EntityRenderers.register(ModEntities.CANNON_SHOT, CannonShotRenderer::new);
        // v4
        EntityRenderers.register(ModEntities.PAWN_MINER, ctx -> new MinerRenderer<>(ctx,
                new PawnMinerModel(ctx.bakeLayer(ModModelLayers.PAWN_MINER)), 0.35F, "pawn_miner", false, 1.2F));
        EntityRenderers.register(ModEntities.GOLDEN_ROOK, GoldenRookRenderer::new);
        // v5
        EntityRenderers.register(ModEntities.GIANT_CHESS_MONSTER, GiantChessMonsterRenderer::new);

        // block entity renderers
        BlockEntityRenderers.register(ModBlocks.CHESS_STATUE_BLOCK_ENTITY, ChessStatueRenderer::new);

        // chunk render layers (looked up by id: the lab blocks are registered by the gameplay side)
        blockLayer("lab_glass", ChunkSectionLayer.TRANSLUCENT);
        blockLayer("cracked_lab_glass", ChunkSectionLayer.TRANSLUCENT);
        blockLayer("generator_hatch", ChunkSectionLayer.CUTOUT);
        blockLayer("lab_keypad", ChunkSectionLayer.CUTOUT);
        blockLayer("generator_switch", ChunkSectionLayer.CUTOUT);

        // particles (sprite lists in assets/thechesspeadoor/particles/*.json)
        ParticleFactoryRegistry particles = ParticleFactoryRegistry.getInstance();
        particles.register(ModParticles.CHESS_SHARD, ChessShardParticle.Provider::new);
        particles.register(ModParticles.VOID_MOTE, VoidMoteParticle.Provider::new);
        // v3 particle types are registered by the gameplay side: looked up by id
        particle(particles, "infection_spore", InfectionSporeParticle.Provider::new);
        particle(particles, "cannon_light", CannonLightParticle.Provider::new);

        // v3 chunk render layers: emissive vein overlays are cut out, crystal and glue are see-through
        blockLayer("infected_ground", ChunkSectionLayer.CUTOUT);
        blockLayer("infected_stone", ChunkSectionLayer.CUTOUT);
        blockLayer("chess_crystal", ChunkSectionLayer.TRANSLUCENT);
        blockLayer("chess_glue", ChunkSectionLayer.TRANSLUCENT);

        // v4: the realm portal is see-through; the ore's emissive glint overlay and the wood set's
        // holes (sapling, door window, lattice trapdoor) are cut out. Leaves pick their layer through
        // LeavesBlock + the graphics setting (vanilla), the entry here only matters for a non-LeavesBlock.
        blockLayer("chess_portal", ChunkSectionLayer.TRANSLUCENT);
        blockLayer("rookite_ore", ChunkSectionLayer.CUTOUT);
        blockLayer("chess_oak_leaves", ChunkSectionLayer.CUTOUT);
        blockLayer("chess_oak_sapling", ChunkSectionLayer.CUTOUT);
        blockLayer("chess_oak_door", ChunkSectionLayer.CUTOUT);
        blockLayer("chess_oak_trapdoor", ChunkSectionLayer.CUTOUT);
        // v5: lit redstone ore glow overlay, the three realm wood sets' see-through parts
        blockLayer("chess_redstone_ore", ChunkSectionLayer.CUTOUT);
        for (String wood : new String[] {"ivory_birch", "ebony_pine", "ebony_willow"}) {
            blockLayer(wood + "_leaves", ChunkSectionLayer.CUTOUT);
            blockLayer(wood + "_sapling", ChunkSectionLayer.CUTOUT);
            blockLayer(wood + "_door", ChunkSectionLayer.CUTOUT);
            blockLayer(wood + "_trapdoor", ChunkSectionLayer.CUTOUT);
        }

        // HUD
        HorrorOverlay.register();
    }

    private static void particle(ParticleFactoryRegistry registry, String id,
                                 ParticleFactoryRegistry.PendingParticleFactory<SimpleParticleType> factory) {
        Optional<ParticleType<?>> type = BuiltInRegistries.PARTICLE_TYPE.getOptional(TheChessPeaDoor.id(id));
        if (type.isPresent() && type.get() instanceof SimpleParticleType simple) {
            registry.register(simple, factory);
        } else {
            TheChessPeaDoor.LOGGER.warn("Particle provider: particle type {} is not registered", id);
        }
    }

    private static void blockLayer(String id, ChunkSectionLayer layer) {
        Optional<Block> block = BuiltInRegistries.BLOCK.getOptional(TheChessPeaDoor.id(id));
        if (block.isPresent()) {
            BlockRenderLayerMap.putBlock(block.get(), layer);
        } else {
            TheChessPeaDoor.LOGGER.warn("Render layer: block {} is not registered", id);
        }
    }
}
