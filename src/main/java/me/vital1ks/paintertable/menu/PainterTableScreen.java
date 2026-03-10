package me.vital1ks.paintertable.menu;

import com.mojang.blaze3d.platform.NativeImage;
import me.vital1ks.paintertable.PainterTable;
import me.vital1ks.paintertable.block.entity.PainterTableBlockEntity;
import me.vital1ks.paintertable.image.MapArtImageService;
import me.vital1ks.paintertable.image.MapPaletteQuantizer;
import me.vital1ks.paintertable.item.SketchBookData;
import me.vital1ks.paintertable.network.UpdateSketchSelectionPayload;
import me.vital1ks.paintertable.registry.ModBlocks;
import me.vital1ks.paintertable.registry.ModDataComponents;
import net.minecraft.Util;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.entity.player.Inventory;
import net.neoforged.neoforge.network.PacketDistributor;

import javax.annotation.Nullable;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.function.BooleanSupplier;
import java.util.function.IntSupplier;

public class PainterTableScreen extends AbstractContainerScreen<PainterTableMenu> {
    private static final ResourceLocation CONTAINER_TEXTURE = ResourceLocation.fromNamespaceAndPath(PainterTable.MODID, "textures/gui/painter_table.png");
    private static final ResourceLocation PREVIEW_TEXTURE_ID = ResourceLocation.fromNamespaceAndPath(PainterTable.MODID, "dynamic/paintertable_preview");
    private static final int PREVIEW_PANEL_W = 96;
    private static final int PREVIEW_PANEL_H = 96;
    private static final int PREVIEW_INNER_W = 96;
    private static final int PREVIEW_INNER_H = 96;
    private static final int PREVIEW_PIXELS_PER_MAP = 128;
    private static final int PREVIEW_CANVAS_RES = 2048;
    private static final int PREVIEW_MAX_SIDE = 2048;
    private static final int PREVIEW_GRID_COLOR = 0xC0000000;
    private static final int PREVIEW_CACHE_LIMIT = 2;
    private static final int PROGRESS_U = 0;
    private static final int PROGRESS_V = 228;
    private static final int PROGRESS_W = 24;
    private static final int PROGRESS_H = 17;
    private static final int PROGRESS_X = 80;
    private static final int PROGRESS_Y = 40;
    private static final int GUI_BUTTON_TEX_Y = 206;
    private static final int GUI_BUTTON_U_NORMAL = 0;
    private static final int GUI_BUTTON_U_DISABLED = 44;
    private static final int GUI_BUTTON_U_HOVER = 66;
    private static final int GUI_ICON_U_HEIGHT = 88;
    private static final int GUI_ICON_U_WIDTH = 111;
    private static final int GUI_ICON_U_DRAW = 134;
    private static final int GUI_ICON_U_CANCEL = 157;
    private static final int GUI_BUTTON_SIZE = 22;
    private static final Map<String, PreviewData> PREVIEW_CACHE = Collections.synchronizedMap(new LinkedHashMap<>(32, 0.75f, true) {
        @Override
        protected boolean removeEldestEntry(Map.Entry<String, PreviewData> eldest) {
            return size() > PREVIEW_CACHE_LIMIT;
        }
    });

