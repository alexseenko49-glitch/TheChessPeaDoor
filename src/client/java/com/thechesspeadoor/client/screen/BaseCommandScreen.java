package com.thechesspeadoor.client.screen;

import com.thechesspeadoor.TheChessPeaDoor;
import com.thechesspeadoor.network.ModPayloads;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

/**
 * v8 Base Command screen of the Black Crown (ARCHITECTURE.md §51), opened by right-clicking a block with the crown.
 * Layout (256×200, {@code textures/gui/base_command.png} when present, else a drawn panel): title plaque (64,14,128,16),
 * info lines x=18 from y=38 (7 lines, 9 px), progress bar (16,108,224,8), buttons «Сделать базой» (16,124,110,20),
 * «Перестроить под белый» (130,124,110,20), «Построить домик ×N» (16,148,150,20), [−] (170,148,34,20), [+] (206,148,34,20),
 * hint line y=181.
 */
public class BaseCommandScreen extends Screen {
    private static final Identifier TEXTURE = TheChessPeaDoor.id("textures/gui/base_command.png");
    private static final int W = 256, H = 200;
    private static final String[] TERRITORY_KINDS = {"castle", "outpost", "village"};

    private ModPayloads.BaseStatus status;
    private int left, top;
    private int refreshTicks;
    private int houseCount = 1;
    private Boolean hasTexture;

    public BaseCommandScreen(ModPayloads.BaseStatus status) {
        super(Component.translatable("gui.thechesspeadoor.base.title"));
        this.status = status;
    }

    /** Receiver of {@code base_status}. */
    public static void onStatus(ModPayloads.BaseStatus msg) {
        Minecraft mc = Minecraft.getInstance();
        if (msg.open()) {
            mc.setScreen(new BaseCommandScreen(msg));
        } else if (mc.screen instanceof BaseCommandScreen s && s.status.pos().equals(msg.pos())) {
            s.status = msg;
            s.rebuildWidgets();
        }
    }

    private void send(int action, int count) {
        ClientPlayNetworking.send(new ModPayloads.BaseCommand(status.pos(), action, count));
    }

    @Override
    protected void init() {
        left = (this.width - W) / 2;
        top = (this.height - H) / 2;
        Button claim = Button.builder(Component.translatable("gui.thechesspeadoor.base.button.claim"), b -> send(ModPayloads.BaseCommand.CLAIM, 0))
                .bounds(left + 16, top + 124, 110, 20)
                .tooltip(Tooltip.create(Component.translatable(status.capturable() ? "gui.thechesspeadoor.base.button.claim.capture"
                        : "gui.thechesspeadoor.base.button.claim.tip")))
                .build();
        claim.active = status.hasKing();
        addRenderableWidget(claim);
        Button rebuild = Button.builder(Component.translatable("gui.thechesspeadoor.base.button.rebuild"), b -> send(ModPayloads.BaseCommand.REBUILD, 0))
                .bounds(left + 130, top + 124, 110, 20)
                .tooltip(Tooltip.create(Component.translatable(status.canRebuild() || status.rebuilding()
                        ? "gui.thechesspeadoor.base.button.rebuild.tip" : "gui.thechesspeadoor.base.button.rebuild.need_castle")))
                .build();
        rebuild.active = status.hasKing() && status.canRebuild();
        addRenderableWidget(rebuild);
        Button house = Button.builder(Component.translatable("gui.thechesspeadoor.base.button.house", houseCount),
                        b -> send(ModPayloads.BaseCommand.HOUSE, houseCount))
                .bounds(left + 16, top + 148, 150, 20)
                .tooltip(Tooltip.create(Component.translatable(status.hasBase() ? "gui.thechesspeadoor.base.house_cost"
                        : "gui.thechesspeadoor.base.msg.no_base")))
                .build();
        house.active = status.hasKing() && status.hasBase();
        addRenderableWidget(house);
        Button minus = Button.builder(Component.literal("−"), b -> { houseCount = Math.max(1, houseCount - 1); rebuildWidgets(); })
                .bounds(left + 170, top + 148, 34, 20).build();
        minus.active = houseCount > 1;
        addRenderableWidget(minus);
        Button plus = Button.builder(Component.literal("+"), b -> { houseCount = Math.min(5, houseCount + 1); rebuildWidgets(); })
                .bounds(left + 206, top + 148, 34, 20).build();
        plus.active = houseCount < 5;
        addRenderableWidget(plus);
    }

    @Override
    public void tick() {
        super.tick();
        if (++refreshTicks >= 40) {
            refreshTicks = 0;
            send(ModPayloads.BaseCommand.REFRESH, 0);
        }
    }

    @Override
    public boolean isPauseScreen() { return false; }

