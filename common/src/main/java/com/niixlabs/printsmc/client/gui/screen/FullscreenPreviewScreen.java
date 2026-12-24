package com.niixlabs.printsmc.client.gui.screen;

import com.mojang.blaze3d.platform.NativeImage;
import com.niixlabs.printsmc.client.gui.card.ScreenshotCard;
import com.niixlabs.printsmc.client.gui.util.Theme;
import com.niixlabs.printsmc.client.gui.widget.FlatButton;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import org.lwjgl.glfw.GLFW;

import java.io.InputStream;
import java.nio.file.Files;
import java.util.UUID;

public class FullscreenPreviewScreen extends Screen {
    private static final float MIN_ZOOM = 1.0F;
    private static final float MAX_ZOOM = 16.0F;
    private static final float ZOOM_STEP = 1.15F;
    private static final int MARGIN = 12;
    private static final int TOP_BAR_HEIGHT = 28;
    private static final int BOTTOM_BAR_HEIGHT = 20;

    private final Screen parent;
    private final ScreenshotCard card;

    private FlatButton closeButton;

    private ResourceLocation texture;
    private DynamicTexture dynamicTexture;
    private int srcW;
    private int srcH;
    private boolean smoothFilter = true;

    private float zoom = 1.0F;
    private double offsetX;
    private double offsetY;

    private int imgX;
    private int imgY;
    private int imgW;
    private int imgH;

    public FullscreenPreviewScreen(Screen parent, ScreenshotCard card) {
        super(Component.translatable("gui.printsmc.fullscreen.title"));
        this.parent = parent;
        this.card = card;
    }

    @Override
    protected void init() {
        Component closeText = Component.translatable("gui.printsmc.button.close");
        int closeW = FlatButton.widthFor(this.font, closeText);
        this.closeButton = new FlatButton(this.width - 8 - closeW, (TOP_BAR_HEIGHT - 20) / 2, closeW, 20,
                closeText, FlatButton.Style.NORMAL, this::onClose);
        this.addRenderableWidget(this.closeButton);

        if (this.texture == null) {
            loadFullResolutionTexture();
        }
    }

    private void loadFullResolutionTexture() {
        try (InputStream in = Files.newInputStream(this.card.getFile().toPath())) {
            NativeImage image = NativeImage.read(in);
            this.srcW = image.getWidth();
            this.srcH = image.getHeight();
            this.dynamicTexture = new DynamicTexture(image);
            this.dynamicTexture.setFilter(true, false);
            this.smoothFilter = true;
            this.texture = ResourceLocation.fromNamespaceAndPath("printsmc", "fullscreen_preview/" + UUID.randomUUID());
            Minecraft.getInstance().getTextureManager().register(this.texture, this.dynamicTexture);
        } catch (Exception e) {
            this.texture = null;
            this.dynamicTexture = null;
        }
    }

    private double centerX() {
        return this.width / 2.0;
    }

    private double centerY() {
        return TOP_BAR_HEIGHT + (this.height - TOP_BAR_HEIGHT - BOTTOM_BAR_HEIGHT) / 2.0;
    }

    private float fitScale() {
        int availW = this.width - MARGIN * 2;
        int availH = this.height - TOP_BAR_HEIGHT - BOTTOM_BAR_HEIGHT - MARGIN * 2;
        return Math.min((float) availW / this.srcW, (float) availH / this.srcH);
    }

    private void layoutImage() {
        float fit = fitScale();
        this.imgW = Math.max(1, Math.round(this.srcW * fit * this.zoom));
        this.imgH = Math.max(1, Math.round(this.srcH * fit * this.zoom));
        this.imgX = (int) (centerX() - this.imgW / 2.0 + this.offsetX);
        this.imgY = (int) (centerY() - this.imgH / 2.0 + this.offsetY);
    }

