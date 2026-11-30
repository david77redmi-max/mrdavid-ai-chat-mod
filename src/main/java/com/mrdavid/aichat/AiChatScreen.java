package com.mrdavid.aichat;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.text.OrderedText;
import net.minecraft.text.Text;
import org.lwjgl.glfw.GLFW;
import java.util.ArrayList;
import java.util.List;

public class AiChatScreen extends Screen {
    private int winX, winY, winWidth = 236, winHeight = 330;
    private boolean isDragging = false, isResizing = false, isWaiting = false;
    private int dragOffX, dragOffY, resStartX, resStartY, resStartW, resStartH, scroll = 0;
    private TextFieldWidget input;

    public AiChatScreen() {
        super(Text.literal("MrDavid AI"));
        this.winX = AiConfigAndMemory.config.windowX;
        this.winY = AiConfigAndMemory.config.windowY;
    }

    @Override
    protected void init() {
        winWidth = Math.max(150, Math.min(winWidth, width));
        winHeight = Math.max(140, Math.min(winHeight, height));
        winX = Math.max(0, Math.min(winX, width - winWidth));
        winY = Math.max(0, Math.min(winY, height - winHeight));
        input = new TextFieldWidget(textRenderer, winX + 26, winY + winHeight - 24, Math.max(40, winWidth - 56), 16, Text.literal(""));
        input.setMaxLength(1000);
        input.setDrawsBackground(false);
        input.setPlaceholder(Text.literal("§7Написать сообщение..."));
        addDrawableChild(input);
        setInitialFocus(input);
    }

    private void rRect(DrawContext c, int x, int y, int w, int h, int r, int col) {
        if (w <= 0 || h <= 0) return;
        r = Math.min(r, Math.min(w / 2, h / 2));
        c.fill(x + r, y, x + w - r, y + h, col);
        c.fill(x, y + r, x + r, y + h - r, col);
        c.fill(x + w - r, y + r, x + w, y + h - r, col);
        for (int i = 0; i < r; i++) {
            for (int j = 0; j < r; j++) {
                double dx = r - i - 0.5, dy = r - j - 0.5;
                if (dx * dx + dy * dy <= r * r) {
                    c.fill(x + i, y + j, x + i + 1, y + j + 1, col);
                    c.fill(x + w - i - 1, y + j, x + w - i, y + j + 1, col);
                    c.fill(x + i, y + h - j - 1, x + i + 1, y + h - j, col);
                    c.fill(x + w - i - 1, y + h - j - 1, x + w - i, y + h - j, col);
                }
            }
        }
    }

    private void glass(DrawContext c, int x, int y, int w, int h, int r, int bg, int brd) {
        rRect(c, x - 1, y - 1, w + 2, h + 2, r + 1, brd);
        rRect(c, x, y, w, h, r, bg);
    }

    private void star(DrawContext c, int x, int y, int s, int col) {
        c.fill(x - s, y, x + s + 1, y + 1, col);
        c.fill(x, y - s, x + 1, y + s + 1, col);
        c.fill(x - 1, y - 1, x + 2, y + 2, 0xFFFFFFFF);
    }

    private void send() {
        if (isWaiting) return;
        String t = input.getText().trim();
        if (!t.isEmpty()) {
            input.setText("");
            isWaiting = true;
            scroll = 0;
            AiConfigAndMemory.askAi(t).thenAccept(r -> {
                if (client != null) client.execute(() -> { isWaiting = false; scroll = 0; });
            });
        }
    }

