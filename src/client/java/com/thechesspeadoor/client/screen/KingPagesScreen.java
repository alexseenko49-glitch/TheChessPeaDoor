package com.thechesspeadoor.client.screen;

import com.thechesspeadoor.TheChessPeaDoor;
import com.thechesspeadoor.entity.army.Intellect;
import com.thechesspeadoor.network.ModPayloads;
import com.thechesspeadoor.network.ModPayloads.KingAction;
import java.util.List;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.material.MapColor;

/**
 * v9 White King menu pages (ARCHITECTURE.md §59–§63): tabs «Армия / Комнаты / Интеллект / Карта / Город». The army tab
 * is the v7/v8 {@link ArmyCommandScreen}; this screen shows the other four. Uses {@code textures/gui/king_pages.png}
 * (256×200: tabs at y=4 h=14, list area (12,24,110,150), detail area (130,24,114,150), buttons row y=178) when present,
 * else draws a plain panel with the same layout.
 */
public class KingPagesScreen extends Screen {
    private static final Identifier TEXTURE = TheChessPeaDoor.id("textures/gui/king_pages.png");
    static final String[] TABS = {"army", "rooms", "intellect", "map", "city"};
    private static final String[] KINDS = {"pawn", "knight", "bishop", "rook", "queen", "king"};
    private static final String[] UPGRADES = {"houses", "forge", "farms", "guards"};
    private static final int W = 256, H = 200, LIST_X = 12, LIST_Y = 24, LIST_W = 110, LIST_H = 150, DET_X = 130, DET_W = 114, ROW = 12;
    private static final int[] TAB_X = {12, 59, 106, 153, 200};
    private static final int TAB_Y = 4, MAP_X = 131, MAP_Y = 25, MAP = 112;
    private static int selectedEntity = -1;
    private static int selectedUpgrade;

    private ModPayloads.KingPage data;
    private int left, top, scroll, refreshTicks;
    private Boolean hasTexture;

    public KingPagesScreen(ModPayloads.KingPage data) {
        super(Component.translatable("gui.thechesspeadoor.king.title"));
        this.data = data;
    }

