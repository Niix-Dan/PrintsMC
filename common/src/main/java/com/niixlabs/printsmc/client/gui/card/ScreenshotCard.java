package com.niixlabs.printsmc.client.gui.card;

import com.niixlabs.printsmc.client.gui.util.ClipboardManager;
import com.niixlabs.printsmc.client.gui.util.PrintsMcUploader;
import com.niixlabs.printsmc.client.gui.util.TextureLoader;
import com.niixlabs.printsmc.client.gui.util.Theme;
import com.niixlabs.printsmc.config.ModConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.stream.ImageInputStream;
import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Iterator;
import java.util.function.Consumer;

public class ScreenshotCard {
    public static final int CAPTION_HEIGHT = 26;

    private static final DateTimeFormatter DATE_FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm")
            .withZone(ZoneId.systemDefault());

    public enum UploadState { IDLE, UPLOADING, UPLOADED, ERROR }

    private File file;
    private final Consumer<String> statusCallback;
    private final Consumer<ScreenshotCard> selectCallback;
    private final String captionDate;

    private ResourceLocation textureLocation;
    private int x;
    private int y;
    private int width;
    private int height;
    private int imageWidth;
    private int imageHeight;
    private boolean sizeLoaded;

    private String metaDate = "";
    private String metaSize = "";
    private String metaResolution = "";
    private boolean metaLoaded;

    private UploadState uploadState = UploadState.IDLE;
    private String uploadUrl;
    private String uploadError;

    public ScreenshotCard(File file, Consumer<String> statusCallback, Consumer<ScreenshotCard> selectCallback) {
        this.file = file;
        this.statusCallback = statusCallback;
        this.selectCallback = selectCallback;
        this.captionDate = DATE_FORMATTER.format(Instant.ofEpochMilli(file.lastModified()));

        String cachedUrl = PrintsMcUploader.getCachedUrl(file);
        if (cachedUrl != null) {
            this.uploadUrl = cachedUrl;
            this.uploadState = UploadState.UPLOADED;
        }
    }

    public void setBounds(int x, int y, int width, int height) {
        this.x = x;
        this.y = y;
        this.width = width;
        this.height = height;
    }

    public boolean isVisibleInViewport(int viewportTop, int viewportBottom) {
        return this.y + this.height >= viewportTop && this.y <= viewportBottom;
    }

    public void loadMetadata() {
        if (this.metaLoaded) {
            return;
        }
        try {
            this.metaDate = DATE_FORMATTER.format(Instant.ofEpochMilli(this.file.lastModified()));
            this.metaSize = (this.file.length() / 1024) + " KB";
            ensureImageSize();
            this.metaResolution = this.imageWidth > 0 ? this.imageWidth + "x" + this.imageHeight : "Unknown";
        } catch (Exception e) {
            this.metaResolution = "Error";
            this.metaSize = "Error";
        }
        this.metaLoaded = true;
    }

    private void ensureImageSize() {
        if (this.sizeLoaded) {
            return;
        }
        int[] dims = readImageDimensions(this.file);
        this.imageWidth = dims[0];
        this.imageHeight = dims[1];
        this.sizeLoaded = true;
    }

    private static int[] readImageDimensions(File file) {
        try (ImageInputStream stream = ImageIO.createImageInputStream(file)) {
            if (stream != null) {
                Iterator<ImageReader> readers = ImageIO.getImageReaders(stream);
                if (readers.hasNext()) {
                    ImageReader reader = readers.next();
                    try {
                        reader.setInput(stream);
                        return new int[]{reader.getWidth(reader.getMinIndex()), reader.getHeight(reader.getMinIndex())};
                    } finally {
                        reader.dispose();
                    }
                }
            }
        } catch (Exception ignored) {
        }
        return new int[]{0, 0};
    }

    public ResourceLocation requestTexture() {
        if (this.textureLocation == null) {
            this.textureLocation = TextureLoader.getOrLoadTexture(this.file);
        }
        return this.textureLocation;
    }

