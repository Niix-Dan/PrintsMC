package com.niixlabs.printsmc.client.gui.screen;

import com.mojang.blaze3d.platform.InputConstants;
import com.niixlabs.printsmc.client.gui.card.ScreenshotCard;
import com.niixlabs.printsmc.client.gui.util.GuiScale;
import com.niixlabs.printsmc.client.gui.util.GuiScrollHandler;
import com.niixlabs.printsmc.client.gui.util.TextureLoader;
import com.niixlabs.printsmc.client.gui.util.Theme;
import com.niixlabs.printsmc.client.gui.widget.FlatButton;
import com.niixlabs.printsmc.client.gui.widget.ScaleSlider;
import com.niixlabs.printsmc.config.ModConfig;
import net.minecraft.ChatFormatting;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Renderable;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.io.File;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;

public class GalleryScreen extends Screen {
    private static final int HEADER_HEIGHT = 40;
    private static final int VIEWPORT_TOP = HEADER_HEIGHT;
    private static final int HEADER_PADDING = 12;
    private static final int CONTROL_HEIGHT = 20;
    private static final int CONTROL_GAP = 6;
    private static final int SLIDER_WIDTH = 100;
    private static final int CONTENT_TOP_PAD = 12;
    private static final int GRID_MARGIN = 12;
    private static final int SIDE_PADDING = 20;
    private static final double SCROLL_SPEED = 25.0;
    private static final long STATUS_DURATION_MS = 3000L;

    private final List<ScreenshotCard> cards = new ArrayList<>();
    private final GuiScrollHandler scrollHandler = new GuiScrollHandler();

    private PreviewModal activeModal;
    private String statusMessage = "";
    private long statusExpiresAt;

    private final Screen parent;
    private File initialFile;

    public GalleryScreen() {
        this(null, null);
    }

    public GalleryScreen(Screen parent) {
        this(parent, null);
    }

    public GalleryScreen(Screen parent, File initialFile) {
        super(Component.translatable("gui.printsmc.title"));
        this.parent = parent;
        this.initialFile = initialFile;
    }

    @Override
    protected void init() {
        double targetScale = GuiScale.targetScale(this.minecraft);
        this.width = (int) (this.minecraft.getWindow().getScreenWidth() / targetScale);
        this.height = (int) (this.minecraft.getWindow().getScreenHeight() / targetScale);
        this.clearWidgets();

        if (this.activeModal != null) {
            this.initialFile = this.activeModal.getFile();
        }

        int y = (HEADER_HEIGHT - CONTROL_HEIGHT) / 2;
        int x = this.width - HEADER_PADDING;

        Component closeText = Component.translatable("gui.printsmc.close_button");
        int closeW = FlatButton.widthFor(this.font, closeText);
        x -= closeW;
        this.addRenderableWidget(new FlatButton(x, y, closeW, CONTROL_HEIGHT, closeText, FlatButton.Style.NORMAL, this::onClose));

        Component folderText = Component.translatable("gui.printsmc.open_folder_button");
        int folderW = FlatButton.widthFor(this.font, folderText);
        x -= CONTROL_GAP + folderW;
        this.addRenderableWidget(new FlatButton(x, y, folderW, CONTROL_HEIGHT, folderText, FlatButton.Style.NORMAL, () -> {
            File dir = new File(this.minecraft.gameDirectory, "screenshots");
            Util.getPlatform().openFile(dir);
        }));

        Component refreshText = Component.translatable("gui.printsmc.refresh_button");
        int refreshW = FlatButton.widthFor(this.font, refreshText);
        x -= CONTROL_GAP + refreshW;
        this.addRenderableWidget(new FlatButton(x, y, refreshW, CONTROL_HEIGHT, refreshText, FlatButton.Style.NORMAL, this::reloadScreenshots));

        x -= 14 + SLIDER_WIDTH;
        this.addRenderableWidget(new ScaleSlider(x, y, SLIDER_WIDTH, CONTROL_HEIGHT, () ->
                this.init(this.minecraft, this.minecraft.getWindow().getGuiScaledWidth(), this.minecraft.getWindow().getGuiScaledHeight())
        ));

        reloadScreenshots();
    }

