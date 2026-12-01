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
import com.thechesspeadoor.client.render.block.ChessStatueRenderer;
import com.thechesspeadoor.registry.ModBlocks;
import com.thechesspeadoor.registry.ModEntities;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderers;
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

        // particles (sprite lists in assets/thechesspeadoor/particles/*.json)
        ParticleFactoryRegistry particles = ParticleFactoryRegistry.getInstance();
        particles.register(ModParticles.CHESS_SHARD, ChessShardParticle.Provider::new);
        particles.register(ModParticles.VOID_MOTE, VoidMoteParticle.Provider::new);

        // HUD
        HorrorOverlay.register();
    }
}
