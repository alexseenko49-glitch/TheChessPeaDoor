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
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * v8 Base Command screen of the Black Crown (ARCHITECTURE.md §51), opened by right-clicking a block with the crown.
 * Layout of {@code textures/gui/base_command.png} (256×200, else a drawn panel): title plaque (64,14,128,16); materials
 * inset (16,36,110,58) rows white stone / planks / glass (icon (20,40+17k), text (36,42+17k)); status inset (130,36,110,58)
 * rows base / builders / houses / territory (text (146,40+13k)); progress (16,100,224,12) with fill (18,102,220,8);
 * buttons 110×20 «Сделать базой» (16,120), «Перестроить под белый» (130,120), «Домик ×N» [−][+] in (16,144), stop/close
 * (130,144); hint line (16,176,224,12).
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
                .bounds(left + 16, top + 120, 110, 20)
                .tooltip(Tooltip.create(Component.translatable(status.capturable() ? "gui.thechesspeadoor.base.button.claim.capture"
                        : "gui.thechesspeadoor.base.button.claim.tip")))
                .build();
        claim.active = status.hasKing();
        addRenderableWidget(claim);
        Button rebuild = Button.builder(Component.translatable("gui.thechesspeadoor.base.button.rebuild"), b -> send(ModPayloads.BaseCommand.REBUILD, 0))
                .bounds(left + 130, top + 120, 110, 20)
                .tooltip(Tooltip.create(Component.translatable(status.canRebuild() || status.rebuilding()
                        ? "gui.thechesspeadoor.base.button.rebuild.tip" : "gui.thechesspeadoor.base.button.rebuild.need_castle")))
                .build();
        rebuild.active = status.hasKing() && status.canRebuild();
        addRenderableWidget(rebuild);
        // house rect (16,144,110,20): [Домик ×N][−][+]
        Button house = Button.builder(Component.translatable("gui.thechesspeadoor.base.button.house", houseCount),
                        b -> send(ModPayloads.BaseCommand.HOUSE, houseCount))
                .bounds(left + 16, top + 144, 70, 20)
                .tooltip(Tooltip.create(Component.translatable(status.hasBase() ? "gui.thechesspeadoor.base.house_cost"
                        : "gui.thechesspeadoor.base.msg.no_base")))
                .build();
        house.active = status.hasKing() && status.hasBase();
        addRenderableWidget(house);
        Button minus = Button.builder(Component.literal("−"), b -> { houseCount = Math.max(1, houseCount - 1); rebuildWidgets(); })
                .bounds(left + 88, top + 144, 18, 20).build();
        minus.active = houseCount > 1;
        addRenderableWidget(minus);
        Button plus = Button.builder(Component.literal("+"), b -> { houseCount = Math.min(5, houseCount + 1); rebuildWidgets(); })
                .bounds(left + 108, top + 144, 18, 20).build();
        plus.active = houseCount < 5;
        addRenderableWidget(plus);
        // cancel/close rect (130,144,110,20): stop the building while something is being built, else close
        boolean busy = status.rebuilding() || status.houseActive() || status.housesQueued() > 0;
        Button stop = Button.builder(Component.translatable(busy ? "gui.thechesspeadoor.base.button.stop" : "gui.thechesspeadoor.base.button.close"),
                        b -> { if (busy) send(ModPayloads.BaseCommand.STOP, 0); else onClose(); })
                .bounds(left + 130, top + 144, 110, 20).build();
        addRenderableWidget(stop);
        // v9 §61 «Расширить замок» (below the panel)
        Button extend = Button.builder(Component.translatable("gui.thechesspeadoor.base.button.extend"), b -> send(ModPayloads.BaseCommand.EXTEND, 0))
                .bounds(left + 16, top + H + 2, 224, 18)
                .tooltip(Tooltip.create(Component.translatable("gui.thechesspeadoor.base.button.extend.tip")))
                .build();
        extend.active = status.hasKing() && status.hasBase();
        addRenderableWidget(extend);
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
            g.blit(RenderPipelines.GUI_TEXTURED, TEXTURE, left, top, 0.0F, 0.0F, W, H, 256, 200);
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
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partial) {
        int white = 0xFFF0E8D8, gold = 0xFFFFD060, grey = 0xFFB0A898, warn = 0xFFFF9060;
        g.drawCenteredString(this.font, this.title, left + 128, top + 18, gold);
        // materials inset (16,36,110,58): white stone / planks / glass
        if (!hasTexture()) {
            g.fill(left + 16, top + 36, left + 126, top + 94, 0xFF15120F);
            g.fill(left + 130, top + 36, left + 240, top + 94, 0xFF15120F);
        }
        if (!hasTexture()) { // the texture has its own material icons
            g.renderItem(new ItemStack(com.thechesspeadoor.registry.ModBlocks.IVORY_BRICKS), left + 18, top + 38);
            g.renderItem(new ItemStack(Items.OAK_PLANKS), left + 18, top + 55);
            g.renderItem(new ItemStack(Items.GLASS), left + 18, top + 72);
        }
        Component[] mats = {
                Component.translatable("gui.thechesspeadoor.base.mat.white", status.whiteHave()),
                Component.translatable("gui.thechesspeadoor.base.mat.planks", status.planks()),
                Component.translatable("gui.thechesspeadoor.base.mat.glass", status.glass())};
        for (int k = 0; k < 3; k++) g.drawString(this.font, mats[k], left + 36, top + 42 + 17 * k, white, false);
        // status inset (130,36,110,58): base / builders / houses / territory
        Component base = status.hasBase()
                ? Component.translatable("gui.thechesspeadoor.base.current_short", status.base().getX(), status.base().getZ())
                : Component.translatable("gui.thechesspeadoor.base.none");
        Component territory;
        if (status.territoryKind() >= 0) {
            territory = Component.translatable("gui.thechesspeadoor.base.yours",
                    Component.translatable("gui.thechesspeadoor.territory." + TERRITORY_KINDS[Math.min(2, status.territoryKind())]));
        } else if (status.capturable()) {
            territory = Component.translatable("gui.thechesspeadoor.base.capturable");
        } else {
            territory = Component.translatable("gui.thechesspeadoor.base.no_territory");
        }
        Component[] st = {base,
                Component.translatable("gui.thechesspeadoor.base.builders", status.builders()),
                Component.translatable("gui.thechesspeadoor.base.houses", status.housesQueued() + (status.houseActive() ? 1 : 0), status.housesBuilt()),
                territory};
        for (int k = 0; k < 4; k++) {
            Component line = st[k];
            int w = this.font.width(line);
            if (w > 92) {
                g.enableScissor(left + 146, top + 38, left + 238, top + 94);
                g.drawString(this.font, line, left + 146, top + 41 + 13 * k, k == 3 && status.capturable() ? gold : white, false);
                g.disableScissor();
                if (mouseX >= left + 146 && mouseX < left + 238 && mouseY >= top + 40 + 13 * k && mouseY < top + 49 + 13 * k) {
                    g.setTooltipForNextFrame(line, mouseX, mouseY);
                }
            } else {
                g.drawString(this.font, line, left + 146, top + 41 + 13 * k, k == 3 && status.capturable() ? gold : white, false);
            }
        }
        // progress (16,100,224,12), fill channel (18,102,220,8)
        if (!hasTexture()) g.fill(left + 16, top + 100, left + 240, top + 112, 0xFF15120F);
        int w = Math.max(0, Math.min(220, status.progress() * 220 / 100));
        if (w > 0) g.fillGradient(left + 18, top + 102, left + 18 + w, top + 110, 0xFFFBE07C, 0xFFA8781A);
        if (status.rebuilding() || status.houseActive()) {
            g.drawCenteredString(this.font, status.progress() + "%", left + 128, top + 102, white);
        }
        // hint line (16,176,224,12)
        Component hint;
        int hintColor = warn;
        if (!status.hasKing()) hint = Component.translatable("gui.thechesspeadoor.base.msg.no_king");
        else if (status.rebuilding() && status.whiteNeeded() > status.whiteHave())
            hint = Component.translatable("gui.thechesspeadoor.base.need_white", status.whiteNeeded() - status.whiteHave());
        else if (!status.waiting().isEmpty()) hint = Component.translatable(status.waiting());
        else if (status.rebuilding()) { hint = Component.translatable("gui.thechesspeadoor.base.rebuild_progress", status.progress(), status.whiteNeeded()); hintColor = white; }
        else { hint = Component.translatable("gui.thechesspeadoor.base.house_cost"); hintColor = grey; }
        g.drawCenteredString(this.font, hint, left + 128, top + 178, hintColor);
        super.render(g, mouseX, mouseY, partial);
    }
}