    private void reloadScreenshots() {
        this.cards.clear();
        File dir = new File(Minecraft.getInstance().gameDirectory, "screenshots");

        if (dir.isDirectory()) {
            File[] files = dir.listFiles((d, name) -> {
                String lower = name.toLowerCase();
                return lower.endsWith(".png") || lower.endsWith(".webp");
            });

            if (files != null) {
                Arrays.sort(files, Comparator.comparingLong(File::lastModified).reversed());
                for (File file : files) {
                    this.cards.add(new ScreenshotCard(file, this::showStatus, this::openModal));
                }
            }
        }

        if (this.activeModal != null) {
            this.activeModal = null;
        }

        recalculateLayout();

        if (this.initialFile != null) {
            for (ScreenshotCard card : this.cards) {
                if (card.getFile().getName().equalsIgnoreCase(this.initialFile.getName())) {
                    card.loadMetadata();
                    openModal(card);
                    break;
                }
            }
            this.initialFile = null;
        }
    }

    private void openModal(ScreenshotCard card) {
        this.activeModal = new PreviewModal(
                this.font,
                this.width,
                this.height,
                card,
                this::showStatus,
                this::reloadScreenshots,
                () -> this.activeModal = null
        );
    }

    private void recalculateLayout() {
        int cols = Math.max(1, ModConfig.gridColumns);
        int availableWidth = this.width - (SIDE_PADDING * 2);
        int cardWidth = (availableWidth - (cols - 1) * GRID_MARGIN) / cols;
        int cardHeight = (int) (cardWidth * 9.0F / 16.0F) + ScreenshotCard.CAPTION_HEIGHT;
        int scrollOffset = (int) this.scrollHandler.getScrollOffset();

        for (int i = 0; i < this.cards.size(); i++) {
            int col = i % cols;
            int row = i / cols;
            int x = SIDE_PADDING + col * (cardWidth + GRID_MARGIN);
            int y = VIEWPORT_TOP + CONTENT_TOP_PAD + row * (cardHeight + GRID_MARGIN) - scrollOffset;
            this.cards.get(i).setBounds(x, y, cardWidth, cardHeight);
        }

        int totalRows = (this.cards.size() + cols - 1) / cols;
        int totalHeight = CONTENT_TOP_PAD + totalRows * (cardHeight + GRID_MARGIN);
        double maxScroll = Math.max(0, totalHeight - (this.height - VIEWPORT_TOP - SIDE_PADDING));
        this.scrollHandler.updateMaxScroll(maxScroll);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (this.activeModal != null) {
            return true;
        }
        if (this.scrollHandler.handleMouseScrolled(scrollY, SCROLL_SPEED)) {
            recalculateLayout();
            return true;
        }
        float scale = GuiScale.scaleModifier(this.minecraft);
        return super.mouseScrolled(mouseX / scale, mouseY / scale, scrollX, scrollY);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        float scale = GuiScale.scaleModifier(this.minecraft);
        double scaledX = mouseX / scale;
        double scaledY = mouseY / scale;

        if (this.activeModal != null) {
            return this.activeModal.mouseClicked(scaledX, scaledY, button);
        }

        if (this.scrollHandler.handleMouseDown(scaledX, scaledY, this.width, VIEWPORT_TOP, this.height - VIEWPORT_TOP)) {
            return true;
        }

        for (ScreenshotCard card : this.cards) {
            if (card.isVisibleInViewport(VIEWPORT_TOP, this.height) && card.mouseClicked(scaledX, scaledY)) {
                return true;
            }
        }

        return super.mouseClicked(scaledX, scaledY, button);
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        this.scrollHandler.setDragging(false);
        float scale = GuiScale.scaleModifier(this.minecraft);
        double scaledX = mouseX / scale;
        double scaledY = mouseY / scale;

        if (this.activeModal != null) {
            return this.activeModal.mouseReleased(scaledX, scaledY, button);
        }

        return super.mouseReleased(scaledX, scaledY, button);
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double dragX, double dragY) {
        float scale = GuiScale.scaleModifier(this.minecraft);
        double scaledX = mouseX / scale;
        double scaledY = mouseY / scale;

        if (this.activeModal != null) {
            return this.activeModal.mouseDragged(scaledX, scaledY, button, dragX / scale, dragY / scale);
        }

        if (this.scrollHandler.handleMouseDragged(scaledY, VIEWPORT_TOP, this.height - VIEWPORT_TOP)) {
            recalculateLayout();
            return true;
        }

        return super.mouseDragged(scaledX, scaledY, button, dragX / scale, dragY / scale);
    }

