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
    private static final String[] ORDERS = {"follow", "stay", "guard", "mine", "raid", "build", "garrison"};
    private static final String[] TERRITORY_KINDS = {"castle", "outpost", "village"};
    /** v8: raid mode (false = loot, true = capture) and the open page; remembered while the game runs. */
    private static boolean captureMode;
    private static int page;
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

    // Layout of textures/gui/army_command.png (Texture side, §48): piece slots at y=34, buttons on recessed areas.
    private static final int[] SLOT_X = {23, 61, 99, 137, 175, 213};

    @Override
    protected void init() {
        left = (this.width - W) / 2;
        top = (this.height - H) / 2;
        Button pageButton = Button.builder(Component.literal(page == 0 ? "»" : "«"), b -> { page = 1 - page; rebuildWidgets(); })
                .bounds(left + W - 30, top + 12, 20, 18)
                .tooltip(Tooltip.create(Component.translatable(page == 0 ? "gui.thechesspeadoor.army.page.base" : "gui.thechesspeadoor.army.page.army")))
                .build();
        addRenderableWidget(pageButton);
        // v9: tabs of the King menu pages above the panel
        KingPagesScreen.addTabs(this, this::addRenderableWidget, status.kingId(), left, top - 16, ModPayloads.KingAction.PAGE_ARMY);
        if (page == 1) {
            initPage2();
            return;
        }
        int x = left + 16, y = top + 110;
        addOrderButton(Component.translatable("gui.thechesspeadoor.army.button.follow"), x, y, 72, FOLLOW, 0, true, null);
        addOrderButton(Component.translatable("gui.thechesspeadoor.army.button.stay"), x + 76, y, 72, STAY, 0, true, null);
        addOrderButton(Component.translatable("gui.thechesspeadoor.army.button.guard_short"), x + 152, y, 72, GUARD, 0, true,
                Component.translatable("gui.thechesspeadoor.army.button.guard"));
        boolean picks = status.pickaxes() > 0;
        addOrderButton(Component.translatable("gui.thechesspeadoor.army.button.mine_short"), x, y + 24, 72, MINE, 0, picks,
                picks ? Component.translatable("gui.thechesspeadoor.army.button.mine") : Component.translatable("gui.thechesspeadoor.army.need_pickaxes"));
        addOrderButton(Component.translatable("gui.thechesspeadoor.army.button.cancel"), x + 76, y + 24, 148,
                ModPayloads.ArmyCommand.CANCEL, 0, true, null);
        boolean raiding = status.raidPhase() >= 0;
        Component swordHint = status.swords() < status.total() ? Component.translatable("gui.thechesspeadoor.army.need_swords") : null;
        Component castleTip = status.realm()
                ? (swordHint == null ? Component.translatable("gui.thechesspeadoor.army.target.castle") : swordHint)
                : Component.translatable("gui.thechesspeadoor.army.target.castle.realm_only");
        Component villageTip = !status.realm()
                ? (swordHint == null ? Component.translatable("gui.thechesspeadoor.army.target.village") : swordHint)
                : Component.translatable("gui.thechesspeadoor.army.target.village.overworld_only");
        // v8 §52: the raid row = mode toggle + "go" towards the target of this dimension
        Button mode = Button.builder(Component.translatable(captureMode ? "gui.thechesspeadoor.army.mode.capture" : "gui.thechesspeadoor.army.mode.raid"),
                        b -> { captureMode = !captureMode; rebuildWidgets(); })
                .bounds(left + 16, top + 160, 110, 18)
                .tooltip(Tooltip.create(Component.translatable(captureMode ? "gui.thechesspeadoor.army.mode.capture.tip" : "gui.thechesspeadoor.army.mode.raid.tip")))
                .build();
        mode.active = !raiding;
        addRenderableWidget(mode);
        int bits = captureMode ? ModPayloads.ArmyCommand.CAPTURE_BIT : 0;
        if (status.realm()) {
            addOrderButton(Component.translatable("gui.thechesspeadoor.army.button.raid_castle"), left + 130, top + 160, 110, 18, RAID, bits,
                    !raiding, castleTip);
        } else {
            addOrderButton(Component.translatable("gui.thechesspeadoor.army.button.raid_village"), left + 130, top + 160, 110, 18, RAID, 1 | bits,
                    !raiding, villageTip);
        }
    }

    /** Page 2: mine flag, loot delivery toggle, territories with «Освободить». */
    private void initPage2() {
        Button deliver = Button.builder(Component.translatable(status.deliverToPlayer() ? "gui.thechesspeadoor.army.deliver.player"
                                : "gui.thechesspeadoor.army.deliver.chest"),
                        b -> send(ModPayloads.ArmyCommand.DELIVERY, status.deliverToPlayer() ? 0 : 1))
                .bounds(left + 18, top + 85, 220, 16)
                .tooltip(Tooltip.create(Component.translatable("gui.thechesspeadoor.army.deliver.tip")))
                .build();
        addRenderableWidget(deliver);
        for (int i = 0; i < status.territories().size() && i < 5; i++) {
            ModPayloads.TerritoryEntry t = status.territories().get(i);
            Button release = Button.builder(Component.translatable("gui.thechesspeadoor.army.territory.release"),
                            b -> send(ModPayloads.ArmyCommand.RELEASE, t.id()))
                    .bounds(left + 170, top + 121 + i * 12, 68, 12).build();
            addRenderableWidget(release);
        }
    }

    private void addOrderButton(Component label, int x, int y, int w, int order, int target, boolean active, Component tooltip) {
        addOrderButton(label, x, y, w, 20, order, target, active, tooltip);
    }

    private void addOrderButton(Component label, int x, int y, int w, int h, int order, int target, boolean active, Component tooltip) {
        Button b = Button.builder(label, btn -> send(order, target)).bounds(x, y, w, h)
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
            g.blit(RenderPipelines.GUI_TEXTURED, TEXTURE, left, top, 0.0F, 0.0F, W, H, 256, 200);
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
        g.drawCenteredString(this.font, this.title, left + 128, top + 18, gold);
        if (page == 1) {
            renderPage2(g, mouseX, mouseY, partial, white, gold, grey);
            return;
        }
        // count under each piece slot (pawn..king)
        int[] counts = status.counts();
        for (int i = 0; i < KINDS.length; i++) {
            int n = i < counts.length ? counts[i] : 0;
            int sx = left + SLOT_X[i];
            g.drawCenteredString(this.font, "x" + n, sx + 10, top + 57, n > 0 ? white : grey);
            if (mouseX >= sx && mouseX < sx + 20 && mouseY >= top + 34 && mouseY < top + 54) {
                g.setTooltipForNextFrame(Component.translatable("gui.thechesspeadoor.army.kind." + KINDS[i], n), mouseX, mouseY);
            }
        }
        int ly = top + 70;
        g.drawString(this.font, Component.translatable("gui.thechesspeadoor.army.equipment", status.total(), status.pickaxes(), status.swords()),
                left + 18, ly, grey);
        String order = status.order() >= 0 && status.order() < ORDERS.length ? ORDERS[status.order()] : "follow";
        g.drawString(this.font, Component.translatable("gui.thechesspeadoor.army.current",
                Component.translatable("gui.thechesspeadoor.army.order." + order)), left + 18, ly + 9, white);
        Component base = status.hasBase()
                ? Component.translatable("gui.thechesspeadoor.army.base", status.base().getX(), status.base().getY(), status.base().getZ(), status.baseRadius())
                : Component.translatable("gui.thechesspeadoor.army.base.none");
        g.drawString(this.font, base, left + 18, ly + 18, grey);
        if (status.raidPhase() >= 0) {
            String[] phases = {"march", "fight", "loot", "return"};
            String ph = phases[Math.min(phases.length - 1, status.raidPhase())];
            g.drawString(this.font, Component.translatable("gui.thechesspeadoor.army.raid.status",
                    Component.translatable("gui.thechesspeadoor.army.raid." + ph),
                    Component.translatable(status.raidTarget() == 1 ? "gui.thechesspeadoor.army.target.village" : "gui.thechesspeadoor.army.target.castle")
                            .append(status.raidCapture() ? Component.translatable("gui.thechesspeadoor.army.mode.capture.suffix") : Component.empty()),
                    status.raidSurvivors(), status.raidDistance()), left + 18, ly + 27, gold);
        } else if (status.miners() > 0) {
            g.drawString(this.font, Component.translatable("gui.thechesspeadoor.army.miners", status.miners()), left + 18, ly + 27, white);
        }
        Component hint = status.pickaxes() == 0 ? Component.translatable("gui.thechesspeadoor.army.need_pickaxes")
                : status.swords() < status.total() ? Component.translatable("gui.thechesspeadoor.army.need_swords") : null;
        if (hint != null) g.drawCenteredString(this.font, hint, left + 128, top + 182, warn);
        super.render(g, mouseX, mouseY, partial);
    }

    private void renderCounts(GuiGraphics g, int mouseX, int mouseY, int white, int grey) {
        int[] counts = status.counts();
        for (int i = 0; i < KINDS.length; i++) {
            int n = i < counts.length ? counts[i] : 0;
            int sx = left + SLOT_X[i];
            g.drawCenteredString(this.font, "x" + n, sx + 10, top + 57, n > 0 ? white : grey);
            if (mouseX >= sx && mouseX < sx + 20 && mouseY >= top + 34 && mouseY < top + 54) {
                g.setTooltipForNextFrame(Component.translatable("gui.thechesspeadoor.army.kind." + KINDS[i], n), mouseX, mouseY);
            }
        }
    }

    private void renderPage2(GuiGraphics g, int mouseX, int mouseY, float partial, int white, int gold, int grey) {
        renderCounts(g, mouseX, mouseY, white, grey);
        Component flag = status.hasFlag()
                ? Component.translatable("gui.thechesspeadoor.army.flag", status.flag().getX(), status.flag().getY(), status.flag().getZ())
                : Component.translatable("gui.thechesspeadoor.army.flag.none");
        g.drawString(this.font, flag, left + 18, top + 72, status.hasFlag() ? white : grey);
        g.drawString(this.font, Component.translatable("gui.thechesspeadoor.army.territories", status.territoryTotal()), left + 18, top + 110, gold);
        if (status.territories().isEmpty()) {
            g.drawString(this.font, Component.translatable("gui.thechesspeadoor.army.territories.none"), left + 18, top + 123, grey);
        }
        for (int i = 0; i < status.territories().size() && i < 5; i++) {
            ModPayloads.TerritoryEntry t = status.territories().get(i);
            String kind = TERRITORY_KINDS[Math.max(0, Math.min(TERRITORY_KINDS.length - 1, t.kind()))];
            g.drawString(this.font, Component.translatable("gui.thechesspeadoor.territory." + kind).append(" " + t.pos().getX() + " " + t.pos().getZ()),
                    left + 18, top + 123 + i * 12, white);
        }
        super.render(g, mouseX, mouseY, partial);
    }
}
