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

    /** v3: violet spores drifting up from infected blocks / the chess crystal. */
    public static final SimpleParticleType INFECTION_SPORE = register("infection_spore", FabricParticleTypes.simple());
    /** v3: bright white-gold light of the Chess Cannon (shot trail, impact, cleansing). */
    public static final SimpleParticleType CANNON_LIGHT = register("cannon_light", FabricParticleTypes.simple(true));

    private ModParticles() {}

    private static SimpleParticleType register(String name, SimpleParticleType type) {
        return Registry.register(BuiltInRegistries.PARTICLE_TYPE, TheChessPeaDoor.id(name), type);
    }

    public static void init() {}
}