    @Override
    public boolean charTyped(char codePoint, int modifiers) {
        if (this.activeModal != null && this.activeModal.charTyped(codePoint, modifiers)) {
            return true;
        }
        return super.charTyped(codePoint, modifiers);
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (this.activeModal != null) {
            if (this.activeModal.keyPressed(keyCode, scanCode, modifiers)) {
                return true;
            }
            if (keyCode == InputConstants.KEY_ESCAPE) {
                this.activeModal = null;
                return true;
            }
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    @Override
    public void renderBackground(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        graphics.fill(0, 0, this.width, this.height, Theme.BG_SCREEN);
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        float scale = GuiScale.scaleModifier(this.minecraft);
        boolean focused = this.minecraft.isWindowActive();
        int scaledMouseX = focused ? (int) (mouseX / scale) : Integer.MIN_VALUE;
        int scaledMouseY = focused ? (int) (mouseY / scale) : Integer.MIN_VALUE;

        boolean modalOpen = this.activeModal != null;
        int gridMouseX = modalOpen ? Integer.MIN_VALUE : scaledMouseX;
        int gridMouseY = modalOpen ? Integer.MIN_VALUE : scaledMouseY;
        ScreenshotCard modalCard = modalOpen ? this.activeModal.getCard() : null;

        graphics.pose().pushPose();
        graphics.pose().scale(scale, scale, 1.0F);

        this.renderBackground(graphics, gridMouseX, gridMouseY, partialTick);

        for (ScreenshotCard card : this.cards) {
            if (card.isVisibleInViewport(VIEWPORT_TOP, this.height)) {
                card.render(graphics, gridMouseX, gridMouseY);
            } else if (card != modalCard) {
                card.unloadTexture();
            }
        }

        if (this.cards.isEmpty()) {
            graphics.drawCenteredString(this.font, Component.translatable("gui.printsmc.empty.title"),
                    this.width / 2, this.height / 2 - 10, Theme.TEXT);
            graphics.drawCenteredString(this.font, Component.translatable("gui.printsmc.empty.hint"),
                    this.width / 2, this.height / 2 + 4, Theme.TEXT_FAINT);
        }

        renderHeader(graphics);
        this.scrollHandler.renderScrollbar(graphics, this.width, VIEWPORT_TOP, this.height - VIEWPORT_TOP);
        renderTopBar(graphics, gridMouseX, gridMouseY, partialTick);

        if (modalOpen) {
            this.activeModal.render(graphics, scaledMouseX, scaledMouseY, partialTick);
        }

        graphics.pose().pushPose();
        graphics.pose().translate(0.0F, 0.0F, 600.0F);
        renderStatus(graphics);
        graphics.pose().popPose();

        graphics.pose().popPose();
    }

    private void renderHeader(GuiGraphics graphics) {
        graphics.fill(0, 0, this.width, HEADER_HEIGHT, Theme.BG_HEADER);
        graphics.fill(0, HEADER_HEIGHT - 1, this.width, HEADER_HEIGHT, Theme.BORDER);

        Component heading = this.getTitle().copy().withStyle(ChatFormatting.BOLD);
        int textY = (HEADER_HEIGHT - 8) / 2;
        int textX = HEADER_PADDING + 2;
        graphics.drawString(this.font, heading, textX, textY, Theme.TEXT, false);
        graphics.drawString(this.font, String.valueOf(this.cards.size()), textX + this.font.width(heading) + 8, textY, Theme.TEXT_FAINT, false);
    }

    private void renderTopBar(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        graphics.pose().pushPose();
        graphics.pose().translate(0.0F, 0.0F, 300.0F);

        for (var child : this.children()) {
            if (child instanceof Renderable renderable) {
                renderable.render(graphics, mouseX, mouseY, partialTick);
            }
        }

        graphics.pose().popPose();
    }

    private void renderStatus(GuiGraphics graphics) {
        if (System.currentTimeMillis() >= this.statusExpiresAt) {
            return;
        }
        int textWidth = this.font.width(this.statusMessage);
        int w = textWidth + 24;
        int h = 20;
        int x = (this.width - w) / 2;
        int y = this.height - 34;

        graphics.fill(x, y, x + w, y + h, 0xF0202024);
        graphics.renderOutline(x, y, w, h, Theme.BORDER_STRONG);
        graphics.fill(x, y, x + 3, y + h, Theme.ACCENT);
        graphics.drawString(this.font, this.statusMessage, x + 12, y + 6, Theme.TEXT, false);
    }

    private void showStatus(String message) {
        this.statusMessage = message;
        this.statusExpiresAt = System.currentTimeMillis() + STATUS_DURATION_MS;
    }

    @Override
    public void onClose() {
        TextureLoader.clearCache();
        if (this.minecraft != null) {
            this.minecraft.setScreen(this.parent);
        }
    }
}