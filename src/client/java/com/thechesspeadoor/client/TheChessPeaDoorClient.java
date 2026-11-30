package com.thechesspeadoor.client;

import com.thechesspeadoor.client.network.ClientNetworking;
import com.thechesspeadoor.client.render.ModRendering;
import net.fabricmc.api.ClientModInitializer;

public class TheChessPeaDoorClient implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        // Texture/visual side: model layers, entity renderers, particles, HUD overlay.
        ModRendering.init();
        // Code side: payload receivers, chess screen, music controller, client tick logic.
        ClientNetworking.init();
    }
}