    public void render(GuiGraphics graphics, int mouseX, int mouseY) {
        ResourceLocation texture = requestTexture();

        Font font = Minecraft.getInstance().font;
        boolean hovered = isMouseOver(mouseX, mouseY);

        graphics.fill(this.x, this.y, this.x + this.width, this.y + this.height, ModConfig.cardBackgroundColor);

        int imgX = this.x + 1;
        int imgY = this.y + 1;
        int imgW = this.width - 2;
        int imgH = this.height - CAPTION_HEIGHT - 1;

        if (texture != null) {
            ensureImageSize();
            drawCover(graphics, texture, imgX, imgY, imgW, imgH);
        } else {
            graphics.fill(imgX, imgY, imgX + imgW, imgY + imgH, Theme.BG_PLACEHOLDER);
            graphics.drawCenteredString(
                    font,
                    Component.translatable("gui.printsmc.loading"),
                    imgX + imgW / 2,
                    imgY + (imgH - 8) / 2,
                    Theme.TEXT_FAINT
            );
        }

        if (hovered) {
            graphics.fill(imgX, imgY, imgX + imgW, imgY + imgH, 0x14FFFFFF);
        }

        if (ModConfig.screenshotUploadEnabled && this.uploadState == UploadState.UPLOADED) {
            String label = Component.translatable("gui.printsmc.card.shared").getString();
            int badgeW = font.width(label) + 8;
            int badgeX = imgX + imgW - badgeW - 4;
            int badgeY = imgY + 4;
            graphics.fill(badgeX, badgeY, badgeX + badgeW, badgeY + 11, Theme.SUCCESS);
            graphics.drawString(font, label, badgeX + 4, badgeY + 2, 0xFFFFFFFF, false);
        }

        int captionY = this.y + this.height - CAPTION_HEIGHT;
        String name = Theme.ellipsize(font, stripExtension(this.file.getName()), this.width - 12);
        graphics.drawString(font, name, this.x + 6, captionY + 4, Theme.TEXT, false);
        graphics.drawString(font, this.captionDate, this.x + 6, captionY + 14, Theme.TEXT_FAINT, false);

        graphics.renderOutline(this.x, this.y, this.width, this.height, hovered ? Theme.ACCENT : Theme.BORDER);
    }

    private void drawCover(GuiGraphics graphics, ResourceLocation texture, int dx, int dy, int dw, int dh) {
        if (this.imageWidth <= 0 || this.imageHeight <= 0) {
            graphics.blit(texture, dx, dy, dw, dh, 0.0F, 0.0F, dw, dh, dw, dh);
            return;
        }

        float imageAspect = (float) this.imageWidth / this.imageHeight;
        float targetAspect = (float) dw / dh;

        int u = 0;
        int v = 0;
        int uw = this.imageWidth;
        int vh = this.imageHeight;

        if (imageAspect > targetAspect) {
            uw = Math.round(this.imageHeight * targetAspect);
            u = (this.imageWidth - uw) / 2;
        } else {
            vh = Math.round(this.imageWidth / targetAspect);
            v = (this.imageHeight - vh) / 2;
        }

        graphics.blit(texture, dx, dy, dw, dh, (float) u, (float) v, uw, vh, this.imageWidth, this.imageHeight);
    }

    private static String stripExtension(String name) {
        int dotIndex = name.lastIndexOf('.');
        return dotIndex > 0 ? name.substring(0, dotIndex) : name;
    }

    public void unloadTexture() {
        if (this.textureLocation != null) {
            TextureLoader.unloadTexture(this.file);
            this.textureLocation = null;
        }
    }

    public boolean mouseClicked(double mouseX, double mouseY) {
        if (!isMouseOver(mouseX, mouseY)) {
            return false;
        }
        loadMetadata();
        this.selectCallback.accept(this);
        return true;
    }

