package com.niixlabs.printsmc.client.gui.screen;

import com.mojang.blaze3d.platform.NativeImage;
import com.niixlabs.printsmc.client.gui.card.ScreenshotCard;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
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
    private static final int FOOTER_HEIGHT = 20;

    private final Screen parent;
    private final ScreenshotCard card;

    private Button closeButton;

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
        this.closeButton = Button.builder(Component.translatable("gui.printsmc.button.close"), b -> onClose())
                .bounds(this.width - 76, 8, 68, 20)
                .build();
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

    @Override
    public void renderBackground(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        graphics.fill(0, 0, this.width, this.height, 0xF0000000);
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        renderBackground(graphics, mouseX, mouseY, partialTick);

        if (this.texture != null) {
            int availW = this.width - MARGIN * 2;
            int availH = this.height - MARGIN * 2 - FOOTER_HEIGHT;

            float fit = Math.min((float) availW / this.srcW, (float) availH / this.srcH);
            this.imgW = Math.max(1, Math.round(this.srcW * fit * this.zoom));
            this.imgH = Math.max(1, Math.round(this.srcH * fit * this.zoom));
            this.imgX = (int) ((this.width - this.imgW) / 2.0 + this.offsetX);
            this.imgY = (int) ((MARGIN + availH / 2.0) - this.imgH / 2.0 + this.offsetY);

            double guiScale = Minecraft.getInstance().getWindow().getGuiScale();
            boolean wantSmooth = this.imgW * guiScale <= this.srcW;
            if (wantSmooth != this.smoothFilter) {
                this.dynamicTexture.setFilter(wantSmooth, false);
                this.smoothFilter = wantSmooth;
            }

            graphics.enableScissor(0, 0, this.width, this.height - FOOTER_HEIGHT);
            graphics.fill(this.imgX - 1, this.imgY - 1, this.imgX + this.imgW + 1, this.imgY + this.imgH + 1, 0xFF00AAFF);
            graphics.blit(this.texture, this.imgX, this.imgY, this.imgW, this.imgH, 0.0F, 0.0F, this.srcW, this.srcH, this.srcW, this.srcH);
            graphics.disableScissor();
        } else {
            graphics.drawCenteredString(this.font, Component.translatable("gui.printsmc.loading"),
                    this.width / 2, this.height / 2, 0xFFAAAAAA);
        }

        String info = this.card.getFile().getName() + "  •  " + this.srcW + "x" + this.srcH
                + "  •  " + Math.round(this.zoom * 100) + "%";
        graphics.drawCenteredString(this.font, info, this.width / 2, this.height - 14, 0xFFDDDDDD);
        graphics.drawString(this.font, Component.translatable("gui.printsmc.fullscreen.hint"), 8, 14, 0xFF888888, false);

        this.closeButton.render(graphics, mouseX, mouseY, partialTick);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (scrollY == 0) {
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
            double cx = this.width / 2.0;
            double cy = this.height / 2.0;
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