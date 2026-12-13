package com.thechesspeadoor;

import com.thechesspeadoor.registry.ModBlocks;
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
        com.thechesspeadoor.registry.ModComponents.init();
        ModBlocks.init();
        ModEntities.init();
        ModItems.init();
        com.thechesspeadoor.config.ModConfig.load();
        com.thechesspeadoor.story.NightProgress.init();
        com.thechesspeadoor.story.StoryMemory.init();
        com.thechesspeadoor.network.ModPayloads.register();
        com.thechesspeadoor.game.ChessGameManager.init();
        com.thechesspeadoor.story.NightDirector.init();
        com.thechesspeadoor.story.BossDirector.init();
        com.thechesspeadoor.extreme.ExtremeMode.init();
        com.thechesspeadoor.event.ProtectionEvents.init();
        com.thechesspeadoor.lab.ChessLabStructure.init();
        com.thechesspeadoor.infection.ChessCrystalStructure.init();
        com.thechesspeadoor.lab.LabMechanics.init();
        com.thechesspeadoor.infection.Infection.init();
        com.thechesspeadoor.world.gen.ModWorldgen.init();
        com.thechesspeadoor.world.ChessRealm.init();
        com.thechesspeadoor.world.RealmClock.init();
        com.thechesspeadoor.world.ModWoodRegistries.init();
        com.thechesspeadoor.registry.ModSpawns.init();
        com.thechesspeadoor.item.GearEvents.init();
        com.thechesspeadoor.command.ModCommands.init();
        // v7
        com.thechesspeadoor.world.TrianLife.init();
        com.thechesspeadoor.world.structure.RealmStructure.init();
        com.thechesspeadoor.world.structure.StructureEvents.init();
        com.thechesspeadoor.entity.army.ArmyManager.init();
        // v8
        com.thechesspeadoor.entity.army.BaseManager.init();
        com.thechesspeadoor.entity.army.KingMenu.init();
        com.thechesspeadoor.entity.army.RoomDivider.init();
        com.thechesspeadoor.entity.army.Mimicry.init();
        com.thechesspeadoor.entity.army.Negotiation.init();
        com.thechesspeadoor.entity.army.CityBuilder.init();
        com.thechesspeadoor.entity.army.Countries.init();
        com.thechesspeadoor.entity.army.TerritoryManager.init();
        LOGGER.info("TheChessPeaDoor initialized. It is watching.");
    }
}