    public boolean isMouseOver(double mouseX, double mouseY) {
        if (mouseY < 40) {
            return false;
        }
        return mouseX >= this.x && mouseX <= this.x + this.width
                && mouseY >= this.y && mouseY <= this.y + this.height;
    }

    public void startUpload(String duration) {
        if (this.uploadState == UploadState.UPLOADING) {
            return;
        }

        String cached = PrintsMcUploader.getCachedUrl(this.file);
        if (cached != null) {
            this.uploadUrl = cached;
            this.uploadState = UploadState.UPLOADED;
            return;
        }

        PrintsMcUploader.RejectReason reason = PrintsMcUploader.canUpload();
        if (reason != PrintsMcUploader.RejectReason.NONE) {
            this.statusCallback.accept(Component.translatable(rejectMessageKey(reason)).getString());
            return;
        }

        this.uploadState = UploadState.UPLOADING;
        this.statusCallback.accept(Component.translatable("gui.printsmc.upload.status.start").getString());

        PrintsMcUploader.uploadAsync(this.file, duration, (url, error) -> {
            if (error != null) {
                this.uploadState = UploadState.ERROR;
                this.uploadError = error;
                this.statusCallback.accept(Component.translatable("gui.printsmc.upload.status.fail", error).getString());
            } else {
                this.uploadState = UploadState.UPLOADED;
                this.uploadUrl = url;
                this.statusCallback.accept(Component.translatable("gui.printsmc.upload.status.success").getString());
            }
        });
    }

    public void copyUploadLink() {
        if (this.uploadUrl == null) {
            return;
        }
        Minecraft.getInstance().keyboardHandler.setClipboard(this.uploadUrl);
        this.statusCallback.accept(Component.translatable("gui.printsmc.action.copy_link_success").getString());
    }

    public void copyImageToSystemClipboard() {
        ClipboardManager.sendImageToClipboard(this.file);
        this.statusCallback.accept(Component.translatable("gui.printsmc.action.copy_image_success").getString());
    }

    public boolean renameFile(String newName) {
        if (newName == null || newName.isBlank()) {
            return false;
        }
        try {
            String originalName = this.file.getName();
            int dotIndex = originalName.lastIndexOf('.');
            String extension = dotIndex >= 0 ? originalName.substring(dotIndex) : "";

            String sanitized = newName.trim().replaceAll("[\\\\/:*?\"<>|]", "_");
            if (!sanitized.toLowerCase().endsWith(extension.toLowerCase())) {
                sanitized += extension;
            }

            Path targetPath = this.file.toPath().resolveSibling(sanitized);
            if (Files.exists(targetPath) && !targetPath.equals(this.file.toPath())) {
                return false;
            }

            unloadTexture();
            Files.move(this.file.toPath(), targetPath);
            this.file = targetPath.toFile();
            this.metaLoaded = false;
            this.statusCallback.accept(Component.translatable("gui.printsmc.action.rename_success").getString());
            return true;
        } catch (Exception e) {
            this.statusCallback.accept(Component.translatable("gui.printsmc.action.rename_fail").getString());
            return false;
        }
    }

    private static String rejectMessageKey(PrintsMcUploader.RejectReason reason) {
        return switch (reason) {
            case COOLDOWN -> "gui.printsmc.upload.status.cooldown";
            case BUSY -> "gui.printsmc.upload.status.busy";
            default -> "";
        };
    }

    public File getFile() { return this.file; }
    public ResourceLocation getTextureLocation() { return this.textureLocation; }
    public String getMetaDate() { return this.metaDate; }
    public String getMetaSize() { return this.metaSize; }
    public String getMetaResolution() { return this.metaResolution; }
    public UploadState getUploadState() { return this.uploadState; }
    public String getUploadUrl() { return this.uploadUrl; }
    public String getUploadError() { return this.uploadError; }
    public int getImageWidth() { return this.imageWidth; }
    public int getImageHeight() { return this.imageHeight; }
}