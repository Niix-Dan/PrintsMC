package com.niixlabs.printsmc.client.gui.screen;

import com.mojang.blaze3d.platform.InputConstants;
import com.niixlabs.printsmc.client.gui.card.ScreenshotCard;
import com.niixlabs.printsmc.client.gui.util.PrintsMcUploader;
import com.niixlabs.printsmc.client.gui.util.Theme;
import com.niixlabs.printsmc.client.gui.widget.ExpirationSlider;
import com.niixlabs.printsmc.client.gui.widget.FlatButton;
import com.niixlabs.printsmc.config.ModConfig;
import net.minecraft.ChatFormatting;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

import java.io.File;
import java.nio.file.Files;
import java.util.List;
import java.util.function.Consumer;

public class PreviewModal {
    private static final int MODAL_WIDTH = 480;
    private static final int MODAL_HEIGHT = 268;
    private static final int PADDING = 14;
    private static final int HEADER_HEIGHT = 28;
    private static final int FOOTER_HEIGHT = 38;
    private static final int PREVIEW_WIDTH = 250;
    private static final int PREVIEW_HEIGHT = 140;
    private static final int COLUMN_GAP = 18;
    private static final int CONTROL_HEIGHT = 20;
    private static final int BUTTON_GAP = 6;
    private static final int DETAIL_LABEL_WIDTH = 62;
    private static final long DELETE_CONFIRM_MS = 3000L;

    private final Font font;
    private final int screenWidth;
    private final int screenHeight;
    private final ScreenshotCard card;
    private final Consumer<String> statusCallback;
    private final Runnable onListChanged;
    private final Runnable onClose;

    private final int modalX;
    private final int modalY;
    private final int previewX;
    private final int previewY;
    private final int infoX;
    private final int infoWidth;
    private final int bottomRowY;

    private final Component deleteText = Component.translatable("gui.printsmc.button.delete");
    private final Component deleteConfirmText = Component.translatable("gui.printsmc.button.delete_confirm");
    private long deleteArmedUntil;

    private final EditBox renameBox;
    private final FlatButton renameButton;
    private final FlatButton fullscreenButton;
    private final FlatButton viewButton;
    private final FlatButton copyImageButton;
    private final FlatButton deleteButton;
    private final FlatButton closeButton;
    private final ExpirationSlider expirationSlider;
    private final FlatButton uploadButton;

