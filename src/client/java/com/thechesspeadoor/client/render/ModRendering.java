package com.thechesspeadoor.client.render;

import com.thechesspeadoor.client.render.entity.BishopRenderer;
import com.thechesspeadoor.client.render.entity.ChessMonsterRenderer;
import com.thechesspeadoor.client.render.entity.KingRenderer;
import com.thechesspeadoor.client.render.entity.KnightRenderer;
import com.thechesspeadoor.client.render.entity.CompanionKnightRenderer;
import com.thechesspeadoor.client.render.entity.MonsterArmRenderer;
import com.thechesspeadoor.client.render.model.CompanionKnightModel;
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
