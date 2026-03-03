package me.vital1ks.paintertable.menu;

import com.mojang.blaze3d.platform.NativeImage;
import me.vital1ks.paintertable.PainterTable;
import me.vital1ks.paintertable.block.entity.PainterTableBlockEntity;
import me.vital1ks.paintertable.image.MapArtImageService;
import me.vital1ks.paintertable.image.MapPaletteQuantizer;
import net.minecraft.Util;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.entity.player.Inventory;

import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.CompletableFuture;

public class PainterTableScreen extends AbstractContainerScreen<PainterTableMenu> {
    private static final ResourceLocation CONTAINER_TEXTURE = ResourceLocation.withDefaultNamespace("textures/gui/container/generic_54.png");
    private static final int DYE_CAPACITY = 100;
    private static final int PREVIEW_PANEL_W = 100;
    private static final int PREVIEW_PANEL_H = 100;
    private static final int PREVIEW_INNER_W = 88;
    private static final int PREVIEW_INNER_H = 88;
    private static final int PREVIEW_PIXELS_PER_MAP = 128;
    private static final int PREVIEW_CANVAS_RES = 2048;
    private static final int PREVIEW_MAX_SIDE = 2048;
    private static final int PREVIEW_CACHE_LIMIT = 2;
    private static final Map<String, PreviewData> PREVIEW_CACHE = Collections.synchronizedMap(new LinkedHashMap<>(32, 0.75f, true) {
        @Override
        protected boolean removeEldestEntry(Map.Entry<String, PreviewData> eldest) {
            return size() > PREVIEW_CACHE_LIMIT;
        }
    });

    private Button widthMinusButton;
    private Button widthPlusButton;
    private Button heightMinusButton;
    private Button heightPlusButton;
    private Button ditherButton;
    private Button drawButton;
    private CompletableFuture<PreviewData> previewFuture;
    private String previewRequestKey = "";
    private String previewAppliedKey = "";
    private String previewError;
    private ResourceLocation previewTextureId;
    private DynamicTexture previewTexture;
    private int previewWidth;
    private int previewHeight;
    private int previewSrcX;
    private int previewSrcY;
    private int previewSrcW;
    private int previewSrcH;

