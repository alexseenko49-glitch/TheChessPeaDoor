package com.thechesspeadoor.registry;

import com.thechesspeadoor.TheChessPeaDoor;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.damagesource.DamageType;

/**
 * v3 damage types (data-driven: {@code data/thechesspeadoor/damage_type/*.json}). {@code chess_infection} is in the
 * vanilla tags bypasses_invulnerability / bypasses_armor / bypasses_resistance / bypasses_effects /
 * bypasses_enchantments / bypasses_shield / no_knockback, so it kills even creative players with Resistance V.
 */
public final class ModDamageTypes {
    public static final ResourceKey<DamageType> CHESS_INFECTION =
            ResourceKey.create(Registries.DAMAGE_TYPE, TheChessPeaDoor.id("chess_infection"));

    private ModDamageTypes() {}
}
