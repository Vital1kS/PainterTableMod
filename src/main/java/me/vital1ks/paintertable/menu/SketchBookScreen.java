package me.vital1ks.paintertable.menu;

import com.mojang.blaze3d.platform.NativeImage;
import me.vital1ks.paintertable.PainterTable;
import me.vital1ks.paintertable.image.MapArtImageService;
import me.vital1ks.paintertable.image.MapPaletteQuantizer;
import me.vital1ks.paintertable.registry.ModDataComponents;
import net.minecraft.Util;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.inventory.PageButton;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import me.vital1ks.paintertable.network.RenameSketchBookPayload;
import me.vital1ks.paintertable.network.RenameSketchInBookPayload;
import net.neoforged.neoforge.network.PacketDistributor;

import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.CompletableFuture;

public class SketchBookScreen extends AbstractContainerScreen<SketchBookMenu> {
    private static final ResourceLocation BOOK_TEXTURE = ResourceLocation.withDefaultNamespace("textures/gui/book.png");
    private static final ResourceLocation PREVIEW_TEXTURE_ID = ResourceLocation.fromNamespaceAndPath(PainterTable.MODID, "dynamic/sketch_book_preview");
    private static final int TITLE_FIELD_X = 37;
    private static final int TITLE_FIELD_WIDTH = 108;
    private static final int PREVIEW_W = 90;
    private static final int PREVIEW_H = 90;
    private static final int PREVIEW_CACHE_LIMIT = 4;
    private static final int PREVIEW_PIXELS_PER_MAP = 128;
    private static final int PREVIEW_CANVAS_RES = 1024;
    private static final int PREVIEW_MAX_SIDE = 2048;
    private static final int PREVIEW_GRID_COLOR = 0xC0000000;
    private static final Map<String, PreviewData> PREVIEW_CACHE = Collections.synchronizedMap(new LinkedHashMap<>(16, 0.75f, true) {
        @Override
        protected boolean removeEldestEntry(Map.Entry<String, PreviewData> eldest) {
            return size() > PREVIEW_CACHE_LIMIT;
        }
    });

    private PageButton prevPageButton;
    private PageButton nextPageButton;
    private EditBox titleBox;
    private EditBox sketchTitleBox;
    private CompletableFuture<PreviewData> previewFuture;
    private String previewRequestKey = "";
    private String lastSyncedTitle = "";
    private String lastSyncedSketchTitle = "";
    private boolean suppressTitleSync;
    private boolean suppressSketchTitleSync;
    private ResourceLocation previewTextureId;
    private DynamicTexture previewTexture;
    private int previewWidth;
    private int previewHeight;
    private int previewSrcX;
    private int previewSrcY;
    private int previewSrcW;
    private int previewSrcH;
    private int previewMapsX = 1;
    private int previewMapsY = 1;