    public PreviewModal(
            Font font,
            int screenWidth,
            int screenHeight,
            ScreenshotCard card,
            Consumer<String> statusCallback,
            Runnable onListChanged,
            Runnable onClose
    ) {
        this.font = font;
        this.screenWidth = screenWidth;
        this.screenHeight = screenHeight;
        this.card = card;
        this.statusCallback = statusCallback;
        this.onListChanged = onListChanged;
        this.onClose = onClose;

        this.modalX = (screenWidth - MODAL_WIDTH) / 2;
        this.modalY = (screenHeight - MODAL_HEIGHT) / 2;
        this.previewX = this.modalX + PADDING;
        this.previewY = this.modalY + HEADER_HEIGHT + 12;
        this.infoX = this.previewX + PREVIEW_WIDTH + COLUMN_GAP;
        this.infoWidth = this.modalX + MODAL_WIDTH - PADDING - this.infoX;
        this.bottomRowY = this.previewY + PREVIEW_HEIGHT + 18;

        int footerY = this.modalY + MODAL_HEIGHT - FOOTER_HEIGHT + 9;

        Component renameText = Component.translatable("gui.printsmc.button.rename");
        int renameButtonW = FlatButton.widthFor(font, renameText);
        int renameBoxW = this.infoWidth - renameButtonW - 4;

        this.renameBox = new EditBox(font, this.infoX, this.bottomRowY, renameBoxW, CONTROL_HEIGHT, Component.empty());
        this.renameBox.setMaxLength(50);
        this.renameBox.setValue(stripExtension(card.getFile().getName()));

        this.renameButton = new FlatButton(this.infoX + renameBoxW + 4, this.bottomRowY, renameButtonW, CONTROL_HEIGHT,
                renameText, FlatButton.Style.NORMAL, this::submitRename);

        int x = this.modalX + PADDING;

        Component fullscreenText = Component.translatable("gui.printsmc.button.fullscreen");
        int fullscreenW = FlatButton.widthFor(font, fullscreenText);
        this.fullscreenButton = new FlatButton(x, footerY, fullscreenW, CONTROL_HEIGHT,
                fullscreenText, FlatButton.Style.PRIMARY, this::openFullscreen);
        x += fullscreenW + BUTTON_GAP;

        Component openText = Component.translatable("gui.printsmc.button.open_file");
        int openW = FlatButton.widthFor(font, openText);
        this.viewButton = new FlatButton(x, footerY, openW, CONTROL_HEIGHT,
                openText, FlatButton.Style.NORMAL, () -> Util.getPlatform().openFile(card.getFile()));
        x += openW + BUTTON_GAP;

        Component copyText = Component.translatable("gui.printsmc.button.copy_image");
        int copyW = FlatButton.widthFor(font, copyText);
        this.copyImageButton = new FlatButton(x, footerY, copyW, CONTROL_HEIGHT,
                copyText, FlatButton.Style.NORMAL, card::copyImageToSystemClipboard);

        int deleteW = Math.max(FlatButton.widthFor(font, this.deleteText), FlatButton.widthFor(font, this.deleteConfirmText));
        this.deleteButton = new FlatButton(this.modalX + MODAL_WIDTH - PADDING - deleteW, footerY, deleteW, CONTROL_HEIGHT,
                this.deleteText, FlatButton.Style.DANGER, this::onDeleteClicked);

        this.closeButton = new FlatButton(this.modalX + MODAL_WIDTH - 30, this.modalY + 5, 22, 18,
                Component.literal("X"), FlatButton.Style.GHOST, onClose);

        this.expirationSlider = new ExpirationSlider(this.previewX, this.bottomRowY, 128, CONTROL_HEIGHT);

        this.uploadButton = new FlatButton(this.previewX + 134, this.bottomRowY, PREVIEW_WIDTH - 134, CONTROL_HEIGHT,
                Component.translatable("gui.printsmc.button.upload"), FlatButton.Style.PRIMARY, this::handleUploadClick);
    }

    public File getFile() {
        return this.card.getFile();
    }

    public ScreenshotCard getCard() {
        return this.card;
    }

    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        graphics.pose().pushPose();
        graphics.pose().translate(0.0F, 0.0F, 500.0F);

        graphics.fill(0, 0, this.screenWidth, this.screenHeight, 0xB8000000);

        Theme.shadow(graphics, this.modalX, this.modalY, MODAL_WIDTH, MODAL_HEIGHT);
        graphics.fill(this.modalX, this.modalY, this.modalX + MODAL_WIDTH, this.modalY + MODAL_HEIGHT, Theme.BG_PANEL);
        graphics.fill(this.modalX + 1, this.modalY + 1, this.modalX + MODAL_WIDTH - 1, this.modalY + HEADER_HEIGHT, Theme.BG_HEADER);
        graphics.fill(this.modalX + 1, this.modalY + MODAL_HEIGHT - FOOTER_HEIGHT, this.modalX + MODAL_WIDTH - 1, this.modalY + MODAL_HEIGHT - 1, Theme.BG_HEADER);
        Theme.hLine(graphics, this.modalX + 1, this.modalY + HEADER_HEIGHT, MODAL_WIDTH - 2, Theme.BORDER);
        Theme.hLine(graphics, this.modalX + 1, this.modalY + MODAL_HEIGHT - FOOTER_HEIGHT, MODAL_WIDTH - 2, Theme.BORDER);
        graphics.renderOutline(this.modalX, this.modalY, MODAL_WIDTH, MODAL_HEIGHT, Theme.BORDER_STRONG);