    private boolean hasTexture() {
        if (hasTexture == null) hasTexture = Minecraft.getInstance().getResourceManager().getResource(TEXTURE).isPresent();
        return hasTexture;
    }

    @Override
    public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partial) {
        super.renderBackground(g, mouseX, mouseY, partial);
        if (hasTexture()) {
            g.blit(RenderPipelines.GUI_TEXTURED, TEXTURE, left, top, 0.0F, 0.0F, W, H, 256, 256);
            return;
        }
        // drawn panel: ivory board with a chessboard border, a recessed info area and a bar
        g.fill(left, top, left + W, top + H, 0xF0201C18);
        for (int i = 0; i < W / 8; i++) {
            int a = (i % 2 == 0) ? 0xFFE8E0D0 : 0xFF2A2622, b = (i % 2 == 0) ? 0xFF2A2622 : 0xFFE8E0D0;
            g.fill(left + i * 8, top, left + i * 8 + 8, top + 4, a);
            g.fill(left + i * 8, top + H - 4, left + i * 8 + 8, top + H, b);
        }
        for (int i = 0; i < H / 8; i++) {
            int c = (i % 2 == 0) ? 0xFFE8E0D0 : 0xFF2A2622;
            g.fill(left, top + i * 8, left + 4, top + i * 8 + 8, c);
            g.fill(left + W - 4, top + i * 8, left + W, top + i * 8 + 8, c);
        }
        g.fill(left + 64, top + 14, left + 192, top + 30, 0xFF3A3228);
        g.fill(left + 16, top + 34, left + 240, top + 104, 0xFF15120F);
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partial) {
        int white = 0xFFF0E8D8, gold = 0xFFFFD060, grey = 0xFFB0A898, warn = 0xFFFF9060;
        g.drawCenteredString(this.font, this.title, left + 128, top + 18, gold);
        int x = left + 18, y = top + 38;
        Component spot = Component.translatable("gui.thechesspeadoor.base.spot", status.pos().getX(), status.pos().getY(), status.pos().getZ());
        if (status.territoryKind() >= 0) {
            spot = spot.copy().append(" ").append(Component.translatable("gui.thechesspeadoor.base.yours",
                    Component.translatable("gui.thechesspeadoor.territory." + TERRITORY_KINDS[Math.min(2, status.territoryKind())])));
        } else if (status.capturable()) {
            spot = spot.copy().append(" ").append(Component.translatable("gui.thechesspeadoor.base.capturable"));
        }
        g.drawString(this.font, spot, x, y, white);
        y += 9;
        Component base = status.hasBase()
                ? Component.translatable("gui.thechesspeadoor.base.current", status.base().getX(), status.base().getY(), status.base().getZ(), 32)
                : Component.translatable("gui.thechesspeadoor.base.none");
        g.drawString(this.font, base, x, y, status.hasBase() ? white : grey);
        y += 9;
        if (!status.hasKing()) {
            g.drawString(this.font, Component.translatable("gui.thechesspeadoor.base.msg.no_king"), x, y, warn);
            y += 9;
        }
        if (status.hasBase()) {
            g.drawString(this.font, Component.translatable("gui.thechesspeadoor.base.materials", status.whiteHave(), status.planks(), status.glass(),
                    status.beds()), x, y, grey);
            y += 9;
            if (status.rebuilding()) {
                g.drawString(this.font, Component.translatable("gui.thechesspeadoor.base.rebuild_progress", status.progress(), status.whiteNeeded()), x, y, white);
                y += 9;
                if (status.whiteNeeded() > status.whiteHave()) {
                    g.drawString(this.font, Component.translatable("gui.thechesspeadoor.base.need_white", status.whiteNeeded() - status.whiteHave()), x, y, warn);
                    y += 9;
                }
            }
            g.drawString(this.font, Component.translatable("gui.thechesspeadoor.base.houses", status.housesQueued() + (status.houseActive() ? 1 : 0),
                    status.housesBuilt()), x, y, white);
            y += 9;
            g.drawString(this.font, Component.translatable("gui.thechesspeadoor.base.builders", status.builders()), x, y, grey);
            y += 9;
            if (!status.waiting().isEmpty() && y < top + 104) g.drawString(this.font, Component.translatable(status.waiting()), x, y, warn);
            // progress bar
            g.fill(left + 16, top + 108, left + 240, top + 116, 0xFF15120F);
            int w = Math.max(0, Math.min(222, status.progress() * 222 / 100));
            g.fill(left + 17, top + 109, left + 17 + w, top + 115, status.rebuilding() || status.houseActive() ? 0xFFE8E0D0 : 0xFF706858);
        }
        g.drawCenteredString(this.font, Component.translatable("gui.thechesspeadoor.base.house_cost"), left + 128, top + 181, grey);
        super.render(g, mouseX, mouseY, partial);
    }
}
