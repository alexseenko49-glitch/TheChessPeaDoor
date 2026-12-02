package com.thechesspeadoor.client.screen;

import com.thechesspeadoor.TheChessPeaDoor;
import com.thechesspeadoor.network.ModPayloads;
import com.thechesspeadoor.registry.ModSounds;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

/**
 * The lab keypad (ARCHITECTURE.md section 17): {@code textures/gui/keypad.png} 256x256, used 176x200.
 * Display window (24,16) 128x28; buttons 40x28 at columns x = 20, 68, 116 and rows y = 56, 92, 128, 164
 * (1 2 3 / 4 5 6 / 7 8 9 / C 0 OK); button sprites normal (0,208) and hover (40,208). Digits are drawn here.
 * The code is checked on the server ({@code keypad_code}); the reply ({@code keypad_result}) shows
 * ACCESS GRANTED / DENIED / LOCKED.
 */
public class KeypadScreen extends Screen {
    private static final Identifier TEXTURE = TheChessPeaDoor.id("textures/gui/keypad.png");
    private static final int W = 176, H = 200;
    private static final String[] LABELS = {"1", "2", "3", "4", "5", "6", "7", "8", "9", "C", "0", "OK"};
    private static final int MAX_DIGITS = 8;

    private final BlockPos pos;
    private String code = "";
    /** Client game time until which the keypad shows the lockout. */
    private long lockedUntil;
    private boolean solved;
    /** 0 none, 1 granted, 2 denied, 3 locked */
    private int message;
    private long messageUntil;
    private int left;
    private int top;

    public KeypadScreen(BlockPos pos, int lockedTicks, boolean solved) {
        super(Component.translatable("gui.thechesspeadoor.keypad.title"));
        this.pos = pos;
        this.solved = solved;
        this.lockedUntil = now() + lockedTicks;
        if (solved) {
            message = 1;
            messageUntil = Long.MAX_VALUE;
        }
    }

    public static void open(ModPayloads.KeypadOpen msg) {
        Minecraft.getInstance().setScreen(new KeypadScreen(msg.pos(), msg.lockedTicks(), msg.solved()));
    }

    public static void onResult(ModPayloads.KeypadResult msg) {
        if (Minecraft.getInstance().screen instanceof KeypadScreen ks && ks.pos.equals(msg.pos())) ks.result(msg);
    }

    private static long now() {
        Minecraft mc = Minecraft.getInstance();
        return mc.level != null ? mc.level.getGameTime() : 0L;
    }

    private void result(ModPayloads.KeypadResult msg) {
        code = "";
        switch (msg.result()) {
            case ModPayloads.KeypadResult.ACCEPTED -> {
                solved = true;
                message = 1;
                messageUntil = Long.MAX_VALUE;
            }
            case ModPayloads.KeypadResult.WRONG -> {
                message = 2;
                lockedUntil = now() + msg.lockedTicks();
                messageUntil = now() + 40;
            }
            default -> {
                message = 3;
                lockedUntil = now() + msg.lockedTicks();
                messageUntil = now() + 30;
            }
        }
    }

    @Override
    protected void init() {
        left = (this.width - W) / 2;
        top = (this.height - H) / 2;
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    private int buttonAt(double mx, double my) {
        for (int i = 0; i < 12; i++) {
            int bx = left + 20 + (i % 3) * 48, by = top + 56 + (i / 3) * 36;
            if (mx >= bx && mx < bx + 40 && my >= by && my < by + 28) return i;
        }
        return -1;
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partial) {
        super.render(g, mouseX, mouseY, partial);
        g.blit(RenderPipelines.GUI_TEXTURED, TEXTURE, left, top, 0.0F, 0.0F, W, H, 256, 256);
        int hover = buttonAt(mouseX, mouseY);
        for (int i = 0; i < 12; i++) {
            int bx = left + 20 + (i % 3) * 48, by = top + 56 + (i / 3) * 36;
            g.blit(RenderPipelines.GUI_TEXTURED, TEXTURE, bx, by, hover == i ? 40.0F : 0.0F, 208.0F, 40, 28, 256, 256);
            int color = i == 9 ? 0xFFFF6060 : i == 11 ? 0xFF60FF60 : 0xFFE0E0E0;
            g.drawCenteredString(this.font, LABELS[i], bx + 20, by + 10, color);
        }
        // display
        String text;
        int color;
        long t = now();
        boolean locked = t < lockedUntil && !solved;
        if (message == 1 || solved) {
            text = Component.translatable("gui.thechesspeadoor.keypad.granted").getString();
            color = 0xFF40FF60;
        } else if (message == 2 && t < messageUntil) {
            text = Component.translatable("gui.thechesspeadoor.keypad.denied").getString();
            color = (t / 4) % 2 == 0 ? 0xFFFF3030 : 0xFF801010;
        } else if (locked) {
            long s = (lockedUntil - t + 19) / 20;
            text = Component.translatable("gui.thechesspeadoor.keypad.locked", s).getString();
            color = 0xFFFF8030;
        } else {
            String shown = code.isEmpty() ? "_" : code;
            text = shown + ((t / 10) % 2 == 0 && code.length() < MAX_DIGITS ? "|" : "");
            color = 0xFF60FF90;
        }
        int dx = left + 24 + 64, dy = top + 16 + 10;
        g.drawCenteredString(this.font, text, dx, dy, color);
        g.drawCenteredString(this.font, this.title, left + W / 2, top + 4, 0xFFB0B0B0);
    }

    private void press(int i) {
        if (solved) {
            onClose();
            return;
        }
        if (now() < lockedUntil) {
            click(ModSounds.KEYPAD_ERROR);
            return;
        }
        if (i == 9) {
            code = "";
            message = 0;
            click(ModSounds.KEYPAD_BEEP);
        } else if (i == 11) {
            if (!code.isEmpty()) {
                ClientPlayNetworking.send(new ModPayloads.KeypadCode(pos, code));
                click(ModSounds.KEYPAD_BEEP);
            }
        } else if (code.length() < MAX_DIGITS) {
            code += LABELS[i];
            message = 0;
            click(ModSounds.KEYPAD_BEEP);
        }
    }

    private void click(net.minecraft.sounds.SoundEvent sound) {
        Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(sound, 1.0F));
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (event.button() == 0) {
            int b = buttonAt(event.x(), event.y());
            if (b >= 0) {
                press(b);
                return true;
            }
        }
        return super.mouseClicked(event, doubleClick);
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        int key = event.key();
        if (key >= 48 && key <= 57) { // 0-9
            int d = key - 48;
            press(d == 0 ? 10 : d - 1);
            return true;
        }
        if (key >= 320 && key <= 329) { // keypad 0-9
            int d = key - 320;
            press(d == 0 ? 10 : d - 1);
            return true;
        }
        if (key == 257 || key == 335) { // enter
            press(11);
            return true;
        }
        if (key == 259) { // backspace
            if (!code.isEmpty()) code = code.substring(0, code.length() - 1);
            return true;
        }
        return super.keyPressed(event);
    }
}