        String title = Theme.ellipsize(this.font, this.card.getFile().getName(), MODAL_WIDTH - PADDING * 2 - 34);
        graphics.drawString(this.font, title, this.modalX + PADDING, this.modalY + (HEADER_HEIGHT - 8) / 2, Theme.TEXT, false);

        renderPreview(graphics, mouseX, mouseY);
        renderDetails(graphics);

        graphics.drawString(this.font, Component.translatable("gui.printsmc.modal.rename"),
                this.infoX, this.bottomRowY - 12, Theme.TEXT_MUTED, false);
        this.renameBox.render(graphics, mouseX, mouseY, partialTick);
        this.renameButton.render(graphics, mouseX, mouseY, partialTick);

        syncDeleteButton();
        this.fullscreenButton.render(graphics, mouseX, mouseY, partialTick);
        this.viewButton.render(graphics, mouseX, mouseY, partialTick);
        this.copyImageButton.render(graphics, mouseX, mouseY, partialTick);
        this.deleteButton.render(graphics, mouseX, mouseY, partialTick);
        this.closeButton.render(graphics, mouseX, mouseY, partialTick);

        if (ModConfig.screenshotUploadEnabled) {
            syncUploadButtonState();
            this.expirationSlider.render(graphics, mouseX, mouseY, partialTick);
            this.uploadButton.render(graphics, mouseX, mouseY, partialTick);
            renderUploadStatusText(graphics);
        }