    private Button heightButton;
    private Button widthButton;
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
        this.imageWidth = 256;
        this.imageHeight = 206;
        this.inventoryLabelY = this.imageHeight - 94;
    }

    @Override
    protected void init() {
        super.init();

        int x = this.leftPos;
        int y = this.topPos;

        this.heightButton = this.addRenderableWidget(
            new GuiTextureButton(
                x + 11,
                y + 84,
                GUI_ICON_U_HEIGHT,
                b -> sendMenuButton(PainterTableMenu.BUTTON_HEIGHT_PLUS),
                b -> sendMenuButton(PainterTableMenu.BUTTON_HEIGHT_MINUS),
                () -> !this.menu.isDrawing() && this.menu.hasSketchInSlot()
            )
        );
        this.widthButton = this.addRenderableWidget(
            new GuiTextureButton(
                x + 41,
                y + 84,
                GUI_ICON_U_WIDTH,
                b -> sendMenuButton(PainterTableMenu.BUTTON_WIDTH_PLUS),
                b -> sendMenuButton(PainterTableMenu.BUTTON_WIDTH_MINUS),
                () -> !this.menu.isDrawing() && this.menu.hasSketchInSlot()
            )
        );
        this.drawButton = this.addRenderableWidget(
            new GuiTextureButton(
                x + 117,
                y + 84,
                () -> this.menu.isDrawing() ? GUI_ICON_U_CANCEL : GUI_ICON_U_DRAW,
                b -> sendMenuButton(PainterTableMenu.BUTTON_DRAW),
                null,
                () -> true
            )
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
        int previewPanelX = x + 149;
        int previewPanelY = y + 9;

        guiGraphics.blit(RenderType::guiTextured, CONTAINER_TEXTURE, x, y, 0.0F, 0.0F, this.imageWidth, this.imageHeight, 256, 256);
        renderDrawProgress(guiGraphics, x + PROGRESS_X, y + PROGRESS_Y);

        renderPreviewTexture(guiGraphics, previewPanelX, previewPanelY);
    }

    @Override
    protected void renderLabels(GuiGraphics guiGraphics, int mouseX, int mouseY) {
        guiGraphics.drawString(this.font, Component.translatable("container.paintertable.painter_table"), this.titleLabelX, this.titleLabelY, 0x404040, false);
        guiGraphics.drawString(this.font, this.playerInventoryTitle, this.inventoryLabelX + 38, this.inventoryLabelY, 0x404040, false);
    }

    @Override
    public void render(GuiGraphics guiGraphics, int mouseX, int mouseY, float partialTick) {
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
        String imageId = PainterTableMenu.extractImageIdFromSketch(urlStack);
        String url = PainterTableMenu.extractUrlFromPaper(urlStack);
        int mapW = Math.max(1, this.menu.isDrawing() ? this.menu.getDrawWidth() : this.menu.getSelectedWidth());
        int mapH = Math.max(1, this.menu.isDrawing() ? this.menu.getDrawHeight() : this.menu.getSelectedHeight());
        boolean dither = this.menu.isImproveImageEnabled();
        String imageSourceKey = imageId == null ? (url == null ? "" : url) : ("id:" + imageId);
        String key = imageSourceKey + "|" + mapW + "|" + mapH + "|" + (dither ? "1" : "0");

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
            this.previewFuture = CompletableFuture.supplyAsync(() -> loadPreview(requestKey, imageId, url, mapW, mapH, dither), Util.backgroundExecutor());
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

    private PreviewData loadPreview(String key, String imageId, String url, int mapsX, int mapsY, boolean dither) {
        int targetW = Math.max(1, Math.min(PREVIEW_MAX_SIDE, mapsX * PREVIEW_PIXELS_PER_MAP));
        int targetH = Math.max(1, Math.min(PREVIEW_MAX_SIDE, mapsY * PREVIEW_PIXELS_PER_MAP));

        BufferedImage loadedImage;
        if (imageId != null && !imageId.isBlank()) {
            loadedImage = MapArtImageService.loadScaledCachedImage(imageId, targetW, targetH);
            if (loadedImage == null) {
                return PreviewData.error(key, "cache_miss");
            }
        } else {
            MapArtImageService.UrlLoadResult loaded = MapArtImageService.loadScaledImageFromUrlDetailed(url, targetW, targetH);
            if (loaded.image() == null) {
                return PreviewData.error(key, loaded.error() == null ? "load_failed" : loaded.error());
            }
            loadedImage = loaded.image();
        }
        BufferedImage quantized = MapPaletteQuantizer.quantizeForPreview(loadedImage, dither);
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

    private void renderPreviewTexture(GuiGraphics guiGraphics, int x, int y) {
        if (this.previewTextureId == null || this.previewWidth <= 0 || this.previewHeight <= 0) {
            return;
        }
        int mapsX = Math.max(1, this.menu.isDrawing() ? this.menu.getDrawWidth() : this.menu.getSelectedWidth());
        int mapsY = Math.max(1, this.menu.isDrawing() ? this.menu.getDrawHeight() : this.menu.getSelectedHeight());
        PreviewGrid grid = buildPreviewGrid(x, y, mapsX, mapsY);
        int cell = grid.cell();
        int drawW = grid.drawW();
        int drawH = grid.drawH();
        int drawX = grid.drawX();
        int drawY = grid.drawY();
        ItemStack sketch = this.menu.getSlot(PainterTableBlockEntity.URL_SLOT).getItem();
        List<Integer> selectedTiles = PainterTableMenu.getSelectedTileIndexes(sketch, mapsX, mapsY);
        List<Integer> drawOrder = selectedTiles.isEmpty() ? buildFullOrder(mapsX, mapsY) : selectedTiles;

        guiGraphics.enableScissor(x, y, x + PREVIEW_INNER_W, y + PREVIEW_INNER_H);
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

        if (this.menu.isDrawing()) {
            int completed = Math.max(0, Math.min(this.menu.getDrawCompletedMaps(), this.menu.getDrawTotalMaps()));
            for (int i = 0; i < completed; i++) {
                if (i >= drawOrder.size()) {
                    break;
                }
                int tileIndex = drawOrder.get(i);
                int tileX = tileIndex % mapsX;
                int tileY = tileIndex / mapsX;
                int x0 = drawX + tileX * cell;
                int y0 = drawY + tileY * cell;
                guiGraphics.fill(x0, y0, x0 + cell, y0 + cell, 0x6633FF66);
            }
        }

        for (int gx = 1; gx < mapsX; gx++) {
            int px = drawX + (gx * drawW) / mapsX;
            guiGraphics.fill(px, drawY, px + 1, drawY + drawH, PREVIEW_GRID_COLOR);
        }
        for (int gy = 1; gy < mapsY; gy++) {
            int py = drawY + (gy * drawH) / mapsY;
            guiGraphics.fill(drawX, py, drawX + drawW, py + 1, PREVIEW_GRID_COLOR);
        }
        guiGraphics.fill(drawX, drawY, drawX + drawW, drawY + 1, PREVIEW_GRID_COLOR);
        guiGraphics.fill(drawX, drawY + drawH - 1, drawX + drawW, drawY + drawH, PREVIEW_GRID_COLOR);
        guiGraphics.fill(drawX, drawY, drawX + 1, drawY + drawH, PREVIEW_GRID_COLOR);
        guiGraphics.fill(drawX + drawW - 1, drawY, drawX + drawW, drawY + drawH, PREVIEW_GRID_COLOR);

        if (!selectedTiles.isEmpty()) {
            for (int tileIndex : selectedTiles) {
                int tileX = tileIndex % mapsX;
                int tileY = tileIndex / mapsX;
                int x0 = drawX + tileX * cell;
                int y0 = drawY + tileY * cell;
                guiGraphics.fill(x0, y0, x0 + cell, y0 + 1, 0xFF33CC66);
                guiGraphics.fill(x0, y0 + cell - 1, x0 + cell, y0 + cell, 0xFF33CC66);
                guiGraphics.fill(x0, y0, x0 + 1, y0 + cell, 0xFF33CC66);
                guiGraphics.fill(x0 + cell - 1, y0, x0 + cell, y0 + cell, 0xFF33CC66);
            }
        }
        guiGraphics.disableScissor();
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button == 0 && !this.menu.isDrawing() && handlePreviewSelectionClick(mouseX, mouseY)) {
            return true;
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    private boolean handlePreviewSelectionClick(double mouseX, double mouseY) {
        ItemStack sketch = this.menu.getSlot(PainterTableBlockEntity.URL_SLOT).getItem();
        if (sketch.isEmpty()) {
            return false;
        }
        int x = this.leftPos + 149;
        int y = this.topPos + 9;
        int mapsX = Math.max(1, this.menu.getSelectedWidth());
        int mapsY = Math.max(1, this.menu.getSelectedHeight());
        PreviewGrid grid = buildPreviewGrid(x, y, mapsX, mapsY);
        if (mouseX < grid.drawX() || mouseX >= grid.drawX() + grid.drawW() || mouseY < grid.drawY() || mouseY >= grid.drawY() + grid.drawH()) {
            return false;
        }
        int localX = (int) (mouseX - grid.drawX());
        int localY = (int) (mouseY - grid.drawY());
        int tileX = Math.min(mapsX - 1, Math.max(0, localX / Math.max(1, grid.cell())));
        int tileY = Math.min(mapsY - 1, Math.max(0, localY / Math.max(1, grid.cell())));
        int tileIndex = tileY * mapsX + tileX;

        Set<Integer> selected = new LinkedHashSet<>(PainterTableMenu.getSelectedTileIndexes(sketch, mapsX, mapsY));
        if (!selected.add(tileIndex)) {
            selected.remove(tileIndex);
        }

        String csv = PainterTableMenu.encodeSelectedTileIndexes(selected, mapsX, mapsY);
        if (sketch.is(ModBlocks.SKETCH.get())) {
            if (csv.isEmpty()) {
                sketch.remove(ModDataComponents.SKETCH_SELECTION);
            } else {
                sketch.set(ModDataComponents.SKETCH_SELECTION, csv);
            }
        } else if (sketch.is(ModBlocks.SKETCH_BOOK.get())) {
            ItemStack page = SketchBookData.getPage(sketch, SketchBookData.getCurrentPage(sketch));
            if (!page.isEmpty()) {
                if (csv.isEmpty()) {
                    page.remove(ModDataComponents.SKETCH_SELECTION);
                } else {
                    page.set(ModDataComponents.SKETCH_SELECTION, csv);
                }
                SketchBookData.setPage(sketch, SketchBookData.getCurrentPage(sketch), page);
            }
        }
        PacketDistributor.sendToServer(new UpdateSketchSelectionPayload(this.menu.containerId, csv));
        return true;
    }

    private static PreviewGrid buildPreviewGrid(int x, int y, int mapsX, int mapsY) {
        int cell = Math.max(1, Math.min(PREVIEW_INNER_W / mapsX, PREVIEW_INNER_H / mapsY));
        int drawW = Math.max(1, cell * mapsX);
        int drawH = Math.max(1, cell * mapsY);
        int drawX = x + (PREVIEW_INNER_W - drawW) / 2;
        int drawY = y + (PREVIEW_INNER_H - drawH) / 2;
        return new PreviewGrid(drawX, drawY, drawW, drawH, cell);
    }

    private static List<Integer> buildFullOrder(int mapsX, int mapsY) {
        int total = Math.max(1, mapsX * mapsY);
        List<Integer> out = new java.util.ArrayList<>(total);
        for (int i = 0; i < total; i++) {
            out.add(i);
        }
        return out;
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

    private void renderDrawProgress(GuiGraphics guiGraphics, int x, int y) {
        if (!this.menu.isDrawing()) {
            return;
        }

        float progress = Math.max(0.0F, Math.min(1.0F, this.menu.getDrawCurrentMapTicks() / (float) PainterTableBlockEntity.getDrawTotalTicks()));
        int fill = Math.max(0, Math.min(PROGRESS_W, (int) Math.ceil(progress * PROGRESS_W)));
        if (fill > 0) {
            guiGraphics.blit(RenderType::guiTextured, CONTAINER_TEXTURE, x, y, (float) PROGRESS_U, (float) PROGRESS_V, fill, PROGRESS_H, 256, 256);
        }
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

    private record PreviewGrid(int drawX, int drawY, int drawW, int drawH, int cell) {
    }

    private final class GuiTextureButton extends Button {
        private final IntSupplier iconUSupplier;
        @Nullable
        private final OnPress rightPress;
        private final BooleanSupplier activeSupplier;

        private GuiTextureButton(
            int x,
            int y,
            int iconU,
            OnPress onPress,
            @Nullable OnPress rightPress,
            BooleanSupplier activeSupplier
        ) {
            this(x, y, () -> iconU, onPress, rightPress, activeSupplier);
        }

        private GuiTextureButton(
            int x,
            int y,
            IntSupplier iconUSupplier,
            OnPress onPress,
            @Nullable OnPress rightPress,
            BooleanSupplier activeSupplier
        ) {
            super(x, y, GUI_BUTTON_SIZE, GUI_BUTTON_SIZE, Component.empty(), onPress, DEFAULT_NARRATION);
            this.iconUSupplier = iconUSupplier;
            this.rightPress = rightPress;
            this.activeSupplier = activeSupplier;
        }

        @Override
        protected void renderWidget(GuiGraphics guiGraphics, int mouseX, int mouseY, float partialTick) {
            this.active = this.activeSupplier.getAsBoolean();
            int buttonU = GUI_BUTTON_U_NORMAL;
            if (!this.active) {
                buttonU = GUI_BUTTON_U_DISABLED;
            } else if (this.isHovered) {
                buttonU = GUI_BUTTON_U_HOVER;
            }

            guiGraphics.blit(
                RenderType::guiTextured,
                CONTAINER_TEXTURE,
                this.getX(),
                this.getY(),
                (float) buttonU,
                (float) GUI_BUTTON_TEX_Y,
                GUI_BUTTON_SIZE,
                GUI_BUTTON_SIZE,
                256,
                256
            );
            guiGraphics.blit(
                RenderType::guiTextured,
                CONTAINER_TEXTURE,
                this.getX(),
                this.getY(),
                (float) this.iconUSupplier.getAsInt(),
                (float) GUI_BUTTON_TEX_Y,
                GUI_BUTTON_SIZE,
                GUI_BUTTON_SIZE,
                256,
                256
            );
        }

        @Override
        public boolean mouseClicked(double mouseX, double mouseY, int button) {
            if (!this.visible || !this.active || !this.isMouseOver(mouseX, mouseY)) {
                return false;
            }
            if (button == 0) {
                return super.mouseClicked(mouseX, mouseY, button);
            }
            if (button == 1 && this.rightPress != null) {
                this.playDownSound(PainterTableScreen.this.minecraft.getSoundManager());
                this.rightPress.onPress(this);
                return true;
            }
            return false;
        }
    }
}