    public PainterTableScreen(PainterTableMenu menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title);
        this.imageWidth = 176;
        this.imageHeight = 168;
        this.inventoryLabelY = this.imageHeight - 94;
    }

    @Override
    protected void init() {
        super.init();

        int x = this.leftPos;
        int y = this.topPos;

        this.widthMinusButton = this.addRenderableWidget(
            Button.builder(Component.literal("-"), b -> sendMenuButton(PainterTableMenu.BUTTON_WIDTH_MINUS))
                .bounds(x + 10, y + 54, 20, 20)
                .build()
        );
        this.widthPlusButton = this.addRenderableWidget(
            Button.builder(Component.literal("+"), b -> sendMenuButton(PainterTableMenu.BUTTON_WIDTH_PLUS))
                .bounds(x + 32, y + 54, 20, 20)
                .build()
        );
        this.heightMinusButton = this.addRenderableWidget(
            Button.builder(Component.literal("-"), b -> sendMenuButton(PainterTableMenu.BUTTON_HEIGHT_MINUS))
                .bounds(x + 68, y + 54, 20, 20)
                .build()
        );
        this.heightPlusButton = this.addRenderableWidget(
            Button.builder(Component.literal("+"), b -> sendMenuButton(PainterTableMenu.BUTTON_HEIGHT_PLUS))
                .bounds(x + 90, y + 54, 20, 20)
                .build()
        );
        this.ditherButton = this.addRenderableWidget(
            Button.builder(Component.empty(), b -> sendMenuButton(PainterTableMenu.BUTTON_DITHER_TOGGLE))
                .bounds(x + 114, y + 54, 24, 20)
                .build()
        );
        this.drawButton = this.addRenderableWidget(
            Button.builder(Component.translatable("ui.paintertable.draw_button"), b -> sendMenuButton(PainterTableMenu.BUTTON_DRAW))
                .bounds(x + 142, y + 54, 28, 20)
                .build()
        );
    }

    private void sendMenuButton(int id) {
        if (this.minecraft != null && this.minecraft.gameMode != null) {
            this.minecraft.gameMode.handleInventoryButtonClick(this.menu.containerId, id);
        }
    }

    @Override
    protected void renderBg(GuiGraphics guiGraphics, float partialTick, int mouseX, int mouseY) {
        int x = (this.width - this.imageWidth) / 2;
        int y = (this.height - this.imageHeight) / 2;
        int previewPanelX = x + this.imageWidth + 8;
        int previewPanelY = y + 4;

        guiGraphics.fill(x - 4, y - 4, x + this.imageWidth + 4, y + this.imageHeight + 4, 0xAA101318);
        guiGraphics.fill(x + 6, y + 52, x + this.imageWidth - 6, y + 76, 0x66385A72);

        guiGraphics.blit(CONTAINER_TEXTURE, x, y, 0, 0, this.imageWidth, 71);
        guiGraphics.blit(CONTAINER_TEXTURE, x, y + 71, 0, 126, this.imageWidth, 96);

        renderDyeBar(guiGraphics, x + 22, y + 26, this.menu.getStoredCyan(), 0xFF35D6D2);
        renderDyeBar(guiGraphics, x + 40, y + 26, this.menu.getStoredMagenta(), 0xFFD53ACD);
        renderDyeBar(guiGraphics, x + 58, y + 26, this.menu.getStoredYellow(), 0xFFE7D53A);
        renderDyeBar(guiGraphics, x + 76, y + 26, this.menu.getStoredBlack(), 0xFF303030);

        guiGraphics.fill(previewPanelX, previewPanelY, previewPanelX + PREVIEW_PANEL_W, previewPanelY + PREVIEW_PANEL_H, 0xD0121418);
        guiGraphics.fill(previewPanelX + 1, previewPanelY + 1, previewPanelX + PREVIEW_PANEL_W - 1, previewPanelY + PREVIEW_PANEL_H - 1, 0xFF222931);

        renderPreviewTexture(guiGraphics, previewPanelX + 6, previewPanelY + 8);
    }

    private void renderDyeBar(GuiGraphics guiGraphics, int x, int y, int stored, int fillColor) {
        int barWidth = 3;
        int barHeight = 16;
        int clamped = Math.max(0, Math.min(DYE_CAPACITY, stored));
        int fillHeight = (int) Math.round((clamped / (double) DYE_CAPACITY) * barHeight);

        guiGraphics.fill(x, y, x + barWidth, y + barHeight, 0xFF1A1E24);
        if (fillHeight > 0) {
            guiGraphics.fill(x, y + (barHeight - fillHeight), x + barWidth, y + barHeight, fillColor);
        }
    }

    @Override
    protected void renderLabels(GuiGraphics guiGraphics, int mouseX, int mouseY) {
        guiGraphics.drawString(this.font, Component.translatable("container.paintertable.painter_table").withStyle(ChatFormatting.AQUA), this.titleLabelX, this.titleLabelY, 0xFFFFFF, false);
        guiGraphics.drawString(this.font, Component.literal("CMYK"), 10, 10, 0xA7D9FF, false);
        guiGraphics.drawString(this.font, Component.literal("URL"), 101, 10, 0xA7D9FF, false);
        guiGraphics.drawString(this.font, Component.literal("Result"), 147, 10, 0xA7D9FF, false);
        guiGraphics.drawString(this.font, Component.literal("W:" + this.menu.getSelectedWidth()), 10, 46, 0xD7E5EF, false);
        guiGraphics.drawString(this.font, Component.literal("H:" + this.menu.getSelectedHeight()), 68, 46, 0xD7E5EF, false);
        guiGraphics.drawString(this.font, this.playerInventoryTitle, this.inventoryLabelX, this.inventoryLabelY, 0x404040, false);
        guiGraphics.drawString(this.font, Component.literal("Preview"), this.imageWidth + 14, 8, 0xD7E5EF, false);
        if (this.previewError != null && !this.previewError.isBlank()) {
            guiGraphics.drawString(this.font, Component.literal("No image"), this.imageWidth + 18, 20, 0xE07070, false);
        }
    }

    @Override
    public void render(GuiGraphics guiGraphics, int mouseX, int mouseY, float partialTick) {
        boolean drawing = this.menu.isDrawing();
        if (this.ditherButton != null) {
            this.ditherButton.setMessage(Component.literal(this.menu.isImproveImageEnabled() ? "ON" : "OFF"));
            this.ditherButton.active = !drawing;
        }
        if (this.drawButton != null) {
            this.drawButton.setMessage(Component.literal(drawing ? "Cancel" : "Draw"));
        }
        if (this.widthMinusButton != null) {
            this.widthMinusButton.active = !drawing;
        }
        if (this.widthPlusButton != null) {
            this.widthPlusButton.active = !drawing;
        }
        if (this.heightMinusButton != null) {
            this.heightMinusButton.active = !drawing;
        }
        if (this.heightPlusButton != null) {
            this.heightPlusButton.active = !drawing;
        }
        updatePreviewState();
        this.renderBackground(guiGraphics, mouseX, mouseY, partialTick);
        super.render(guiGraphics, mouseX, mouseY, partialTick);
        this.renderTooltip(guiGraphics, mouseX, mouseY);
    }

    @Override
    public void removed() {
        super.removed();
        releasePreviewTexture();
        if (this.previewFuture != null) {
            this.previewFuture.cancel(true);
            this.previewFuture = null;
        }
    }

    private void updatePreviewState() {
        if (this.minecraft == null) {
            return;
        }

        ItemStack urlStack = this.menu.getSlot(PainterTableBlockEntity.URL_SLOT).getItem();
        String url = PainterTableMenu.extractUrlFromPaper(urlStack);
        int mapW = Math.max(1, this.menu.isDrawing() ? this.menu.getDrawWidth() : this.menu.getSelectedWidth());
        int mapH = Math.max(1, this.menu.isDrawing() ? this.menu.getDrawHeight() : this.menu.getSelectedHeight());
        boolean dither = this.menu.isImproveImageEnabled();
        String key = (url == null ? "" : url) + "|" + mapW + "|" + mapH + "|" + (dither ? "1" : "0");

        if (!key.equals(this.previewRequestKey)) {
            this.previewRequestKey = key;
            this.previewError = null;
            if (this.previewFuture != null) {
                this.previewFuture.cancel(true);
                this.previewFuture = null;
            }
            if (url == null || url.isBlank()) {
                this.previewAppliedKey = "";
                releasePreviewTexture();
                return;
            }
            PreviewData cached = PREVIEW_CACHE.get(key);
            if (cached != null && cached.error() == null && cached.width() > 0 && cached.height() > 0) {
                applyPreviewTexture(cached);
                this.previewAppliedKey = key;
                return;
            }
            final String requestKey = this.previewRequestKey;
            this.previewFuture = CompletableFuture.supplyAsync(() -> loadPreview(requestKey, url, mapW, mapH, dither), Util.backgroundExecutor());
        }

        if (this.previewFuture != null && this.previewFuture.isDone()) {
            PreviewData data;
            try {
                data = this.previewFuture.join();
            } catch (Exception e) {
                PainterTable.LOGGER.warn("Preview generation failed", e);
                this.previewError = "preview_failed";
                this.previewFuture = null;
                return;
            }
            this.previewFuture = null;
            if (!this.previewRequestKey.equals(data.key())) {
                return;
            }
            if (data.error() != null) {
                this.previewError = data.error();
                this.previewAppliedKey = "";
                releasePreviewTexture();
                return;
            }
            applyPreviewTexture(data);
            PREVIEW_CACHE.put(data.key(), data);
            this.previewAppliedKey = data.key();
            this.previewError = null;
        }
    }

    private PreviewData loadPreview(String key, String url, int mapsX, int mapsY, boolean dither) {
        int targetW = Math.max(1, Math.min(PREVIEW_MAX_SIDE, mapsX * PREVIEW_PIXELS_PER_MAP));
        int targetH = Math.max(1, Math.min(PREVIEW_MAX_SIDE, mapsY * PREVIEW_PIXELS_PER_MAP));

        MapArtImageService.UrlLoadResult loaded = MapArtImageService.loadScaledImageFromUrlDetailed(url, targetW, targetH);
        if (loaded.image() == null) {
            return PreviewData.error(key, loaded.error() == null ? "load_failed" : loaded.error());
        }
        BufferedImage quantized = MapPaletteQuantizer.quantizeForPreview(loaded.image(), dither);
        CanvasBuild canvasBuild = buildPreviewCanvas(quantized, PREVIEW_CANVAS_RES, PREVIEW_CANVAS_RES);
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
                int a = (argb >>> 24) & 0xFF;
                int r = (argb >>> 16) & 0xFF;
                int g = (argb >>> 8) & 0xFF;
                int b = argb & 0xFF;
                int abgr = (a << 24) | (b << 16) | (g << 8) | r;
                image.setPixelRGBA(x, y, abgr);
            }
        }

        this.previewTexture = new DynamicTexture(image);
        this.previewTexture.setFilter(false, false);
        this.previewTextureId = this.minecraft.getTextureManager().register("paintertable_preview", this.previewTexture);
        this.previewWidth = data.width();
        this.previewHeight = data.height();
        this.previewSrcX = data.srcX();
        this.previewSrcY = data.srcY();
        this.previewSrcW = data.srcW();
        this.previewSrcH = data.srcH();
    }

    private void renderPreviewTexture(GuiGraphics guiGraphics, int x, int y) {
        if (this.previewTextureId == null || this.previewWidth <= 0 || this.previewHeight <= 0) {
            return;
        }
        int mapsX = Math.max(1, this.menu.isDrawing() ? this.menu.getDrawWidth() : this.menu.getSelectedWidth());
        int mapsY = Math.max(1, this.menu.isDrawing() ? this.menu.getDrawHeight() : this.menu.getSelectedHeight());
        int cell = Math.max(1, Math.min(PREVIEW_INNER_W / mapsX, PREVIEW_INNER_H / mapsY));
        int drawW = Math.max(1, cell * mapsX);
        int drawH = Math.max(1, cell * mapsY);
        int drawX = x + (PREVIEW_INNER_W - drawW) / 2;
        int drawY = y + (PREVIEW_INNER_H - drawH) / 2;

        guiGraphics.enableScissor(x, y, x + PREVIEW_INNER_W, y + PREVIEW_INNER_H);
        guiGraphics.pose().pushPose();
        guiGraphics.pose().translate(drawX, drawY, 0.0F);
        guiGraphics.pose().scale(drawW / (float) Math.max(1, this.previewSrcW), drawH / (float) Math.max(1, this.previewSrcH), 1.0F);
        guiGraphics.blit(this.previewTextureId, 0, 0, this.previewSrcX, this.previewSrcY, this.previewSrcW, this.previewSrcH, this.previewWidth, this.previewHeight);
        guiGraphics.pose().popPose();

        if (this.menu.isDrawing()) {
            int completed = Math.max(0, Math.min(this.menu.getDrawCompletedMaps(), this.menu.getDrawTotalMaps()));
            for (int i = 0; i < completed; i++) {
                int tileX = i % mapsX;
                int tileY = i / mapsX;
                int x0 = drawX + tileX * cell;
                int y0 = drawY + tileY * cell;
                guiGraphics.fill(x0, y0, x0 + cell, y0 + cell, 0x6633FF66);
            }
        }

        for (int gx = 1; gx < mapsX; gx++) {
            int px = drawX + (gx * drawW) / mapsX;
            guiGraphics.fill(px, drawY, px + 1, drawY + drawH, 0xC0000000);
        }
        for (int gy = 1; gy < mapsY; gy++) {
            int py = drawY + (gy * drawH) / mapsY;
            guiGraphics.fill(drawX, py, drawX + drawW, py + 1, 0xC0000000);
        }
        guiGraphics.fill(drawX, drawY, drawX + drawW, drawY + 1, 0xE0FFFFFF);
        guiGraphics.fill(drawX, drawY + drawH - 1, drawX + drawW, drawY + drawH, 0xE0FFFFFF);
        guiGraphics.fill(drawX, drawY, drawX + 1, drawY + drawH, 0xE0FFFFFF);
        guiGraphics.fill(drawX + drawW - 1, drawY, drawX + drawW, drawY + drawH, 0xE0FFFFFF);
        guiGraphics.disableScissor();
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
