package com.niixlabs.printsmc.client.gui.widget;

import com.niixlabs.printsmc.client.gui.util.Theme;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.network.chat.Component;

public class FlatButton extends AbstractButton {
    public enum Style { NORMAL, PRIMARY, DANGER, GHOST }

    private final Style style;
    private final Runnable action;
    private boolean highlighted;

    public FlatButton(int x, int y, int width, int height, Component message, Style style, Runnable action) {
        super(x, y, width, height, message);
        this.style = style;
        this.action = action;
    }

    public static int widthFor(Font font, Component text) {
        return Math.max(48, font.width(text) + 20);
    }

    public void setHighlighted(boolean highlighted) {
        this.highlighted = highlighted;
    }

    @Override
    public void onPress() {
        this.action.run();
    }

    @Override
    public void renderWidget(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        boolean hover = this.active && this.isHoveredOrFocused();

        int background = Theme.BG_FIELD;
        int border = Theme.BORDER;
        int text = Theme.TEXT;

        switch (this.style) {
            case PRIMARY -> {
                if (this.highlighted) {
                    background = hover ? Theme.ACCENT_HOVER : Theme.ACCENT;
                    border = background;
                    text = Theme.contrastText(background); // fica escuro em azul claro pra não estourar
                } else {
                    background = hover ? 0xFF223347 : Theme.BG_FIELD;
                    border = hover ? Theme.ACCENT_HOVER : 0xFF3B5D82;
                    text = hover ? Theme.ACCENT_HOVER : Theme.ACCENT;
                }
            }
            case DANGER -> {
                if (this.highlighted) {
                    background = hover ? Theme.DANGER_HOVER : Theme.DANGER;
                    border = background;
                    text = Theme.contrastText(background);
                } else {
                    background = hover ? 0xFF3A2120 : Theme.BG_FIELD;
                    border = hover ? Theme.DANGER : 0xFF5E2D2B;
                    text = 0xFFE87A73;
                }
            }
            case GHOST -> {
                background = hover ? 0x28FFFFFF : 0x00000000;
                border = 0;
                text = hover ? Theme.TEXT : Theme.TEXT_MUTED;
            }
            default -> {
                background = hover ? Theme.BG_FIELD_HOVER : Theme.BG_FIELD;
                border = hover ? Theme.BORDER_STRONG : Theme.BORDER;
                text = Theme.contrastText(background);
            }
        }

        if (!this.active) {
            background = this.style == Style.GHOST ? 0x00000000 : Theme.BG_PANEL;
            border = this.style == Style.GHOST ? 0 : Theme.BORDER;
            text = Theme.TEXT_FAINT;
        }

        int x = this.getX();
        int y = this.getY();
        graphics.fill(x, y, x + this.getWidth(), y + this.getHeight(), background);
        if ((border >>> 24) != 0) {
            graphics.renderOutline(x, y, this.getWidth(), this.getHeight(), border);
        }

        Font font = Minecraft.getInstance().font;
        String label = Theme.ellipsize(font, this.getMessage().getString(), Math.max(1, this.getWidth() - 8));
        graphics.drawCenteredString(
                font,
                label,
                x + this.getWidth() / 2,
                y + (this.getHeight() - 8) / 2,
                text
        );
    }

    @Override
    protected void updateWidgetNarration(NarrationElementOutput narrationElementOutput) {
    }
}