        graphics.pose().popPose();
    }

    private void renderPreview(GuiGraphics graphics, int mouseX, int mouseY) {
        graphics.fill(this.previewX, this.previewY, this.previewX + PREVIEW_WIDTH, this.previewY + PREVIEW_HEIGHT, 0xFF0E0E10);

        ResourceLocation texture = this.card.requestTexture();
        if (texture != null) {
            int imageW = this.card.getImageWidth();
            int imageH = this.card.getImageHeight();
            int drawW = PREVIEW_WIDTH;
            int drawH = PREVIEW_HEIGHT;

            if (imageW > 0 && imageH > 0) {
                float scale = Math.min((float) PREVIEW_WIDTH / imageW, (float) PREVIEW_HEIGHT / imageH);
                drawW = Math.max(1, Math.round(imageW * scale));
                drawH = Math.max(1, Math.round(imageH * scale));
            } else {
                imageW = drawW;
                imageH = drawH;
            }

            int drawX = this.previewX + (PREVIEW_WIDTH - drawW) / 2;
            int drawY = this.previewY + (PREVIEW_HEIGHT - drawH) / 2;
            graphics.blit(texture, drawX, drawY, drawW, drawH, 0.0F, 0.0F, imageW, imageH, imageW, imageH);
        } else {
            graphics.drawCenteredString(this.font, Component.translatable("gui.printsmc.loading"),
                    this.previewX + PREVIEW_WIDTH / 2, this.previewY + (PREVIEW_HEIGHT - 8) / 2, Theme.TEXT_FAINT);
        }

        boolean hovered = isThumbnailClicked(mouseX, mouseY);
        if (hovered) {
            int stripY = this.previewY + PREVIEW_HEIGHT - 16;
            graphics.fill(this.previewX, stripY, this.previewX + PREVIEW_WIDTH, this.previewY + PREVIEW_HEIGHT, 0xA0000000);
            graphics.drawCenteredString(this.font, Component.translatable("gui.printsmc.modal.enlarge"),
                    this.previewX + PREVIEW_WIDTH / 2, stripY + 4, Theme.TEXT);
        }
        graphics.renderOutline(this.previewX, this.previewY, PREVIEW_WIDTH, PREVIEW_HEIGHT, hovered ? Theme.ACCENT : Theme.BORDER);
    }

    private void renderDetails(GuiGraphics graphics) {
        Component heading = Component.translatable("gui.printsmc.modal.details_title").withStyle(ChatFormatting.BOLD);
        graphics.drawString(this.font, heading, this.infoX, this.previewY, Theme.TEXT, false);
        Theme.hLine(graphics, this.infoX, this.previewY + 12, this.infoWidth, Theme.BORDER);

        detailRow(graphics, "gui.printsmc.modal.label.date", this.card.getMetaDate(), this.previewY + 22);
        detailRow(graphics, "gui.printsmc.modal.label.size", this.card.getMetaSize(), this.previewY + 36);
        detailRow(graphics, "gui.printsmc.modal.label.resolution", this.card.getMetaResolution(), this.previewY + 50);
    }

    private void detailRow(GuiGraphics graphics, String labelKey, String value, int y) {
        graphics.drawString(this.font, Component.translatable(labelKey), this.infoX, y, Theme.TEXT_MUTED, false);
        graphics.drawString(this.font, Theme.ellipsize(this.font, value, this.infoWidth - DETAIL_LABEL_WIDTH),
                this.infoX + DETAIL_LABEL_WIDTH, y, Theme.TEXT, false);
    }

    private void renderUploadStatusText(GuiGraphics graphics) {
        int textX = this.previewX;
        int textY = this.bottomRowY - 12;

        switch (this.card.getUploadState()) {
            case UPLOADED -> {
                if (this.card.getUploadUrl() != null) {
                    String text = Component.translatable("gui.printsmc.modal.link_display", this.card.getUploadUrl()).getString();
                    graphics.drawString(this.font, Theme.ellipsize(this.font, text, PREVIEW_WIDTH), textX, textY, Theme.ACCENT, false);
                }
            }
            case ERROR -> {
                if (this.card.getUploadError() != null) {
                    String text = Component.translatable("gui.printsmc.modal.error_display", this.card.getUploadError()).getString();
                    graphics.drawString(this.font, Theme.ellipsize(this.font, text, PREVIEW_WIDTH), textX, textY, 0xFFE87A73, false);
                }
            }
            case UPLOADING -> graphics.drawString(this.font, Component.translatable("gui.printsmc.modal.uploading_display"),
                    textX, textY, Theme.TEXT_MUTED, false);
            case IDLE -> {}
        }
    }

    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        boolean boxClicked = this.renameBox.mouseClicked(mouseX, mouseY, button);
        this.renameBox.setFocused(boxClicked);
        if (boxClicked) {
            return true;
        }

        for (FlatButton btn : List.of(this.closeButton, this.renameButton, this.fullscreenButton,
                this.viewButton, this.copyImageButton, this.deleteButton)) {
            if (btn.mouseClicked(mouseX, mouseY, button)) {
                return true;
            }
        }

        if (ModConfig.screenshotUploadEnabled) {
            if (this.expirationSlider.mouseClicked(mouseX, mouseY, button) || this.uploadButton.mouseClicked(mouseX, mouseY, button)) {
                return true;
            }
            if (isUploadedLinkClicked(mouseX, mouseY)) {
                this.card.copyUploadLink();
                return true;
            }
        }

        if (isThumbnailClicked(mouseX, mouseY)) {
            openFullscreen();
            return true;
        }

        if (!isInsideModal(mouseX, mouseY)) {
            this.onClose.run();
        }
        return true;
    }

    private void openFullscreen() {
        Minecraft mc = Minecraft.getInstance();
        mc.setScreen(new FullscreenPreviewScreen(mc.screen, this.card));
    }

    private boolean isThumbnailClicked(double mouseX, double mouseY) {
        return mouseX >= this.previewX && mouseX <= this.previewX + PREVIEW_WIDTH
                && mouseY >= this.previewY && mouseY <= this.previewY + PREVIEW_HEIGHT;
    }

    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        if (ModConfig.screenshotUploadEnabled) {
            return this.expirationSlider.mouseReleased(mouseX, mouseY, button);
        }
        return false;
    }

    public boolean mouseDragged(double mouseX, double mouseY, int button, double dragX, double dragY) {
        if (ModConfig.screenshotUploadEnabled) {
            return this.expirationSlider.mouseDragged(mouseX, mouseY, button, dragX, dragY);
        }
        return false;
    }

    public boolean charTyped(char codePoint, int modifiers) {
        return this.renameBox.charTyped(codePoint, modifiers);
    }

    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (this.renameBox.isFocused() && (keyCode == InputConstants.KEY_RETURN || keyCode == InputConstants.KEY_NUMPADENTER)) {
            submitRename();
            return true;
        }
        return this.renameBox.keyPressed(keyCode, scanCode, modifiers);
    }

    private void submitRename() {
        if (this.card.renameFile(this.renameBox.getValue())) {
            this.onListChanged.run();
        }
    }

    private boolean isInsideModal(double mouseX, double mouseY) {
        return mouseX >= this.modalX && mouseX <= this.modalX + MODAL_WIDTH
                && mouseY >= this.modalY && mouseY <= this.modalY + MODAL_HEIGHT;
    }

    private boolean isUploadedLinkClicked(double mouseX, double mouseY) {
        if (this.card.getUploadState() != ScreenshotCard.UploadState.UPLOADED || this.card.getUploadUrl() == null) {
            return false;
        }
        int textY = this.bottomRowY - 12;
        return mouseX >= this.previewX && mouseX <= this.previewX + PREVIEW_WIDTH
                && mouseY >= textY && mouseY <= textY + this.font.lineHeight;
    }

    private void onDeleteClicked() {
        long now = System.currentTimeMillis();
        if (now < this.deleteArmedUntil) {
            deleteSelectedFile();
        } else {
            this.deleteArmedUntil = now + DELETE_CONFIRM_MS;
        }
    }

    private void syncDeleteButton() {
        boolean armed = System.currentTimeMillis() < this.deleteArmedUntil;
        this.deleteButton.setMessage(armed ? this.deleteConfirmText : this.deleteText);
        this.deleteButton.setHighlighted(armed);
    }

    private void deleteSelectedFile() {
        try {
            this.card.unloadTexture();
            Files.deleteIfExists(this.card.getFile().toPath());
            this.statusCallback.accept(Component.translatable("gui.printsmc.action.delete_success").getString());
            this.onListChanged.run();
        } catch (Exception e) {
            this.statusCallback.accept(Component.translatable("gui.printsmc.action.delete_fail").getString());
        }
    }

    private void handleUploadClick() {
        switch (this.card.getUploadState()) {
            case UPLOADED -> this.card.copyUploadLink();
            case IDLE, ERROR -> this.card.startUpload(this.expirationSlider.getSelectedDuration());
            case UPLOADING -> {}
        }
    }

    private void syncUploadButtonState() {
        switch (this.card.getUploadState()) {
            case IDLE -> {
                PrintsMcUploader.RejectReason reason = PrintsMcUploader.canUpload();
                if (reason == PrintsMcUploader.RejectReason.COOLDOWN) {
                    this.uploadButton.setMessage(Component.translatable("gui.printsmc.button.cooldown"));
                    this.uploadButton.active = false;
                } else if (reason == PrintsMcUploader.RejectReason.BUSY) {
                    this.uploadButton.setMessage(Component.translatable("gui.printsmc.button.busy"));
                    this.uploadButton.active = false;
                } else {
                    this.uploadButton.setMessage(Component.translatable("gui.printsmc.button.upload"));
                    this.uploadButton.active = true;
                }
            }
            case UPLOADING -> {
                this.uploadButton.setMessage(Component.translatable("gui.printsmc.button.uploading"));
                this.uploadButton.active = false;
            }
            case UPLOADED -> {
                this.uploadButton.setMessage(Component.translatable("gui.printsmc.button.copy_link"));
                this.uploadButton.active = true;
            }
            case ERROR -> {
                this.uploadButton.setMessage(Component.translatable("gui.printsmc.button.retry"));
                this.uploadButton.active = true;
            }
        }
    }

    private static String stripExtension(String fileName) {
        int dotIndex = fileName.lastIndexOf('.');
        return dotIndex > 0 ? fileName.substring(0, dotIndex) : fileName;
    }
}