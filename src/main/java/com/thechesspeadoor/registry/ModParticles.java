package com.thechesspeadoor.registry;

import com.thechesspeadoor.TheChessPeaDoor;
import net.fabricmc.fabric.api.particle.v1.FabricParticleTypes;
import net.minecraft.core.Registry;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.core.registries.BuiltInRegistries;

/**
 * Custom particles. Client providers are registered by the Texture side in
 * com.thechesspeadoor.client.render.ModRendering; textures in assets/thechesspeadoor/particles/*.json.
 */
public final class ModParticles {
    /** Black/ivory lacquer shards: chess piece hit / death / summon. */
    public static final SimpleParticleType CHESS_SHARD = register("chess_shard", FabricParticleTypes.simple());
    /** Slow dark-violet motes drifting around the Chess Monster (aura, emerging, vanishing). */
    public static final SimpleParticleType VOID_MOTE = register("void_mote", FabricParticleTypes.simple());

    private ModParticles() {}

    private static SimpleParticleType register(String name, SimpleParticleType type) {
        return Registry.register(BuiltInRegistries.PARTICLE_TYPE, TheChessPeaDoor.id(name), type);
    }

    public static void init() {}
}