    /** Receiver of {@code king_page}. */
    public static void onPage(ModPayloads.KingPage msg) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.screen instanceof KingPagesScreen s && s.data.kingId() == msg.kingId() && (msg.page() == s.data.page() || msg.open())) {
            if (msg.page() != s.data.page()) s.scroll = 0;
            s.data = msg;
            s.rebuildWidgets();
        } else if (msg.open()) {
            mc.setScreen(new KingPagesScreen(msg));
        }
    }

    static void sendAction(int kingId, int action, int entity, int arg) {
        ClientPlayNetworking.send(new KingAction(kingId, action, entity, arg));
    }

    private void send(int action, int entity, int arg) { sendAction(data.kingId(), action, entity, arg); }

    /** Adds the five tab buttons (shared with the army screen). */
    static void addTabs(Screen screen, java.util.function.Consumer<Button> add, int kingId, int left, int y, int current) {
        for (int i = 0; i < TABS.length; i++) {
            final int page = i;
            Button b = Button.builder(Component.translatable("gui.thechesspeadoor.king.tab." + TABS[i]), btn -> {
                if (page == KingAction.PAGE_ARMY) sendAction(kingId, KingAction.OPEN_ARMY, 0, 0);
                else sendAction(kingId, KingAction.PAGE, 0, page);
            }).bounds(left + 6 + i * 49, y, 48, 14).build();
            b.active = i != current;
            add.accept(b);
        }
    }

    private ModPayloads.MemberEntry selected() {
        for (ModPayloads.MemberEntry m : data.members()) if (m.entityId() == selectedEntity) return m;
        return data.members().isEmpty() ? null : data.members().get(0);
    }

    @Override
    protected void init() {
        left = (this.width - W) / 2;
        top = (this.height - H) / 2;
        // tabs: drawn + clicked by hand (texture layout: 44×14 at x=12,59,106,153,200, y=4)
        ModPayloads.MemberEntry sel = selected();
        int by = top + 178;
        switch (data.page()) {
            case KingAction.PAGE_ROOMS -> {
                Button bind = Button.builder(Component.translatable("gui.thechesspeadoor.rooms.bind"),
                                b -> { if (selected() != null) send(KingAction.ROOM_SELECT, selected().entityId(), 0); })
                        .bounds(left + 12, by, 114, 12).tooltip(Tooltip.create(Component.translatable("gui.thechesspeadoor.rooms.bind.tip"))).build();
                bind.active = sel != null;
                addRenderableWidget(bind);
                Button clear = Button.builder(Component.translatable("gui.thechesspeadoor.rooms.clear"),
                        b -> { if (selected() != null) send(KingAction.ROOM_CLEAR, selected().entityId(), 0); }).bounds(left + 130, by, 55, 12).build();
                clear.active = sel != null && sel.hasRoom();
                addRenderableWidget(clear);
            }
            case KingAction.PAGE_INTELLECT -> {
                Button up = Button.builder(Component.translatable("gui.thechesspeadoor.intellect.upgrade"),
                        b -> { if (selected() != null) send(KingAction.UPGRADE, selected().entityId(), 0); }).bounds(left + 130, by, 114, 12).build();
                up.active = sel != null && sel.intellect() < Intellect.MAX && sel.canUpgrade();
                addRenderableWidget(up);
            }
            case KingAction.PAGE_CITY -> {
                Button build = Button.builder(Component.translatable("gui.thechesspeadoor.city.build"), b -> send(KingAction.CITY_BUILD, 0, 0))
                        .bounds(left + 12, by, 55, 12).tooltip(Tooltip.create(Component.translatable("gui.thechesspeadoor.city.build.tip"))).build();
                build.active = data.best() >= 5 && data.cityState() == 0;
                addRenderableWidget(build);
                Button up = Button.builder(Component.translatable("gui.thechesspeadoor.city.upgrade"), b -> send(KingAction.CITY_UPGRADE, 0, selectedUpgrade))
                        .bounds(left + 71, by, 55, 12).tooltip(Tooltip.create(Component.translatable("gui.thechesspeadoor.city.upgrade.tip"))).build();
                up.active = data.cityState() == 2;
                addRenderableWidget(up);
                Button neg = Button.builder(Component.translatable("gui.thechesspeadoor.negotiation.button"), b -> send(KingAction.NEGOTIATE, 0, 0))
                        .bounds(left + 130, by, 114, 12).tooltip(Tooltip.create(Component.translatable("gui.thechesspeadoor.negotiation.tip"))).build();
                neg.active = data.best() >= 4;
                addRenderableWidget(neg);
            }
            default -> {}
        }
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent e, boolean doubleClick) {
        if (super.mouseClicked(e, doubleClick)) return true;
        int mx = (int) e.x() - left, my = (int) e.y() - top;
        if (my >= TAB_Y && my < TAB_Y + 14) {
            for (int i = 0; i < TABS.length; i++) {
                if (mx >= TAB_X[i] && mx < TAB_X[i] + 44 && i != data.page()) {
                    Minecraft.getInstance().getSoundManager().play(net.minecraft.client.resources.sounds.SimpleSoundInstance.forUI(
                            net.minecraft.sounds.SoundEvents.UI_BUTTON_CLICK, 1.0F));
                    if (i == KingAction.PAGE_ARMY) send(KingAction.OPEN_ARMY, 0, 0);
                    else send(KingAction.PAGE, 0, i);
                    return true;
                }
            }
        }
        if (mx >= LIST_X && mx < LIST_X + LIST_W && my >= LIST_Y && my < LIST_Y + LIST_H) {
            int row = (my - LIST_Y - 2) / ROW + scroll;
            if (data.page() == KingAction.PAGE_CITY) {
                if (row >= 0 && row < UPGRADES.length) { selectedUpgrade = row; return true; }
            } else if (data.page() != KingAction.PAGE_MAP && row >= 0 && row < data.members().size()) {
                selectedEntity = data.members().get(row).entityId();
                rebuildWidgets();
                return true;
            }
        }
        return false;
    }

    @Override
    public boolean mouseScrolled(double x, double y, double dx, double dy) {
        int max = Math.max(0, data.members().size() - LIST_H / ROW + 1);
        scroll = Math.max(0, Math.min(max, scroll - (int) Math.signum(dy)));
        return true;
    }

    @Override
    public void tick() {
        super.tick();
        if (++refreshTicks >= (data.page() == KingAction.PAGE_MAP ? 200 : 40)) {
            refreshTicks = 0;
            send(KingAction.PAGE, 0, data.page());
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
        g.fill(left, top, left + W, top + H, 0xF0201C18);
        for (int i = 0; i < W / 8; i++) {
            int c = (i % 2 == 0) ? 0xFFE8E0D0 : 0xFF2A2622;
            g.fill(left + i * 8, top + H - 4, left + i * 8 + 8, top + H, c);
        }
        g.fill(left + LIST_X, top + LIST_Y, left + LIST_X + LIST_W, top + LIST_Y + LIST_H, 0xC0100E0C);
        g.fill(left + DET_X, top + LIST_Y, left + DET_X + DET_W, top + LIST_Y + LIST_H, 0xC0100E0C);
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partial) {
        super.render(g, mouseX, mouseY, partial);
        int white = 0xFFF0E8D8, gold = 0xFFFFD060, grey = 0xFFB0A898, sel = 0x60FFD060;
        for (int i = 0; i < TABS.length; i++) {
            int x = left + TAB_X[i], y = top + TAB_Y;
            if (!hasTexture()) g.fill(x, y, x + 44, y + 14, i == data.page() ? 0xFF4A4238 : 0xFF2A2622);
            if (i == data.page()) g.fill(x + 1, y + 1, x + 43, y + 13, 0x40FBE07C);
            boolean hover = mouseX >= x && mouseX < x + 44 && mouseY >= y && mouseY < y + 14;
            g.drawCenteredString(this.font, Component.translatable("gui.thechesspeadoor.king.tab." + TABS[i]), x + 22, y + 3,
                    i == data.page() ? gold : hover ? white : grey);
        }
        switch (data.page()) {
            case KingAction.PAGE_MAP -> renderMap(g, white, grey);
            case KingAction.PAGE_CITY -> renderCity(g, white, gold, grey, sel);
            default -> renderMembers(g, mouseX, mouseY, white, gold, grey, sel);
        }
        if (!data.note().isEmpty()) g.drawCenteredString(this.font, Component.translatable(data.note()), left + 128, top + 166, gold);
    }

    private net.minecraft.network.chat.MutableComponent memberName(ModPayloads.MemberEntry m) {
        String kind = KINDS[Math.max(0, Math.min(5, m.kind()))];
        return Component.translatable("entity.thechesspeadoor.white_" + kind).append(" #" + m.shortId());
    }

    private void renderMembers(GuiGraphics g, int mouseX, int mouseY, int white, int gold, int grey, int selColor) {
        List<ModPayloads.MemberEntry> ms = data.members();
        ModPayloads.MemberEntry sel = selected();
        if (ms.isEmpty()) g.drawString(this.font, Component.translatable("gui.thechesspeadoor.king.no_members"), left + LIST_X + 3, top + LIST_Y + 4, grey);
        int rows = LIST_H / ROW - 1;
        for (int i = 0; i < rows && i + scroll < ms.size(); i++) {
            ModPayloads.MemberEntry m = ms.get(i + scroll);
            int y = top + LIST_Y + 2 + i * ROW;
            if (sel != null && m.entityId() == sel.entityId()) g.fill(left + LIST_X + 1, y - 1, left + LIST_X + LIST_W - 1, y + ROW - 2, selColor);
            String extra = data.page() == KingAction.PAGE_ROOMS ? (m.hasRoom() ? " ⌂" : "") : " L" + m.intellect();
            Component line = memberName(m).append(extra);
            g.drawString(this.font, this.font.plainSubstrByWidth(line.getString(), LIST_W - 6), left + LIST_X + 3, y, white);
        }
        if (sel == null) return;
        int x = left + DET_X + 4, y = top + LIST_Y + 4;
        int nx = data.page() == KingAction.PAGE_INTELLECT ? x + 20 : x;
        g.drawString(this.font, this.font.plainSubstrByWidth(memberName(sel).getString(), DET_W - 8 - (nx - x)), nx, y + 1, gold);
        y += 12;
        if (data.page() == KingAction.PAGE_ROOMS) {
            g.drawString(this.font, Component.translatable(sel.hasRoom() ? "gui.thechesspeadoor.rooms.has" : "gui.thechesspeadoor.rooms.none"), x, y, white);
            y += 12;
            if (sel.sleeping()) g.drawString(this.font, Component.translatable("gui.thechesspeadoor.rooms.sleeping"), x, y, grey);
            y += 14;
            g.drawWordWrap(this.font, Component.translatable("gui.thechesspeadoor.rooms.help"), x, y, DET_W - 8, grey);
            return;
        }
        // intellect
        Identifier icon = TheChessPeaDoor.id("textures/gui/intellect_" + sel.intellect() + ".png");
        if (Minecraft.getInstance().getResourceManager().getResource(icon).isPresent()) {
            g.blit(RenderPipelines.GUI_TEXTURED, icon, left + 135, top + 29, 0.0F, 0.0F, 16, 16, 16, 16);
        }
        g.drawString(this.font, Component.translatable("gui.thechesspeadoor.intellect.level", sel.intellect()), x, y, white);
        y += 10;
        g.drawWordWrap(this.font, Component.translatable("gui.thechesspeadoor.intellect.desc" + sel.intellect()), x, y, DET_W - 8, grey);
        y += 46;
        int next = sel.intellect() + 1;
        if (next > Intellect.MAX) {
            g.drawString(this.font, Component.translatable("gui.thechesspeadoor.intellect.max"), x, y, gold);
            return;
        }
        g.drawString(this.font, Component.translatable("gui.thechesspeadoor.intellect.cost", next), x, y, gold);
        y += 10;
        for (Intellect.Cost c : Intellect.costOf(next)) {
            g.renderItem(new net.minecraft.world.item.ItemStack(c.item()), x, y);
            g.drawString(this.font, "x" + c.count(), x + 18, y + 4, sel.canUpgrade() ? white : grey);
            y += 17;
        }
    }

    private void renderMap(GuiGraphics g, int white, int grey) {
        int mx = left + MAP_X, my = top + MAP_Y;
        g.fill(mx, my, mx + MAP, my + MAP, 0xFF1A1816);
        byte[] map = data.map();
        if (map.length == MAP * MAP) {
            for (int z = 0; z < MAP; z++) {
                int run = 0, runColor = 0;
                for (int x = 0; x <= MAP; x++) {
                    int c = x < MAP ? MapColor.getColorFromPackedId(map[z * MAP + x]) : 1;
                    if (c == 0) c = 0xFF1A1816;
                    if (x < MAP && (run == 0 || c == runColor)) { if (run == 0) runColor = c; run++; continue; }
                    g.fill(mx + x - run, my + z, mx + x, my + z + 1, runColor);
                    runColor = c;
                    run = 1;
                }
            }
        }
        for (ModPayloads.MapMarker m : data.markers()) {
            int color = switch (m.type()) { case 0 -> 0xFFFFFFFF; case 1 -> 0xFF101010; case 2 -> 0xFF909090; case 3 -> 0xFFFFD060; default -> 0xFF80E0FF; };
            int px = mx + Math.max(0, Math.min(MAP - 1, m.x())), pz = my + Math.max(0, Math.min(MAP - 1, m.z()));
            g.fill(px - 2, pz - 2, px + 3, pz + 3, m.type() == 1 ? 0xFFFFFFFF : 0xFF000000);
            g.fill(px - 1, pz - 1, px + 2, pz + 2, color);
        }
        int lx = left + LIST_X + 4, ly = top + LIST_Y + 4;
        g.drawString(this.font, Component.translatable("gui.thechesspeadoor.king.tab.map"), lx, ly, 0xFFFFD060);
        legend(g, lx, ly + 14, 0xFFFFFFFF, "gui.thechesspeadoor.map.own", white);
        legend(g, lx, ly + 26, 0xFF101010, "gui.thechesspeadoor.map.black", white);
        legend(g, lx, ly + 38, 0xFF909090, "gui.thechesspeadoor.map.grey", white);
        legend(g, lx, ly + 50, 0xFFFFD060, "gui.thechesspeadoor.map.king", white);
        legend(g, lx, ly + 62, 0xFF80E0FF, "gui.thechesspeadoor.map.city", white);
        int[] n = new int[5];
        for (ModPayloads.MapMarker m : data.markers()) if (m.type() >= 0 && m.type() < 5) n[m.type()]++;
        g.drawString(this.font, Component.translatable("gui.thechesspeadoor.map.count", n[0], n[1], n[2]), lx, ly + 80, grey);
        g.drawWordWrap(this.font, Component.translatable("gui.thechesspeadoor.map.scale", MAP / 2 * data.mapScale()), lx, ly + 94, LIST_W - 8, grey);
    }

    private void legend(GuiGraphics g, int x, int y, int color, String key, int text) {
        g.fill(x, y + 1, x + 6, y + 7, 0xFF000000 | (color == 0xFF101010 ? 0xFFFFFF : 0));
        g.fill(x + 1, y + 2, x + 5, y + 6, color);
        g.drawString(this.font, Component.translatable(key), x + 9, y, text);
    }

    private void renderCity(GuiGraphics g, int white, int gold, int grey, int selColor) {
        for (int i = 0; i < UPGRADES.length; i++) {
            int y = top + LIST_Y + 2 + i * ROW;
            if (i == selectedUpgrade) g.fill(left + LIST_X + 1, y - 1, left + LIST_X + LIST_W - 1, y + ROW - 2, selColor);
            int lvl = i < data.upgrades().length ? data.upgrades()[i] : 0;
            g.drawString(this.font, Component.translatable("gui.thechesspeadoor.city.up." + UPGRADES[i]).append(" " + lvl), left + LIST_X + 3, y, white);
        }
        g.drawWordWrap(this.font, Component.translatable("gui.thechesspeadoor.city.up." + UPGRADES[selectedUpgrade] + ".tip"),
                left + LIST_X + 3, top + LIST_Y + 56, LIST_W - 6, grey);
        int x = left + DET_X + 4, y = top + LIST_Y + 4;
        String state = switch (data.cityState()) { case 1 -> "building"; case 2 -> "built"; default -> "none"; };
        g.drawString(this.font, Component.translatable("gui.thechesspeadoor.city.state." + state), x, y, gold);
        y += 12;
        if (data.cityState() == 1) {
            g.drawString(this.font, Component.translatable("gui.thechesspeadoor.city.progress", data.cityProgress()), x, y, white);
            g.fill(x, y + 10, x + DET_W - 8, y + 14, 0xFF303030);
            g.fill(x, y + 10, x + (DET_W - 8) * data.cityProgress() / 100, y + 14, 0xFFFFD060);
            y += 18;
        }
        g.drawString(this.font, Component.translatable("gui.thechesspeadoor.city.best", data.best()), x, y, data.best() >= 5 ? white : grey);
        y += 12;
        if (data.best() < 5) {
            g.drawWordWrap(this.font, Component.translatable("gui.thechesspeadoor.city.need_l5"), x, y, DET_W - 8, grey);
            y += 30;
        }
        if (data.peaceDays() > 0) g.drawString(this.font, Component.translatable("gui.thechesspeadoor.negotiation.peace", data.peaceDays()), x, y, white);
    }
}
