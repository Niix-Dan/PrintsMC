package com.niixlabs.printsmc.client.gui.util;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;

public final class Theme {
    public static final int BG_SCREEN = 0xFF0F0F11;
    public static final int BG_HEADER = 0xFF17171A;
    public static final int BG_PANEL = 0xFF1B1B1F;
    public static final int BG_FIELD = 0xFF232328;
    public static final int BG_FIELD_HOVER = 0xFF2C2C32;
    public static final int BG_PLACEHOLDER = 0xFF151517;

    public static final int BORDER = 0xFF2D2D33;
    public static final int BORDER_STRONG = 0xFF44444C;

    public static final int ACCENT = 0xFF60A5FA;
    public static final int ACCENT_HOVER = 0xFF93C5FD;

    public static final int DANGER = 0xFFD9534C;
    public static final int DANGER_HOVER = 0xFFE86A63;
    public static final int SUCCESS = 0xE0229A63;

    public static final int TEXT = 0xFFE6E6E9;
    public static final int TEXT_MUTED = 0xFF9B9BA4;
    public static final int TEXT_FAINT = 0xFF686870;

    private Theme() {}

    public static int invertRgb(int argb) {
        return (argb & 0xFF000000) | (~argb & 0x00FFFFFF);
    }

    public static int contrastText(int argb) {
        double r = ((argb >> 16) & 0xFF) / 255.0;
        double g = ((argb >> 8) & 0xFF) / 255.0;
        double b = (argb & 0xFF) / 255.0;
        double luma = 0.2126 * r + 0.7152 * g + 0.0722 * b;
        return luma > 0.55 ? 0xFF0B1220 : 0xFFFFFFFF;
    }

    public static void shadow(GuiGraphics graphics, int x, int y, int w, int h) {
        graphics.fill(x - 2, y - 1, x + w + 2, y + h + 4, 0x22000000);
        graphics.fill(x - 1, y, x + w + 1, y + h + 2, 0x33000000);
    }

    public static void hLine(GuiGraphics graphics, int x, int y, int w, int color) {
        graphics.fill(x, y, x + w, y + 1, color);
    }

    public static String ellipsize(Font font, String text, int maxWidth) {
        if (font.width(text) <= maxWidth) {
            return text;
        }
        String ellipsis = "...";
        int available = maxWidth - font.width(ellipsis);
        if (available <= 0) {
            return ellipsis;
        }
        return font.plainSubstrByWidth(text, available) + ellipsis;
    }

    public static void renderSlider(GuiGraphics graphics, int x, int y, int w, int h, double value, Component label, boolean hovered) {
        Font font = Minecraft.getInstance().font;
        double clamped = Mth.clamp(value, 0.0, 1.0);

        graphics.fill(x, y, x + w, y + h, hovered ? BG_FIELD_HOVER : BG_FIELD);
        graphics.renderOutline(x, y, w, h, hovered ? BORDER_STRONG : BORDER);

        int innerX = x + 1;
        int innerW = Math.max(0, w - 2);
        int fillW = (int) Math.round(innerW * clamped);
        if (fillW > 0) {
            int fillColor = (hovered ? ACCENT_HOVER : ACCENT) & 0x44FFFFFF;
            graphics.fill(innerX, y + 1, innerX + fillW, y + h - 1, fillColor);
        }

        int thumbW = 4;
        int travel = Math.max(0, innerW - thumbW);
        int thumbX = innerX + (int) Math.round(travel * clamped);
        graphics.fill(thumbX, y + 1, thumbX + thumbW, y + h - 1, hovered ? ACCENT_HOVER : ACCENT);

        graphics.drawCenteredString(font, label, x + w / 2, y + (h - 8) / 2, TEXT);
    }
}