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
 * v7 White King's Army Command screen (ARCHITECTURE.md §47). Shows the army (count per kind, pickaxes / swords,
 * current order, base, raid status) and sends {@code army_command}. Uses {@code textures/gui/army_command.png}
 * (256x200 frame) when the resource pack has it, else draws a plain panel.
 */
public class ArmyCommandScreen extends Screen {
    private static final Identifier TEXTURE = TheChessPeaDoor.id("textures/gui/army_command.png");
    private static final int W = 256, H = 200;
    private static final String[] KINDS = {"pawn", "knight", "bishop", "rook", "queen", "king"};
    private static final String[] ORDERS = {"follow", "stay", "guard", "mine", "raid"};
    private static final int FOLLOW = 0, STAY = 1, GUARD = 2, MINE = 3, RAID = 4;

    private ModPayloads.ArmyStatus status;
    private int left, top;
    private int refreshTicks;
    private Boolean hasTexture;

    public ArmyCommandScreen(ModPayloads.ArmyStatus status) {
        super(Component.translatable("gui.thechesspeadoor.army.title"));
        this.status = status;
    }

    /** Receiver of {@code army_status}: opens the screen or refreshes the open one. */
    public static void onStatus(ModPayloads.ArmyStatus msg) {
        Minecraft mc = Minecraft.getInstance();
        if (msg.open()) {
            mc.setScreen(new ArmyCommandScreen(msg));
        } else if (mc.screen instanceof ArmyCommandScreen s && s.status.kingId() == msg.kingId()) {
            s.status = msg;
            s.rebuildWidgets();
        }
    }

    private void send(int order, int target) {
        ClientPlayNetworking.send(new ModPayloads.ArmyCommand(status.kingId(), order, target));
    }

    @Override
    protected void init() {
        left = (this.width - W) / 2;
        top = (this.height - H) / 2;
        int x = left + 12, y = top + 106;
        addOrderButton(Component.translatable("gui.thechesspeadoor.army.button.follow"), x, y, 74, FOLLOW, 0, true, null);
        addOrderButton(Component.translatable("gui.thechesspeadoor.army.button.stay"), x + 79, y, 74, STAY, 0, true, null);
        addOrderButton(Component.translatable("gui.thechesspeadoor.army.button.guard"), x + 158, y, 74, GUARD, 0, true, null);
        boolean picks = status.pickaxes() > 0;
        addOrderButton(Component.translatable("gui.thechesspeadoor.army.button.mine"), x, y + 22, 114, MINE, 0, picks,
                picks ? null : Component.translatable("gui.thechesspeadoor.army.need_pickaxes"));
        addOrderButton(Component.translatable("gui.thechesspeadoor.army.button.cancel"), x + 118, y + 22, 114,
                ModPayloads.ArmyCommand.CANCEL, 0, true, null);
        boolean raiding = status.raidPhase() >= 0;
        Component swordHint = status.swords() < status.total() ? Component.translatable("gui.thechesspeadoor.army.need_swords") : null;
        addOrderButton(Component.translatable("gui.thechesspeadoor.army.button.raid",
                        Component.translatable("gui.thechesspeadoor.army.target.castle")), x, y + 44, 232, RAID, 0,
                !raiding && status.realm(), status.realm() ? swordHint : Component.translatable("gui.thechesspeadoor.army.target.castle.realm_only"));
        addOrderButton(Component.translatable("gui.thechesspeadoor.army.button.raid",
                        Component.translatable("gui.thechesspeadoor.army.target.village")), x, y + 66, 232, RAID, 1,
                !raiding && !status.realm(), !status.realm() ? swordHint : Component.translatable("gui.thechesspeadoor.army.target.village.overworld_only"));
    }

    private void addOrderButton(Component label, int x, int y, int w, int order, int target, boolean active, Component tooltip) {
        Button b = Button.builder(label, btn -> send(order, target)).bounds(x, y, w, 20)
                .tooltip(tooltip == null ? null : Tooltip.create(tooltip)).build();
        b.active = active;
        addRenderableWidget(b);
    }

    @Override
    public void tick() {
        super.tick();
        if (++refreshTicks >= 40) {
            refreshTicks = 0;
            send(ModPayloads.ArmyCommand.REFRESH, 0);
        }
    }

