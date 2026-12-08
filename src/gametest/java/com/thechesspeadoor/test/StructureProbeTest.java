package com.thechesspeadoor.test;

import com.thechesspeadoor.TheChessPeaDoor;
import com.thechesspeadoor.world.RealmClock;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.levelgen.structure.Structure;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Temporary diagnostics: why don't realm structures generate naturally? */
public class StructureProbeTest implements FabricClientGameTest {
    static final Logger LOG = LoggerFactory.getLogger("StructureProbe");

    @Override
    public void runTest(ClientGameTestContext context) {
        try (TestSingleplayerContext sp = context.worldBuilder().create()) {
            sp.getServer().runOnServer(s -> {
                ServerLevel realm = RealmClock.realm(s);
                var gen = realm.getChunkSource().getGenerator();
                var state = realm.getChunkSource().getGeneratorState();
                LOG.info("[PROBE] generator {} biomes {}", gen.getClass().getSimpleName(), gen.getBiomeSource().possibleBiomes().size());
                LOG.info("[PROBE] generate structures: {}", s.getWorldData().worldGenOptions().generateStructures());
                var reg = realm.registryAccess().lookupOrThrow(Registries.STRUCTURE);
                for (String id : new String[]{"black_outpost", "black_castle", "chess_city"}) {
                    var holder = reg.getOrThrow(ResourceKey.create(Registries.STRUCTURE, TheChessPeaDoor.id(id)));
                    Structure st = holder.value();
                    long biomeHits = gen.getBiomeSource().possibleBiomes().stream().filter(st.biomes()::contains).count();
                    LOG.info("[PROBE] {} biomes in tag {} matching possible {}; placements {}", id, st.biomes().size(), biomeHits,
                            state.getPlacementsForStructure(holder));
                    int valid = 0, tried = 0;
                    for (int cx = -64; cx < 64; cx += 4) for (int cz = -64; cz < 64; cz += 4) {
                        tried++;
                        var ctx = new Structure.GenerationContext(realm.registryAccess(), gen, gen.getBiomeSource(), state.randomState(),
                                s.getStructureManager(), realm.getSeed(), new ChunkPos(cx, cz), realm, b -> true);
                        try {
                            if (st.findValidGenerationPoint(ctx).isPresent()) valid++;
                        } catch (RuntimeException e) {
                            if (tried < 3) LOG.info("[PROBE] exception", e);
                        }
                    }
                    LOG.info("[PROBE] {} valid generation points {} of {}", id, valid, tried);
                }
            });
            sp.getServer().runCommand("execute in thechesspeadoor:chess_realm run locate structure thechesspeadoor:black_outpost");
            context.waitTicks(100);
        }
    }
}
