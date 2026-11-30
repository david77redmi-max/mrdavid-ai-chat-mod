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
    private int winX;
    private int winY;
    private final int winWidth = 220;
    private final int winHeight = 330;
    private final int headerHeight = 22;
    private final int radius = 8;

    private boolean isDragging = false;
    private int dragOffsetX;
    private int dragOffsetY;

    private TextFieldWidget inputField;
    private boolean isWaitingResponse = false;
    private int scrollOffset = 0;

    public AiChatScreen() {
        super(Text.literal("MrDavid AI"));
        this.winX = AiConfigAndMemory.config.windowX;
        this.winY = AiConfigAndMemory.config.windowY;
    }

    @Override
    protected void init() {
        this.winX = Math.max(0, Math.min(this.winX, this.width - this.winWidth));
        this.winY = Math.max(0, Math.min(this.winY, this.height - this.winHeight));

        this.inputField = new TextFieldWidget(
                this.textRenderer,
                this.winX + 10,
                this.winY + this.winHeight - 25,
                this.winWidth - 20,
                18,
                Text.literal("Написать...")
        );
        this.inputField.setMaxLength(1000);
        this.inputField.setDrawsBackground(false);
        this.inputField.setPlaceholder(Text.literal("§7Напиши вопрос или команду..."));
        this.addDrawableChild(this.inputField);
        this.setInitialFocus(this.inputField);
    }

    private void fillRoundedRect(DrawContext ctx, int x, int y, int w, int h, int r, int color) {
        ctx.fill(x + r, y, x + w - r, y + h, color);
        ctx.fill(x, y + r, x + r, y + h - r, color);
        ctx.fill(x + w - r, y + r, x + w, y + h - r, color);

        for (int i = 0; i < r; i++) {
            for (int j = 0; j < r; j++) {
                double dx = r - i - 0.5;
                double dy = r - j - 0.5;
                if (dx * dx + dy * dy <= r * r) {
                    ctx.fill(x + i, y + j, x + i + 1, y + j + 1, color);
                    ctx.fill(x + w - i - 1, y + j, x + w - i, y + j + 1, color);
                    ctx.fill(x + i, y + h - j - 1, x + i + 1, y + h - j, color);
                    ctx.fill(x + w - i - 1, y + h - j - 1, x + w - i, y + h - j, color);
                }
            }
        }
    }

    private void fillTopRoundedRect(DrawContext ctx, int x, int y, int w, int h, int r, int color) {
        ctx.fill(x + r, y, x + w - r, y + h, color);
        ctx.fill(x, y + r, x + r, y + h, color);
        ctx.fill(x + w - r, y + r, x + w, y + h, color);

        for (int i = 0; i < r; i++) {
            for (int j = 0; j < r; j++) {
                double dx = r - i - 0.5;
                double dy = r - j - 0.5;
                if (dx * dx + dy * dy <= r * r) {
                    ctx.fill(x + i, y + j, x + i + 1, y + j + 1, color);
                    ctx.fill(x + w - i - 1, y + j, x + w - i, y + j + 1, color);
                }
            }
        }
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        fillRoundedRect(context, winX, winY, winWidth, winHeight, radius, 0xEA0B0B0B);

        fillTopRoundedRect(context, winX, winY, winWidth, headerHeight, radius, 0xFF2B2B2B);
        context.drawText(this.textRenderer, "MrDavid AI", winX + 9, winY + 7, 0xFFFFFFFF, false);

        int clearX = winX + winWidth - 38;
        int clearY = winY + 4;
        boolean hoverClear = mouseX >= clearX && mouseX <= clearX + 14 && mouseY >= clearY && mouseY <= clearY + 14;
        fillRoundedRect(context, clearX, clearY, 14, 14, 3, hoverClear ? 0xFF555555 : 0xFF3E3E3E);
        context.drawText(this.textRenderer, "C", clearX + 4, clearY + 3, 0xFFDDDDDD, false);

        int closeX = winX + winWidth - 20;
        int closeY = winY + 4;
        boolean hoverClose = mouseX >= closeX && mouseX <= closeX + 14 && mouseY >= closeY && mouseY <= closeY + 14;
        fillRoundedRect(context, closeX, closeY, 14, 14, 3, hoverClose ? 0xFFFF2A2A : 0xFFB81414);
        context.drawText(this.textRenderer, "X", closeX + 4, closeY + 3, 0xFFFFFFFF, false);

        int inputBoxX = winX + 6;
        int inputBoxY = winY + winHeight - 28;
        int inputBoxW = winWidth - 12;
        int inputBoxH = 22;
        fillRoundedRect(context, inputBoxX, inputBoxY, inputBoxW, inputBoxH, 5, this.inputField.isFocused() ? 0xFF333333 : 0xFF282828);

        int chatTop = winY + headerHeight + 5;
        int chatBottom = inputBoxY - 5;
        context.enableScissor(winX + 6, chatTop, winX + winWidth - 6, chatBottom);

        List<OrderedText> allLines = new ArrayList<>();
        for (AiConfigAndMemory.ChatMessage msg : AiConfigAndMemory.history) {
            String prefix = msg.role.equals("user") ? "§bТы: §f" : "§aДавид ИИ: §f";
            List<OrderedText> wrapped = this.textRenderer.wrapLines(Text.literal(prefix + msg.content), winWidth - 16);
            allLines.addAll(wrapped);
            allLines.add(OrderedText.EMPTY);
        }
        if (isWaitingResponse) {
            allLines.add(Text.literal("§7Думаю...").asOrderedText());
        }

        int lineHeight = 10;
        int totalHeight = allLines.size() * lineHeight;
        int visibleHeight = chatBottom - chatTop;
        int maxScroll = Math.max(0, totalHeight - visibleHeight);
        scrollOffset = Math.max(0, Math.min(scrollOffset, maxScroll));

        int startY = chatBottom - totalHeight + scrollOffset;
        for (OrderedText line : allLines) {
            if (startY + lineHeight >= chatTop && startY <= chatBottom) {
                context.drawText(this.textRenderer, line, winX + 8, startY, 0xFFFFFFFF, false);
            }
            startY += lineHeight;
        }

        context.disableScissor();

        this.inputField.setX(winX + 10);
        this.inputField.setY(winY + winHeight - 21);
        super.render(context, mouseX, mouseY, delta);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button == 0) {
            int closeX = winX + winWidth - 20;
            int closeY = winY + 4;
            if (mouseX >= closeX && mouseX <= closeX + 14 && mouseY >= closeY && mouseY <= closeY + 14) {
                this.close();
                return true;
            }

            int clearX = winX + winWidth - 38;
            int clearY = winY + 4;
            if (mouseX >= clearX && mouseX <= clearX + 14 && mouseY >= clearY && mouseY <= clearY + 14) {
                AiConfigAndMemory.clearHistory();
                scrollOffset = 0;
                return true;
            }

            if (mouseX >= winX && mouseX <= winX + winWidth && mouseY >= winY && mouseY <= winY + headerHeight) {
                this.isDragging = true;
                this.dragOffsetX = (int) mouseX - this.winX;
                this.dragOffsetY = (int) mouseY - this.winY;
                return true;
            }
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double deltaX, double deltaY) {
        if (this.isDragging && button == 0) {
            this.winX = (int) mouseX - this.dragOffsetX;
            this.winY = (int) mouseY - this.dragOffsetY;
            this.winX = Math.max(0, Math.min(this.winX, this.width - this.winWidth));
            this.winY = Math.max(0, Math.min(this.winY, this.height - this.winHeight));
            return true;
        }
        return super.mouseDragged(mouseX, mouseY, button, deltaX, deltaY);
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        if (button == 0 && this.isDragging) {
            this.isDragging = false;
            AiConfigAndMemory.config.windowX = this.winX;
            AiConfigAndMemory.config.windowY = this.winY;
            AiConfigAndMemory.saveConfig();
            return true;
        }
        return super.mouseReleased(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double horizontalAmount, double verticalAmount) {
        if (mouseX >= winX && mouseX <= winX + winWidth && mouseY >= winY && mouseY <= winY + winHeight) {
            scrollOffset += (int) (verticalAmount * 15);
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, horizontalAmount, verticalAmount);
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if ((keyCode == GLFW.GLFW_KEY_ENTER || keyCode == GLFW.GLFW_KEY_KP_ENTER) && !isWaitingResponse) {
            String text = this.inputField.getText().trim();
            if (!text.isEmpty()) {
                this.inputField.setText("");
                this.isWaitingResponse = true;
                this.scrollOffset = 0;

                AiConfigAndMemory.askAi(text).thenAccept(reply -> {
                    if (this.client != null) {
                        this.client.execute(() -> {
                            this.isWaitingResponse = false;
                            this.scrollOffset = 0;
                        });
                    }
                });
            }
            return true;
        }

        if (MrDavidAiClient.OPEN_CHAT_KEY.matchesKey(keyCode, scanCode) && !this.inputField.isFocused()) {
            this.close();
            return true;
        }

        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    @Override
    public boolean shouldPause() {
        return false;
    }
        @Override
    public void renderBackground(DrawContext context, int mouseX, int mouseY, float delta) {
    }
}
