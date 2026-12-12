package com.mrdavid.aichat;

import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.client.input.KeyInput;
import net.minecraft.text.OrderedText;
import net.minecraft.text.Text;
import org.lwjgl.glfw.GLFW;
import java.util.*;

public class AiChatScreen extends Screen {
    private int winX, winY, winWidth = 240, winHeight = 330;
    private boolean isDragging = false, isResizing = false, isWaiting = false, menuOpen = false;
    private int dragOffX, dragOffY, resStartX, resStartY, resStartW, resStartH, scroll = 0, ctxX = 0, ctxY = 0;
    private TextFieldWidget input, renameField;
    private String ctxChat = null, renamingChat = null;

    private static final List<Integer> BG = List.of(0xDC08080A, 0xDC12081C, 0xDC07111C, 0xDC071710, 0xDC1A0D0A, 0xD8E8ECF2);
    private static final List<Integer> BRD = List.of(0xAFFFFFFF, 0xCCB955FF, 0xCC33BBFF, 0xCC33EE88, 0xCCFF4444, 0xDDFFFFFF);
    private static final List<Integer> GLW = List.of(0x28FFFFFF, 0x33AA33FF, 0x332299FF, 0x3322CC66, 0x33FF2222, 0x44FFFFFF);
    private static final List<Integer> SW = List.of(0xFF10101C, 0xFF9933FF, 0xFF2299FF, 0xFF22CC77, 0xFFEE3333, 0xFFF2F5FA);

    public AiChatScreen() {
        super(Text.literal("MrDavid AI"));
        this.winX = AIConfigAndMemory.config.windowX;
        this.winY = AIConfigAndMemory.config.windowY;
    }

    @Override
    protected void init() {
        winWidth = Math.max(175, Math.min(winWidth, width)); winHeight = Math.max(100, Math.min(winHeight, height));
        winX = Math.max(0, Math.min(winX, width - winWidth)); winY = Math.max(0, Math.min(winY, height - winHeight));
        input = new TextFieldWidget(textRenderer, winX + 20, winY + winHeight - 24, Math.max(40, winWidth - 56), 16, Text.literal(""));
        input.setMaxLength(1000); input.setDrawsBackground(false); input.setPlaceholder(Text.literal("§7Написать сообщение..."));
        addDrawableChild(input);
        renameField = new TextFieldWidget(textRenderer, 0, 0, 110, 14, Text.literal(""));
        renameField.setMaxLength(32); renameField.setVisible(false);
        addDrawableChild(renameField);
        setInitialFocus(input);
    }

    private void rRect(DrawContext c, int x, int y, int w, int h, int r, int col) {
        if (w <= 0 || h <= 0) return;
        r = Math.min(r, Math.min(w / 2, h / 2));
        c.fill(x + r, y, x + w - r, y + h, col); c.fill(x, y + r, x + r, y + h - r, col); c.fill(x + w - r, y + r, x + w, y + h - r, col);
        for (int i = 0; i < r; i++) for (int j = 0; j < r; j++) {
            double dx = r - i - 0.5, dy = r - j - 0.5;
            if (dx * dx + dy * dy <= r * r) {
                c.fill(x + i, y + j, x + i + 1, y + j + 1, col); c.fill(x + w - i - 1, y + j, x + w - i, y + j + 1, col);
                c.fill(x + i, y + h - j - 1, x + i + 1, y + h - j, col); c.fill(x + w - i - 1, y + h - j - 1, x + w - i, y + h - j, col);
            }
        }
    }

    private void glass(DrawContext c, int x, int y, int w, int h, int r, int bg, int brd) { rRect(c, x - 1, y - 1, w + 2, h + 2, r + 1, brd); rRect(c, x, y, w, h, r, bg); }
    private void star(DrawContext c, int x, int y, int s, int col) { c.fill(x - s, y, x + s + 1, y + 1, col); c.fill(x, y - s, x + 1, y + s + 1, col); c.fill(x - 1, y - 1, x + 2, y + 2, 0xFFFFFFFF); }

    private void send() {
        if (isWaiting) return;
        String t = input.getText().trim();
        if (!t.isEmpty()) {
            input.setText(""); isWaiting = true; scroll = 0;
            AIConfigAndMemory.askAi(t).thenAccept(r -> { if (client != null) client.execute(() -> { isWaiting = false; scroll = 0; }); });
        }
    }