    public SketchBookScreen(SketchBookMenu menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title);
        this.imageWidth = 192;
        this.imageHeight = 192;
        this.inventoryLabelY = 10000;
    }

    @Override
    protected void init() {
        super.init();
        int x = this.leftPos;
        int y = this.topPos;
        this.prevPageButton = this.addRenderableWidget(
            new PageButton(x + 43, y + 159, false, b -> sendMenuButton(SketchBookMenu.BUTTON_PREV_PAGE), true)
        );
        this.nextPageButton = this.addRenderableWidget(
            new PageButton(x + 116, y + 159, true, b -> sendMenuButton(SketchBookMenu.BUTTON_NEXT_PAGE), true)
        );
        this.titleBox = new EditBox(this.font, x + TITLE_FIELD_X, y + 13, TITLE_FIELD_WIDTH, 16, Component.translatable("ui.paintertable.sketch_book.rename"));
        this.titleBox.setMaxLength(64);
        this.titleBox.setBordered(false);
        this.titleBox.setTextColor(0x3F3F3F);
        this.titleBox.setTextColorUneditable(0x3F3F3F);
        this.titleBox.setTextShadow(false);
        this.titleBox.setHint(Component.translatable("ui.paintertable.sketch_book.rename"));
        this.titleBox.setResponder(this::onTitleChanged);
        this.addRenderableWidget(this.titleBox);
        this.sketchTitleBox = new EditBox(this.font, x + TITLE_FIELD_X, y + 142, TITLE_FIELD_WIDTH, 16, Component.translatable("ui.paintertable.sketch_book.rename_sketch"));
        this.sketchTitleBox.setMaxLength(64);
        this.sketchTitleBox.setBordered(false);
        this.sketchTitleBox.setTextColor(0x3F3F3F);
        this.sketchTitleBox.setTextColorUneditable(0x3F3F3F);
        this.sketchTitleBox.setTextShadow(false);
        this.sketchTitleBox.setHint(Component.translatable("ui.paintertable.sketch_book.rename_sketch"));
        this.sketchTitleBox.setResponder(this::onSketchTitleChanged);
        this.addRenderableWidget(this.sketchTitleBox);
        String initialTitle = this.menu.getBookCustomTitle();
        this.suppressTitleSync = true;
        this.titleBox.setValue(initialTitle);
        this.suppressTitleSync = false;
        this.lastSyncedTitle = normalizeTitle(initialTitle);
        String initialSketchTitle = this.menu.getCurrentSketchCustomTitle();
        this.suppressSketchTitleSync = true;
        this.sketchTitleBox.setValue(initialSketchTitle);
        this.suppressSketchTitleSync = false;
        this.lastSyncedSketchTitle = normalizeTitle(initialSketchTitle);
        updatePageButtons();
    }

    private void sendMenuButton(int id) {
        if (id == SketchBookMenu.BUTTON_PREV_PAGE || id == SketchBookMenu.BUTTON_NEXT_PAGE) {
            int page = this.menu.getCurrentPage();
            int max = Math.max(0, this.menu.getPageCount() - 1);
            int target = id == SketchBookMenu.BUTTON_PREV_PAGE ? Math.max(0, page - 1) : Math.min(max, page + 1);
            if (target != page) {
                this.menu.setClientPage(target);
                updatePageButtons();
                this.previewRequestKey = "";
            }
        }
        if (this.minecraft != null && this.minecraft.gameMode != null) {
            this.minecraft.gameMode.handleInventoryButtonClick(this.menu.containerId, id);
        }
    }

    @Override
    protected void renderBg(GuiGraphics guiGraphics, float partialTick, int mouseX, int mouseY) {
        int x = this.leftPos;
        int y = this.topPos;
        int previewX = x + (this.imageWidth - PREVIEW_W) / 2;
        guiGraphics.blit(RenderType::guiTextured, BOOK_TEXTURE, x, y, 0.0F, 0.0F, this.imageWidth, this.imageHeight, 256, 256);
        guiGraphics.fill(previewX, y + 49, previewX + PREVIEW_W, y + 49 + PREVIEW_H, 0xFF161A20);
        renderPreview(guiGraphics, previewX, y + 49);
    }

    @Override
    protected void renderLabels(GuiGraphics guiGraphics, int mouseX, int mouseY) {
        String pageText = Component.translatable("ui.paintertable.sketch_book.page", this.menu.getCurrentPage() + 1, this.menu.getPageCount()).getString();
        int pageX = (this.imageWidth - this.font.width(pageText)) / 2;
        guiGraphics.drawString(this.font, pageText, pageX, 32, 0x3F3F3F, false);
    }

    @Override
    public void render(GuiGraphics guiGraphics, int mouseX, int mouseY, float partialTick) {
        updatePreviewState();
        syncTitleFromMenu();
        syncSketchTitleFromMenu();
        updatePageButtons();
        this.renderBackground(guiGraphics, mouseX, mouseY, partialTick);
        super.render(guiGraphics, mouseX, mouseY, partialTick);
        this.renderTooltip(guiGraphics, mouseX, mouseY);
    }

    @Override
    public void removed() {
        flushTitleToServer();
        flushSketchTitleToServer();
        super.removed();
        releasePreviewTexture();
        if (this.previewFuture != null) {
            this.previewFuture.cancel(true);
            this.previewFuture = null;
        }
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (((this.titleBox != null && this.titleBox.isFocused()) || (this.sketchTitleBox != null && this.sketchTitleBox.isFocused())) && this.minecraft != null
            && this.minecraft.options.keyInventory.matches(keyCode, scanCode)) {
            return true;
        }
        if (keyCode == 257 || keyCode == 335) {
            if (this.titleBox != null && this.titleBox.isFocused()) {
                flushTitleToServer();
                return true;
            }
            if (this.sketchTitleBox != null && this.sketchTitleBox.isFocused()) {
                flushSketchTitleToServer();
                return true;
            }
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    @Override
    public boolean charTyped(char codePoint, int modifiers) {
        if (this.sketchTitleBox != null && this.sketchTitleBox.isFocused()) {
            return this.sketchTitleBox.charTyped(codePoint, modifiers);
        }
        return super.charTyped(codePoint, modifiers);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        boolean clicked = super.mouseClicked(mouseX, mouseY, button);
        if (this.sketchTitleBox != null && this.titleBox != null && this.sketchTitleBox.isFocused()) {
            this.titleBox.setFocused(false);
        }
        if (this.titleBox != null && this.sketchTitleBox != null && this.titleBox.isFocused()) {
            this.sketchTitleBox.setFocused(false);
        }
        return clicked;
    }

    private void onSketchTitleChanged(String value) {
        if (this.suppressSketchTitleSync) {
            return;
        }
        String normalized = normalizeTitle(value);
        if (normalized.equals(this.lastSyncedSketchTitle)) {
            return;
        }
        this.lastSyncedSketchTitle = normalized;
        PacketDistributor.sendToServer(new RenameSketchInBookPayload(this.menu.containerId, normalized));
    }

    private void syncSketchTitleFromMenu() {
        if (this.sketchTitleBox == null || this.sketchTitleBox.isFocused()) {
            return;
        }
        String menuTitle = normalizeTitle(this.menu.getCurrentSketchCustomTitle());
        String boxTitle = normalizeTitle(this.sketchTitleBox.getValue());
        if (menuTitle.equals(boxTitle)) {
            return;
        }
        this.suppressSketchTitleSync = true;
        this.sketchTitleBox.setValue(menuTitle);
        this.suppressSketchTitleSync = false;
        this.lastSyncedSketchTitle = menuTitle;
    }

    private void flushSketchTitleToServer() {
        if (this.sketchTitleBox == null) {
            return;
        }
        String normalized = normalizeTitle(this.sketchTitleBox.getValue());
        if (normalized.equals(this.lastSyncedSketchTitle)) {
            return;
        }
        this.lastSyncedSketchTitle = normalized;
        PacketDistributor.sendToServer(new RenameSketchInBookPayload(this.menu.containerId, normalized));
    }

    private void updatePreviewState() {
        ItemStack sketch = this.menu.getCurrentPageSketch();
        String imageId = PainterTableMenu.extractImageIdFromSketch(sketch);
        String url = PainterTableMenu.extractUrlFromPaper(sketch);
        int mapW = Math.max(1, readSketchInt(sketch, ModDataComponents.SKETCH_WIDTH, 1));
        int mapH = Math.max(1, readSketchInt(sketch, ModDataComponents.SKETCH_HEIGHT, 1));
        boolean dither = readSketchBool(sketch, ModDataComponents.SKETCH_DITHER, true);
        this.previewMapsX = mapW;
        this.previewMapsY = mapH;
        String key = (imageId == null ? (url == null ? "" : url) : "id:" + imageId) + "|" + mapW + "|" + mapH + "|" + (dither ? "1" : "0");

        if (!key.equals(this.previewRequestKey)) {
            this.previewRequestKey = key;
            if (this.previewFuture != null) {
                this.previewFuture.cancel(true);
                this.previewFuture = null;
            }
            if ((imageId == null || imageId.isBlank()) && (url == null || url.isBlank())) {
                releasePreviewTexture();
                return;
            }
            PreviewData cached = PREVIEW_CACHE.get(key);
            if (cached != null && cached.error() == null && cached.width() > 0 && cached.height() > 0) {
                applyPreviewTexture(cached);
                return;
            }
            String requestKey = this.previewRequestKey;
            this.previewFuture = CompletableFuture.supplyAsync(() -> loadPreview(requestKey, imageId, url, mapW, mapH, dither), Util.backgroundExecutor());
        }

        if (this.previewFuture != null && this.previewFuture.isDone()) {
            PreviewData data;
            try {
                data = this.previewFuture.join();
            } catch (Exception e) {
                this.previewFuture = null;
                releasePreviewTexture();
                return;
            }
            this.previewFuture = null;
            if (!this.previewRequestKey.equals(data.key())) {
                return;
            }
            if (data.error() != null) {
                releasePreviewTexture();
                return;
            }
            applyPreviewTexture(data);
            PREVIEW_CACHE.put(data.key(), data);
        }
    }

    private PreviewData loadPreview(String key, String imageId, String url, int mapW, int mapH, boolean dither) {
        int targetW = Math.max(1, Math.min(PREVIEW_MAX_SIDE, mapW * PREVIEW_PIXELS_PER_MAP));
        int targetH = Math.max(1, Math.min(PREVIEW_MAX_SIDE, mapH * PREVIEW_PIXELS_PER_MAP));
        BufferedImage source;
        if (imageId != null && !imageId.isBlank()) {
            source = MapArtImageService.loadScaledCachedImage(imageId, targetW, targetH);
            if (source == null) {
                return PreviewData.error(key, "cache_miss");
            }
        } else {
            MapArtImageService.UrlLoadResult remote = MapArtImageService.loadScaledImageFromUrlDetailed(url, targetW, targetH);
            source = remote.image();
            if (source == null) {
                return PreviewData.error(key, remote.error() == null ? "load_failed" : remote.error());
            }
        }
        BufferedImage quantized = MapPaletteQuantizer.quantizeForPreview(source, dither);
        BufferedImage grayscale = toGrayscale(quantized);
        CanvasBuild canvasBuild = buildPreviewCanvas(grayscale, PREVIEW_CANVAS_RES, PREVIEW_CANVAS_RES);
        BufferedImage canvas = canvasBuild.image();
        int[] argb = canvas.getRGB(0, 0, canvas.getWidth(), canvas.getHeight(), null, 0, canvas.getWidth());
        return PreviewData.ok(key, argb, canvas.getWidth(), canvas.getHeight(), canvasBuild.srcX(), canvasBuild.srcY(), canvasBuild.srcW(), canvasBuild.srcH());
    }

    private void applyPreviewTexture(PreviewData data) {
        releasePreviewTexture();
        NativeImage image = new NativeImage(data.width(), data.height(), true);
        int idx = 0;
        for (int y = 0; y < data.height(); y++) {
            for (int x = 0; x < data.width(); x++) {
                int argb = data.argb()[idx++];
                image.setPixel(x, y, argb);
            }
        }
        this.previewTexture = new DynamicTexture(image);
        this.previewTexture.setFilter(false, false);
        this.minecraft.getTextureManager().register(PREVIEW_TEXTURE_ID, this.previewTexture);
        this.previewTextureId = PREVIEW_TEXTURE_ID;
        this.previewWidth = data.width();
        this.previewHeight = data.height();
        this.previewSrcX = data.srcX();
        this.previewSrcY = data.srcY();
        this.previewSrcW = data.srcW();
        this.previewSrcH = data.srcH();
    }

    private void renderPreview(GuiGraphics guiGraphics, int x, int y) {
        if (this.previewTextureId == null || this.previewWidth <= 0 || this.previewHeight <= 0) {
            return;
        }
        int mapsX = Math.max(1, this.previewMapsX);
        int mapsY = Math.max(1, this.previewMapsY);
        int cell = Math.max(1, Math.min(PREVIEW_W / mapsX, PREVIEW_H / mapsY));
        int drawW = Math.max(1, cell * mapsX);
        int drawH = Math.max(1, cell * mapsY);
        int drawX = x + (PREVIEW_W - drawW) / 2;
        int drawY = y + (PREVIEW_H - drawH) / 2;
        guiGraphics.enableScissor(x, y, x + PREVIEW_W, y + PREVIEW_H);
        guiGraphics.pose().pushPose();
        guiGraphics.pose().translate(drawX, drawY, 0.0F);
        guiGraphics.pose().scale(drawW / (float) Math.max(1, this.previewSrcW), drawH / (float) Math.max(1, this.previewSrcH), 1.0F);
        guiGraphics.blit(
            RenderType::guiTextured,
            this.previewTextureId,
            0,
            0,
            (float) this.previewSrcX,
            (float) this.previewSrcY,
            this.previewSrcW,
            this.previewSrcH,
            this.previewWidth,
            this.previewHeight
        );
        guiGraphics.pose().popPose();
        guiGraphics.disableScissor();
        guiGraphics.fill(drawX, drawY, drawX + drawW, drawY + 1, PREVIEW_GRID_COLOR);
        guiGraphics.fill(drawX, drawY + drawH - 1, drawX + drawW, drawY + drawH, PREVIEW_GRID_COLOR);
        guiGraphics.fill(drawX, drawY, drawX + 1, drawY + drawH, PREVIEW_GRID_COLOR);
        guiGraphics.fill(drawX + drawW - 1, drawY, drawX + drawW, drawY + drawH, PREVIEW_GRID_COLOR);
    }

    private void releasePreviewTexture() {
        if (this.previewTextureId != null && this.minecraft != null) {
            this.minecraft.getTextureManager().release(this.previewTextureId);
            this.previewTextureId = null;
        }
        if (this.previewTexture != null) {
            this.previewTexture.close();
            this.previewTexture = null;
        }
        this.previewWidth = 0;
        this.previewHeight = 0;
        this.previewSrcX = 0;
        this.previewSrcY = 0;
        this.previewSrcW = 0;
        this.previewSrcH = 0;
    }

    private void updatePageButtons() {
        if (this.prevPageButton == null || this.nextPageButton == null) {
            return;
        }
        int page = this.menu.getCurrentPage();
        int pageCount = this.menu.getPageCount();
        this.prevPageButton.visible = page > 0;
        this.nextPageButton.visible = page < pageCount - 1;
    }

    private void onTitleChanged(String value) {
        if (this.suppressTitleSync) {
            return;
        }
        String normalized = normalizeTitle(value);
        if (normalized.equals(this.lastSyncedTitle)) {
            return;
        }
        this.lastSyncedTitle = normalized;
        PacketDistributor.sendToServer(new RenameSketchBookPayload(this.menu.containerId, normalized));
    }

    private void syncTitleFromMenu() {
        if (this.titleBox == null || this.titleBox.isFocused()) {
            return;
        }
        String menuTitle = normalizeTitle(this.menu.getBookCustomTitle());
        String boxTitle = normalizeTitle(this.titleBox.getValue());
        if (menuTitle.equals(boxTitle)) {
            return;
        }
        this.suppressTitleSync = true;
        this.titleBox.setValue(menuTitle);
        this.suppressTitleSync = false;
        this.lastSyncedTitle = menuTitle;
    }

    private void flushTitleToServer() {
        if (this.titleBox == null) {
            return;
        }
        String normalized = normalizeTitle(this.titleBox.getValue());
        if (normalized.equals(this.lastSyncedTitle)) {
            return;
        }
        this.lastSyncedTitle = normalized;
        PacketDistributor.sendToServer(new RenameSketchBookPayload(this.menu.containerId, normalized));
    }

    private static String normalizeTitle(String value) {
        return value == null ? "" : value.trim();
    }

    private static int readSketchInt(ItemStack sketch, net.neoforged.neoforge.registries.DeferredHolder<net.minecraft.core.component.DataComponentType<?>, net.minecraft.core.component.DataComponentType<Integer>> component, int fallback) {
        Integer value = sketch.get(component);
        return value == null ? fallback : value;
    }

    private static boolean readSketchBool(ItemStack sketch, net.neoforged.neoforge.registries.DeferredHolder<net.minecraft.core.component.DataComponentType<?>, net.minecraft.core.component.DataComponentType<Boolean>> component, boolean fallback) {
        Boolean value = sketch.get(component);
        return value == null ? fallback : value;
    }

    private static CanvasBuild buildPreviewCanvas(BufferedImage source, int canvasWidth, int canvasHeight) {
        int srcW = source.getWidth();
        int srcH = source.getHeight();
        if (srcW <= 0 || srcH <= 0) {
            return new CanvasBuild(source, 0, 0, Math.max(1, source.getWidth()), Math.max(1, source.getHeight()));
        }
        BufferedImage out = new BufferedImage(canvasWidth, canvasHeight, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = out.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_NEAREST_NEIGHBOR);
        g.setColor(new java.awt.Color(0x161A20));
        g.fillRect(0, 0, canvasWidth, canvasHeight);
        double scale = Math.min(canvasWidth / (double) srcW, canvasHeight / (double) srcH);
        int dstW = Math.max(1, (int) Math.round(srcW * scale));
        int dstH = Math.max(1, (int) Math.round(srcH * scale));
        int dstX = (canvasWidth - dstW) / 2;
        int dstY = (canvasHeight - dstH) / 2;
        g.drawImage(source, dstX, dstY, dstW, dstH, null);
        g.dispose();
        return new CanvasBuild(out, dstX, dstY, dstW, dstH);
    }

    private static BufferedImage toGrayscale(BufferedImage source) {
        int w = source.getWidth();
        int h = source.getHeight();
        BufferedImage out = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                int argb = source.getRGB(x, y);
                int a = (argb >>> 24) & 0xFF;
                int r = (argb >>> 16) & 0xFF;
                int g = (argb >>> 8) & 0xFF;
                int b = argb & 0xFF;
                int luma = (r * 299 + g * 587 + b * 114) / 1000;
                out.setRGB(x, y, (a << 24) | (luma << 16) | (luma << 8) | luma);
            }
        }
        return out;
    }

    private record PreviewData(String key, int[] argb, int width, int height, int srcX, int srcY, int srcW, int srcH, String error) {
        static PreviewData ok(String key, int[] argb, int width, int height, int srcX, int srcY, int srcW, int srcH) {
            return new PreviewData(key, argb, width, height, srcX, srcY, srcW, srcH, null);
        }

        static PreviewData error(String key, String error) {
            return new PreviewData(key, new int[0], 0, 0, 0, 0, 0, 0, error == null ? "error" : error);
        }
    }

    private record CanvasBuild(BufferedImage image, int srcX, int srcY, int srcW, int srcH) {
    }
}
