package com.thechesspeadoor;

import com.thechesspeadoor.registry.ModEntities;
import com.thechesspeadoor.registry.ModItems;
import com.thechesspeadoor.registry.ModParticles;
import com.thechesspeadoor.registry.ModSounds;
import net.fabricmc.api.ModInitializer;
import net.minecraft.resources.Identifier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class TheChessPeaDoor implements ModInitializer {
    public static final String MOD_ID = "thechesspeadoor";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

    public static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath(MOD_ID, path);
    }

    @Override
    public void onInitialize() {
        ModSounds.init();
        ModParticles.init();
        ModEntities.init();
        ModItems.init();
        LOGGER.info("TheChessPeaDoor initialized. It is watching.");
    }
}