    @Override
    public void renderBackground(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        graphics.fill(0, 0, this.width, this.height, Theme.BG_SCREEN);
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        renderBackground(graphics, mouseX, mouseY, partialTick);

        double guiScale = Minecraft.getInstance().getWindow().getGuiScale();
        int percent = 0;

        if (this.texture != null) {
            layoutImage();
            percent = (int) Math.round(this.imgW * guiScale / this.srcW * 100.0);

            boolean wantSmooth = this.imgW * guiScale <= this.srcW;
            if (wantSmooth != this.smoothFilter) {
                this.dynamicTexture.setFilter(wantSmooth, false);
                this.smoothFilter = wantSmooth;
            }

            graphics.fill(this.imgX - 1, this.imgY - 1, this.imgX + this.imgW + 1, this.imgY + this.imgH + 1, Theme.BORDER);
            graphics.blit(this.texture, this.imgX, this.imgY, this.imgW, this.imgH, 0.0F, 0.0F, this.srcW, this.srcH, this.srcW, this.srcH);
        } else {
            graphics.drawCenteredString(this.font, Component.translatable("gui.printsmc.loading"),
                    this.width / 2, this.height / 2, Theme.TEXT_FAINT);
        }

        graphics.fill(0, 0, this.width, TOP_BAR_HEIGHT, Theme.BG_HEADER);
        graphics.fill(0, TOP_BAR_HEIGHT - 1, this.width, TOP_BAR_HEIGHT, Theme.BORDER);
        graphics.fill(0, this.height - BOTTOM_BAR_HEIGHT, this.width, this.height, Theme.BG_HEADER);
        graphics.fill(0, this.height - BOTTOM_BAR_HEIGHT, this.width, this.height - BOTTOM_BAR_HEIGHT + 1, Theme.BORDER);

        String info = this.card.getFile().getName();
        if (this.texture != null) {
            info += "  -  " + this.srcW + "x" + this.srcH;
        }
        int textY = (TOP_BAR_HEIGHT - 8) / 2;
        graphics.drawString(this.font, info, 12, textY, Theme.TEXT, false);

        if (this.texture != null) {
            String zoomText = percent + "%";
            int zoomX = this.width - 8 - FlatButton.widthFor(this.font, Component.translatable("gui.printsmc.button.close")) - 12 - this.font.width(zoomText);
            graphics.drawString(this.font, zoomText, zoomX, textY, Theme.TEXT_MUTED, false);
        }

        graphics.drawCenteredString(this.font, Component.translatable("gui.printsmc.fullscreen.hint"),
                this.width / 2, this.height - BOTTOM_BAR_HEIGHT + 6, Theme.TEXT_FAINT);

        this.closeButton.render(graphics, mouseX, mouseY, partialTick);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (scrollY == 0 || this.texture == null) {
            return false;
        }

        float oldZoom = this.zoom;
        float factor = scrollY > 0 ? ZOOM_STEP : 1.0F / ZOOM_STEP;
        this.zoom = Math.max(MIN_ZOOM, Math.min(MAX_ZOOM, this.zoom * factor));

        if (this.zoom == MIN_ZOOM) {
            this.offsetX = 0;
            this.offsetY = 0;
        } else {
            float ratio = this.zoom / oldZoom;
            double cx = centerX();
            double cy = centerY();
            this.offsetX = (mouseX - cx) - ((mouseX - cx) - this.offsetX) * ratio;
            this.offsetY = (mouseY - cy) - ((mouseY - cy) - this.offsetY) * ratio;
        }
        return true;
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double dragX, double dragY) {
        if (this.zoom > MIN_ZOOM && button == 0) {
            this.offsetX += dragX;
            this.offsetY += dragY;
            return true;
        }
        return super.mouseDragged(mouseX, mouseY, button, dragX, dragY);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (super.mouseClicked(mouseX, mouseY, button)) {
            return true;
        }
        boolean inside = mouseX >= this.imgX && mouseX <= this.imgX + this.imgW
                && mouseY >= this.imgY && mouseY <= this.imgY + this.imgH;
        if (!inside) {
            onClose();
        }
        return true;
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (keyCode == GLFW.GLFW_KEY_R) {
            this.zoom = 1.0F;
            this.offsetX = 0;
            this.offsetY = 0;
            return true;
        }
        if (keyCode == GLFW.GLFW_KEY_1 && this.texture != null) {
            double guiScale = Minecraft.getInstance().getWindow().getGuiScale();
            float target = (float) (1.0 / (guiScale * fitScale()));
            this.zoom = Math.max(MIN_ZOOM, Math.min(MAX_ZOOM, target));
            this.offsetX = 0;
            this.offsetY = 0;
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    @Override
    public void removed() {
        if (this.texture != null) {
            Minecraft.getInstance().getTextureManager().release(this.texture);
            this.texture = null;
            this.dynamicTexture = null;
        }
        super.removed();
    }

    @Override
    public void onClose() {
        this.minecraft.setScreen(this.parent);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}