    @Override
    public void render(DrawContext c, int mx, int my, float d) {
        int th = Math.max(0, Math.min(5, AIConfigAndMemory.config.theme));
        boolean light = (th == 5);
        int txt = light ? 0xFF111115 : 0xFFFFFFFF;

        rRect(c, winX - 2, winY - 2, winWidth + 4, winHeight + 4, 14, GLW.get(th));
        glass(c, winX, winY, winWidth, winHeight, 12, BG.get(th), BRD.get(th));
        rRect(c, winX + 2, winY + 2, winWidth - 4, 26, 10, light ? 0x33FFFFFF : 0x1AFFFFFF);
        c.fill(winX + 8, winY + 28, winX + winWidth - 8, winY + 29, light ? 0x44000000 : 0x33FFFFFF);
        c.drawText(textRenderer, textRenderer.trimToWidth("MrDavid AI - " + AIConfigAndMemory.currentChat, winWidth - 82), winX + 10, winY + 10, txt, false);

        int mBtnX = winX + winWidth - 65, yBtn = winY + 6;
        glass(c, mBtnX, yBtn, 16, 16, 8, menuOpen ? 0x77FFFFFF : 0x28FFFFFF, BRD.get(th));
        c.drawText(textRenderer, "=", mBtnX + 5, yBtn + 4, txt, false);

        int cx = winX + winWidth - 44;
        glass(c, cx, yBtn, 16, 16, 8, (mx >= cx && mx <= cx + 16 && my >= yBtn && my <= yBtn + 16) ? 0x55FFFFFF : 0x28FFFFFF, BRD.get(th));
        c.drawText(textRenderer, "C", cx + 5, yBtn + 4, txt, false);

        int xx = winX + winWidth - 23;
        boolean hx = mx >= xx && mx <= xx + 16 && my >= yBtn && my <= yBtn + 16;
        rRect(c, xx - 1, yBtn - 1, 18, 18, 9, hx ? 0x99FF2E2E : 0x66FF1A1A);
        glass(c, xx, yBtn, 16, 16, 8, hx ? 0xFFFF2424 : 0xFFEB0000, 0xFFFFB3B3);
        c.drawText(textRenderer, "X", xx + 5, yBtn + 4, 0xFFFFFFFF, false);

        if (menuOpen) {
            input.setVisible(false);
            int x = winX + 10, y = winY + 35, w = winWidth - 20;
            c.drawText(textRenderer, "Цвет меню:", x, y, txt, false);
            for (int i = 0; i < 6; i++) glass(c, x + i * 22, y + 12, 17, 17, 8, SW.get(i), i == th ? 0xFFFFFFFF : 0x66888888);
            y += 36;
            glass(c, x, y, w, 18, 8, 0x33FFFFFF, BRD.get(th));
            c.drawText(textRenderer, "+ Новый чат", x + 8, y + 5, txt, false);
            y += 24;
            c.drawText(textRenderer, "Чаты (ЛКМ - открыть, ПКМ - меню):", x, y, 0xFFAAAAAA, false);
            y += 12;
            for (String name : new ArrayList<>(AIConfigAndMemory.chatNames)) {
                if (y + 18 > winY + winHeight - 12) break;
                boolean act = name.equals(AIConfigAndMemory.currentChat);
                glass(c, x, y, w, 17, 7, act ? 0x44FFFFFF : 0x1AFFFFFF, act ? BRD.get(th) : 0x44888888);
                if (name.equals(renamingChat)) { renameField.setX(x + 4); renameField.setY(y + 2); renameField.setWidth(w - 8); }
                else c.drawText(textRenderer, (act ? "> " : "") + name, x + 8, y + 5, txt, false);
                y += 20;
            }
        } else {
            input.setVisible(true); renameField.setVisible(false);
            int px = winX + 8, py = winY + winHeight - 33, pw = winWidth - 22;
            glass(c, px, py, pw, 23, 11, light ? 0xEEFFFFFF : 0xE6111115, input.isFocused() ? BRD.get(th) : 0x77888888);
            star(c, px + 10, py + 11, 3, 0xFFFFFFFF);
            int sx = px + pw - 20, sy = py + 3;
            glass(c, sx, sy, 17, 17, 8, (mx >= sx && mx <= sx + 17 && my >= sy && my <= sy + 17) ? 0x55FFFFFF : 0x2AFFFFFF, BRD.get(th));
            c.drawText(textRenderer, "^", sx + 6, sy + 4, txt, false);

            int top = winY + 34, bot = py - 6;
            c.enableScissor(winX + 8, top, winX + winWidth - 8, bot);
            List<OrderedText> lines = new ArrayList<>();
            for (AIConfigAndMemory.ChatMessage m : new ArrayList<>(AIConfigAndMemory.history)) {
                String p = m.role.equals("user") ? (light ? "§1Ты: §0" : "§bТы: §f") : (light ? "§2Давид ИИ: §0" : "§aДавид ИИ: §f");
                lines.addAll(textRenderer.wrapLines(Text.literal(p + m.content), Math.max(40, winWidth - 20)));
                lines.add(OrderedText.EMPTY);
            }
            if (isWaiting) lines.add(Text.literal("§7Думаю...").asOrderedText());
            int total = lines.size() * 10;
            scroll = Math.max(0, Math.min(scroll, Math.max(0, total - (bot - top))));
            int y = bot - total + scroll;
            for (OrderedText l : lines) { if (y + 10 >= top && y <= bot) c.drawText(textRenderer, l, winX + 10, y, txt, false); y += 10; }
            c.disableScissor();
            input.setX(px + 18); input.setY(py + 7); input.setWidth(Math.max(40, pw - 42));
        }

        int rx = winX + winWidth - 11, ry = winY + winHeight - 11;
        int gc = (isResizing || (mx >= winX + winWidth - 14 && my >= winY + winHeight - 14)) ? 0xBB888888 : 0x55888888;
        for (int i = 0; i < 6; i++) { c.fill(rx + 6 - i, ry + i, rx + 7 - i, ry + i + 1, gc); if (i < 4) c.fill(rx + 6 - i, ry + i + 2, rx + 7 - i, ry + i + 3, gc); }
        star(c, winX + 6, winY + 4, 2, 0xCCFFFFFF); star(c, winX + winWidth - 72, winY + 4, 3, 0xEEFFFFFF);
        super.render(c, mx, my, d);

        if (ctxChat != null && menuOpen) {
            glass(c, ctxX, ctxY, 84, 48, 8, 0xF5121218, 0xCCFFFFFF);
            List<String> opts = List.of("Открыть", "Переименовать", "Удалить");
            for (int i = 0; i < 3; i++) {
                int oy = ctxY + 3 + i * 14;
                if (mx >= ctxX && mx <= ctxX + 84 && my >= oy && my <= oy + 14) rRect(c, ctxX + 2, oy, 80, 14, 5, 0x44FFFFFF);
                c.drawText(textRenderer, opts.get(i), ctxX + 6, oy + 3, i == 2 ? 0xFFFF5555 : 0xFFFFFFFF, false);
            }
        }
    }
        @Override
    public boolean mouseClicked(Click click, boolean doubled) {
        double mx = click.x(), my = click.y(); int b = click.button();
        if (ctxChat != null && menuOpen) {
            if (mx >= ctxX && mx <= ctxX + 84 && my >= ctxY && my <= ctxY + 48) {
                int idx = (int) ((my - ctxY - 3) / 14);
                if (idx == 0) { AIConfigAndMemory.loadChat(ctxChat); menuOpen = false; }
                else if (idx == 1) { renamingChat = ctxChat; renameField.setText(ctxChat); renameField.setVisible(true); setFocused(renameField); }
                else if (idx == 2) AIConfigAndMemory.deleteChat(ctxChat);
                ctxChat = null; return true;
            }
            ctxChat = null;
        }

        if (b == 0) {
            if (mx >= winX + winWidth - 14 && mx <= winX + winWidth + 2 && my >= winY + winHeight - 14 && my <= winY + winHeight + 2) { isResizing = true; resStartX = (int) mx; resStartY = (int) my; resStartW = winWidth; resStartH = winHeight; return true; }
            if (mx >= winX + winWidth - 23 && mx <= winX + winWidth - 7 && my >= winY + 6 && my <= winY + 22) { close(); return true; }
            if (mx >= winX + winWidth - 44 && mx <= winX + winWidth - 28 && my >= winY + 6 && my <= winY + 22) { AIConfigAndMemory.clearHistory(); scroll = 0; return true; }
            if (mx >= winX + winWidth - 65 && mx <= winX + winWidth - 49 && my >= winY + 6 && my <= winY + 22) { menuOpen = !menuOpen; renamingChat = null; renameField.setVisible(false); return true; }
            if (mx >= winX && mx <= winX + winWidth && my >= winY && my <= winY + 28) { isDragging = true; dragOffX = (int) mx - winX; dragOffY = (int) my - winY; return true; }
        }

        if (menuOpen) {
            int x = winX + 10, y = winY + 47, w = winWidth - 20;
            if (b == 0 && my >= y && my <= y + 17) for (int i = 0; i < 6; i++) if (mx >= x + i * 22 && mx <= x + i * 22 + 17) { AIConfigAndMemory.config.theme = i; AIConfigAndMemory.saveConfig(); return true; }
            y += 24;
            if (b == 0 && mx >= x && mx <= x + w && my >= y && my <= y + 18) { AIConfigAndMemory.createChat(""); menuOpen = false; return true; }
            y += 36;
            for (String name : new ArrayList<>(AIConfigAndMemory.chatNames)) {
                if (mx >= x && mx <= x + w && my >= y && my <= y + 17) {
                    if (b == 0 && !name.equals(renamingChat)) { AIConfigAndMemory.loadChat(name); menuOpen = false; return true; }
                    if (b == 1) { ctxChat = name; ctxX = (int) mx; ctxY = (int) my; return true; }
                }
                y += 20;
            }
        } else if (b == 0) {
            int px = winX + 8, py = winY + winHeight - 33, pw = winWidth - 22;
            if (mx >= px + pw - 20 && mx <= px + pw - 3 && my >= py + 3 && my <= py + 20) { send(); return true; }
        }
        return super.mouseClicked(click, doubled);
    }