    @Override
    public boolean isPauseScreen() { return false; }

    private boolean hasTexture() {
        if (hasTexture == null) {
            hasTexture = Minecraft.getInstance().getResourceManager().getResource(TEXTURE).isPresent();
        }
        return hasTexture;
    }

    @Override
    public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partial) {
        super.renderBackground(g, mouseX, mouseY, partial);
        if (hasTexture()) {
            g.blit(RenderPipelines.GUI_TEXTURED, TEXTURE, left, top, 0.0F, 0.0F, W, H, 256, 256);
        } else {
            // Plain panel: dark board with a checkered border.
            g.fill(left, top, left + W, top + H, 0xF0201C18);
            for (int i = 0; i < W / 8; i++) {
                int c = (i % 2 == 0) ? 0xFFE8E0D0 : 0xFF2A2622;
                int c2 = (i % 2 == 0) ? 0xFF2A2622 : 0xFFE8E0D0;
                g.fill(left + i * 8, top, left + i * 8 + 8, top + 4, c);
                g.fill(left + i * 8, top + H - 4, left + i * 8 + 8, top + H, c2);
            }
            for (int i = 0; i < H / 8; i++) {
                int c = (i % 2 == 0) ? 0xFFE8E0D0 : 0xFF2A2622;
                g.fill(left, top + i * 8, left + 4, top + i * 8 + 8, c);
                g.fill(left + W - 4, top + i * 8, left + W, top + i * 8 + 8, c);
            }
        }
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partial) {
        int white = 0xFFF0E8D8, gold = 0xFFFFD060, grey = 0xFFB0A898, warn = 0xFFFF9060;
        g.drawCenteredString(this.font, this.title, left + W / 2, top + 8, gold);
        // counts per kind (3 columns x 2 rows)
        int[] counts = status.counts();
        for (int i = 0; i < KINDS.length; i++) {
            int cx = left + 14 + (i % 3) * 78, cy = top + 22 + (i / 3) * 11;
            g.drawString(this.font, Component.translatable("gui.thechesspeadoor.army.kind." + KINDS[i], i < counts.length ? counts[i] : 0),
                    cx, cy, white);
        }
        g.drawString(this.font, Component.translatable("gui.thechesspeadoor.army.equipment", status.total(), status.pickaxes(), status.swords()),
                left + 14, top + 46, grey);
        String order = status.order() >= 0 && status.order() < ORDERS.length ? ORDERS[status.order()] : "follow";
        g.drawString(this.font, Component.translatable("gui.thechesspeadoor.army.current",
                Component.translatable("gui.thechesspeadoor.army.order." + order)), left + 14, top + 57, white);
        Component base = status.hasBase()
                ? Component.translatable("gui.thechesspeadoor.army.base", status.base().getX(), status.base().getY(), status.base().getZ(), 24)
                : Component.translatable("gui.thechesspeadoor.army.base.none");
        g.drawString(this.font, base, left + 14, top + 68, grey);
        if (status.raidPhase() >= 0) {
            String[] phases = {"march", "fight", "loot", "return"};
            String ph = phases[Math.min(phases.length - 1, status.raidPhase())];
            g.drawString(this.font, Component.translatable("gui.thechesspeadoor.army.raid.status",
                    Component.translatable("gui.thechesspeadoor.army.raid." + ph),
                    Component.translatable(status.raidTarget() == 1 ? "gui.thechesspeadoor.army.target.village" : "gui.thechesspeadoor.army.target.castle"),
                    status.raidSurvivors(), status.raidDistance()), left + 14, top + 79, gold);
        } else if (status.miners() > 0) {
            g.drawString(this.font, Component.translatable("gui.thechesspeadoor.army.miners", status.miners()), left + 14, top + 79, white);
        }
        if (status.pickaxes() == 0) {
            g.drawString(this.font, Component.translatable("gui.thechesspeadoor.army.need_pickaxes"), left + 14, top + 92, warn);
        } else if (status.swords() < status.total()) {
            g.drawString(this.font, Component.translatable("gui.thechesspeadoor.army.need_swords"), left + 14, top + 92, warn);
        }
        super.render(g, mouseX, mouseY, partial);
    }
}