    @Override
    public void render(DrawContext c, int mx, int my, float d) {
        rRect(c, winX - 2, winY - 2, winWidth + 4, winHeight + 4, 14, 0x26FFFFFF);
        glass(c, winX, winY, winWidth, winHeight, 12, 0xDC08080A, 0xAAFFFFFF);
        rRect(c, winX + 2, winY + 2, winWidth - 4, 26, 10, 0x1AFFFFFF);
        c.fill(winX + 8, winY + 28, winX + winWidth - 8, winY + 29, 0x33FFFFFF);
        c.drawText(textRenderer, "§fMrDavid AI", winX + 12, winY + 10, 0xFFFFFFFF, false);

        int cx = winX + winWidth - 44, cy = winY + 6;
        glass(c, cx, cy, 16, 16, 8, (mx >= cx && mx <= cx + 16 && my >= cy && my <= cy + 16) ? 0x55FFFFFF : 0x28FFFFFF, 0x88FFFFFF);
        c.drawText(textRenderer, "C", cx + 5, cy + 4, 0xFFEEEEEE, false);

        int xx = winX + winWidth - 23, xy = winY + 6;
        boolean hx = mx >= xx && mx <= xx + 16 && my >= xy && my <= xy + 16;
        rRect(c, xx - 1, xy - 1, 18, 18, 9, hx ? 0x99FF2E2E : 0x66FF1A1A);
        glass(c, xx, xy, 16, 16, 8, hx ? 0xFFFF2424 : 0xFFE60000, 0xFFFFB3B3);
        c.drawText(textRenderer, "X", xx + 5, xy + 4, 0xFFFFFFFF, false);

        int px = winX + 8, py = winY + winHeight - 33, pw = winWidth - 22;
        glass(c, px, py, pw, 23, 11, 0xE6111115, input.isFocused() ? 0xCCFFFFFF : 0x77FFFFFF);
        star(c, px + 10, py + 11, 3, 0xBBFFFFFF);

        int sx = px + pw - 20, sy = py + 3;
        glass(c, sx, sy, 17, 17, 8, (mx >= sx && mx <= sx + 17 && my >= sy && my <= sy + 17) ? 0x55FFFFFF : 0x2AFFFFFF, 0x99FFFFFF);
        c.drawText(textRenderer, ">", sx + 6, sy + 4, 0xFFFFFFFF, false);

        int rx = winX + winWidth - 11, ry = winY + winHeight - 11;
        int gc = (isResizing || (mx >= winX + winWidth - 14 && my >= winY + winHeight - 14)) ? 0xFFFFFFFF : 0x88FFFFFF;
        for (int i = 0; i < 6; i++) {
            c.fill(rx + 6 - i, ry + i, rx + 7 - i, ry + i + 1, gc);
            if (i < 4) c.fill(rx + 6 - i, ry + i + 2, rx + 7 - i, ry + i + 3, gc);
        }

        int top = winY + 34, bot = py - 6;
        c.enableScissor(winX + 8, top, winX + winWidth - 8, bot);
        List<OrderedText> lines = new ArrayList<>();
                for (AiConfigAndMemory.ChatMessage m : new ArrayList<>(AiConfigAndMemory.history)) {
            String p = m.role.equals("user") ? "§bТы: §f" : "§aДавид ИИ: §f";
            lines.addAll(textRenderer.wrapLines(Text.literal(p + m.content), Math.max(60, winWidth - 20)));
            lines.add(OrderedText.EMPTY);
        }
        if (isWaiting) lines.add(Text.literal("§7Думаю...").asOrderedText());

        int total = lines.size() * 10;
        scroll = Math.max(0, Math.min(scroll, Math.max(0, total - (bot - top))));
        int y = bot - total + scroll;
        for (OrderedText l : lines) {
            if (y + 10 >= top && y <= bot) c.drawText(textRenderer, l, winX + 10, y, 0xFFFFFFFF, false);
            y += 10;
        }
        c.disableScissor();

        star(c, winX + 6, winY + 6, 4, 0xCCFFFFFF);
        star(c, winX + winWidth - 52, winY, 4, 0xEEFFFFFF);
        star(c, winX + winWidth - 10, winY + Math.min(95, winHeight / 2), 3, 0xAAFFFFFF);

        input.setX(px + 18);
        input.setY(py + 7);
        input.setWidth(Math.max(40, pw - 42));
        super.render(c, mx, my, d);
    }

    @Override
    public boolean mouseClicked(double mx, double my, int b) {
        if (b == 0) {
            if (mx >= winX + winWidth - 14 && mx <= winX + winWidth + 2 && my >= winY + winHeight - 14 && my <= winY + winHeight + 2) {
                isResizing = true; resStartX = (int) mx; resStartY = (int) my; resStartW = winWidth; resStartH = winHeight; return true;
            }
            if (mx >= winX + winWidth - 23 && mx <= winX + winWidth - 7 && my >= winY + 6 && my <= winY + 22) { close(); return true; }
            if (mx >= winX + winWidth - 44 && mx <= winX + winWidth - 28 && my >= winY + 6 && my <= winY + 22) { AiConfigAndMemory.clearHistory(); scroll = 0; return true; }
            int px = winX + 8, py = winY + winHeight - 33, pw = winWidth - 22;
            if (mx >= px + pw - 20 && mx <= px + pw - 3 && my >= py + 3 && my <= py + 20) { send(); return true; }
            if (mx >= winX && mx <= winX + winWidth && my >= winY && my <= winY + 28) { isDragging = true; dragOffX = (int) mx - winX; dragOffY = (int) my - winY; return true; }
        }
        return super.mouseClicked(mx, my, b);
    }

    @Override
    public boolean mouseDragged(double mx, double my, int b, double dx, double dy) {
        if (b == 0) {
            if (isResizing) {
                winWidth = Math.max(150, Math.min(resStartW + ((int) mx - resStartX), width - winX));
                winHeight = Math.max(140, Math.min(resStartH + ((int) my - resStartY), height - winY));
                return true;
            }
            if (isDragging) {
                winX = Math.max(0, Math.min((int) mx - dragOffX, width - winWidth));
                winY = Math.max(0, Math.min((int) my - dragOffY, height - winHeight));
                return true;
            }
        }
        return super.mouseDragged(mx, my, b, dx, dy);
    }

    @Override
    public boolean mouseReleased(double mx, double my, int b) {
        if (b == 0) {
            if (isResizing) { isResizing = false; return true; }
            if (isDragging) { isDragging = false; AiConfigAndMemory.config.windowX = winX; AiConfigAndMemory.config.windowY = winY; AiConfigAndMemory.saveConfig(); return true; }
        }
        return super.mouseReleased(mx, my, b);
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double ha, double va) {
        if (mx >= winX && mx <= winX + winWidth && my >= winY && my <= winY + winHeight) { scroll += (int) (va * 15); return true; }
        return super.mouseScrolled(mx, my, ha, va);
    }

    @Override
    public boolean keyPressed(int kc, int sc, int m) {
        if ((kc == GLFW.GLFW_KEY_ENTER || kc == GLFW.GLFW_KEY_KP_ENTER) && !isWaiting) { send(); return true; }
        if (MrDavidAiClient.OPEN_CHAT_KEY.matchesKey(kc, sc) && !input.isFocused()) { close(); return true; }
        return super.keyPressed(kc, sc, m);
    }

    @Override
    public void renderBackground(DrawContext c, int mx, int my, float d) {}

    @Override
    public boolean shouldPause() { return false; }
}