    @Override
    public boolean mouseDragged(Click click, double dx, double dy) {
        double mx = click.x(), my = click.y(); int b = click.button();
        if (b == 0) {
            if (isResizing) { winWidth = Math.max(175, Math.min(resStartW + ((int) mx - resStartX), width - winX)); winHeight = Math.max(100, Math.min(resStartH + ((int) my - resStartY), height - winY)); return true; }
            if (isDragging) { winX = Math.max(0, Math.min((int) mx - dragOffX, width - winWidth)); winY = Math.max(0, Math.min((int) my - dragOffY, height - winHeight)); return true; }
        }
        return super.mouseDragged(click, dx, dy);
    }

    @Override
    public boolean mouseReleased(Click click) {
        double mx = click.x(), my = click.y(); int b = click.button();
        if (b == 0) {
            if (isResizing) { isResizing = false; return true; }
            if (isDragging) { isDragging = false; AIConfigAndMemory.config.windowX = winX; AIConfigAndMemory.config.windowY = winY; AIConfigAndMemory.saveConfig(); return true; }
        }
        return super.mouseReleased(click);
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double ha, double va) {
        if (!menuOpen && mx >= winX && mx <= winX + winWidth && my >= winY && my <= winY + winHeight) { scroll += (int) (va * 15); return true; }
        return super.mouseScrolled(mx, my, ha, va);
    }

    @Override
    public boolean keyPressed(KeyInput keyInput) {
        int kc = keyInput.key(), sc = keyInput.scancode(), m = keyInput.modifiers();
        if (renamingChat != null && (kc == GLFW.GLFW_KEY_ENTER || kc == GLFW.GLFW_KEY_KP_ENTER)) { AIConfigAndMemory.renameChat(renamingChat, renameField.getText()); renamingChat = null; renameField.setVisible(false); return true; }
        if (!menuOpen && (kc == GLFW.GLFW_KEY_ENTER || kc == GLFW.GLFW_KEY_KP_ENTER) && !isWaiting) { send(); return true; }
        if (MrDavidAiClient.OPEN_CHAT_KEY.matchesKey(keyInput) && !input.isFocused() && !renameField.isFocused()) { close(); return true; }
        return super.keyPressed(keyInput);
    }

    @Override
    public void renderBackground(DrawContext c, int mx, int my, float d) {}
}
