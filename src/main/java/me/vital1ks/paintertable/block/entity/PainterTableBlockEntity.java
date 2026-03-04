package me.vital1ks.paintertable.block.entity;

import me.vital1ks.paintertable.menu.PainterTableMenu;
import me.vital1ks.paintertable.image.MapPaletteQuantizer;
import me.vital1ks.paintertable.item.SketchBookData;
import me.vital1ks.paintertable.registry.ModBlockEntities;
import me.vital1ks.paintertable.registry.ModBlocks;
import me.vital1ks.paintertable.registry.ModDataComponents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.Containers;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.WorldlyContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.MapItem;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BaseContainerBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.saveddata.maps.MapItemSavedData;

import javax.annotation.Nullable;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

public class PainterTableBlockEntity extends BaseContainerBlockEntity implements WorldlyContainer {
    public static final int CONTAINER_SIZE = 7;
    public static final int CYAN_SLOT = 0;
    public static final int MAGENTA_SLOT = 1;
    public static final int YELLOW_SLOT = 2;
    public static final int BLACK_SLOT = 3;
    public static final int EMPTY_MAP_SLOT = 4;
    public static final int URL_SLOT = 5;
    public static final int OUTPUT_SLOT = 6;
    private static final int[] DYE_SLOTS = new int[]{CYAN_SLOT, MAGENTA_SLOT, YELLOW_SLOT, BLACK_SLOT};
    private static final int[] INPUT_SLOTS = new int[]{CYAN_SLOT, MAGENTA_SLOT, YELLOW_SLOT, BLACK_SLOT, EMPTY_MAP_SLOT};
    private static final int[] OUTPUT_SLOTS = new int[]{OUTPUT_SLOT};
    private static final int[] NO_SLOTS = new int[0];

    private static final int DRAW_TOTAL_TICKS = 40;

    private NonNullList<ItemStack> items = NonNullList.withSize(CONTAINER_SIZE, ItemStack.EMPTY);
    private int selectedWidth = 1;
    private int selectedHeight = 1;
    private boolean improveImageEnabled = true;

    private boolean drawing;
    private int drawCurrentMapTicks;
    private int drawTotalMaps;
    private int drawCompletedMaps;
    private int drawWidth;
    private int drawHeight;
    private boolean drawImproveImage;
    private String drawLinkHash = "";
    private String drawImageLabel = "";
    private int[] drawTileOrder = new int[0];
    @Nullable
    private UUID drawingPlayer;
    @Nullable
    private transient BufferedImage drawImage;

    public PainterTableBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.PAINTER_TABLE.get(), pos, state);
    }

    @Override
    protected Component getDefaultName() {
        return Component.translatable("container.paintertable.painter_table");
    }

    @Override
    public int getContainerSize() {
        return CONTAINER_SIZE;
    }

    @Override
    public boolean canPlaceItem(int slot, ItemStack stack) {
        if (slot == EMPTY_MAP_SLOT) {
            return stack.is(Items.PAPER);
        }
        if (slot == URL_SLOT) {
            return !this.drawing && (stack.is(ModBlocks.SKETCH.get()) || stack.is(ModBlocks.SKETCH_BOOK.get()));
        }
        if (slot == OUTPUT_SLOT) {
            return false;
        }
        return isAllowedDyeForSlot(slot, stack);
    }

    @Override
    public int[] getSlotsForFace(Direction side) {
        if (side == Direction.DOWN) {
            return OUTPUT_SLOTS;
        }
        if (side == Direction.UP || side.getAxis().isHorizontal()) {
            return INPUT_SLOTS;
        }
        return NO_SLOTS;
    }

    @Override
    public boolean canPlaceItemThroughFace(int slot, ItemStack stack, @Nullable Direction side) {
        if (side == Direction.DOWN) {
            return false;
        }
        if (slot >= CYAN_SLOT && slot <= BLACK_SLOT) {
            return isAllowedDyeForSlot(slot, stack);
        }
        return slot == EMPTY_MAP_SLOT && stack.is(Items.PAPER);
    }

    @Override
    public boolean canTakeItemThroughFace(int slot, ItemStack stack, Direction side) {
        return side == Direction.DOWN && slot == OUTPUT_SLOT;
    }

    @Override
    protected NonNullList<ItemStack> getItems() {
        return this.items;
    }

    @Override
    protected void setItems(NonNullList<ItemStack> items) {
        this.items = items;
    }

    @Override
    protected AbstractContainerMenu createMenu(int syncId, Inventory playerInventory) {
        return new PainterTableMenu(syncId, playerInventory, this);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        this.items = NonNullList.withSize(CONTAINER_SIZE, ItemStack.EMPTY);
        ContainerHelper.loadAllItems(tag, this.items, registries);
        this.selectedWidth = clampSize(tag.getInt("SelectedWidth"));
        this.selectedHeight = clampSize(tag.getInt("SelectedHeight"));
        this.improveImageEnabled = !tag.contains("ImproveImageEnabled") || tag.getBoolean("ImproveImageEnabled");

        // Drawing job is runtime-only and should not resume after reload.
        this.drawing = false;
        this.drawCurrentMapTicks = 0;
        this.drawTotalMaps = 0;
        this.drawCompletedMaps = 0;
        this.drawWidth = 0;
        this.drawHeight = 0;
        this.drawImproveImage = false;
        this.drawLinkHash = "";
        this.drawImageLabel = "";
        this.drawTileOrder = new int[0];
        this.drawImage = null;
        this.drawingPlayer = null;
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        ContainerHelper.saveAllItems(tag, this.items, registries);
        tag.putInt("SelectedWidth", this.selectedWidth);
        tag.putInt("SelectedHeight", this.selectedHeight);
        tag.putBoolean("ImproveImageEnabled", this.improveImageEnabled);
    }

    public static boolean isAllowedDyeForSlot(int slot, ItemStack stack) {
        return switch (slot) {
            case CYAN_SLOT -> stack.is(Items.CYAN_DYE);
            case MAGENTA_SLOT -> stack.is(Items.MAGENTA_DYE);
            case YELLOW_SLOT -> stack.is(Items.YELLOW_DYE);
            case BLACK_SLOT -> stack.is(Items.BLACK_DYE);
            default -> false;
        };
    }

    public int getStoredDyeForSlot(int slot) {
        ItemStack stack = this.items.get(slot);
        if (!isAllowedDyeForSlot(slot, stack)) {
            return 0;
        }
        return stack.getCount();
    }

    public boolean hasRequiredDyes(int amountPerColor) {
        return getStoredDyeForSlot(CYAN_SLOT) >= amountPerColor
            && getStoredDyeForSlot(MAGENTA_SLOT) >= amountPerColor
            && getStoredDyeForSlot(YELLOW_SLOT) >= amountPerColor
            && getStoredDyeForSlot(BLACK_SLOT) >= amountPerColor;
    }

    public boolean consumeRequiredDyes(int amountPerColor) {
        if (!hasRequiredDyes(amountPerColor)) {
            return false;
        }

        consumeDyeFromSlot(CYAN_SLOT, amountPerColor);
        consumeDyeFromSlot(MAGENTA_SLOT, amountPerColor);
        consumeDyeFromSlot(YELLOW_SLOT, amountPerColor);
        consumeDyeFromSlot(BLACK_SLOT, amountPerColor);
        setChanged();
        return true;
    }

    public boolean isDrawing() {
        return this.drawing;
    }

    public int getDrawCompletedMaps() {
        return this.drawCompletedMaps;
    }

    public int getDrawTotalMaps() {
        return this.drawTotalMaps;
    }

    public int getDrawCurrentMapTicks() {
        return this.drawCurrentMapTicks;
    }

    public static int getDrawTotalTicks() {
        return DRAW_TOTAL_TICKS;
    }

    public int getDrawWidth() {
        return this.drawWidth;
    }

    public int getDrawHeight() {
        return this.drawHeight;
    }

    public int getSelectedWidth() {
        return this.selectedWidth;
    }

    public int getSelectedHeight() {
        return this.selectedHeight;
    }

    public boolean isImproveImageEnabled() {
        return this.improveImageEnabled;
    }

    public void setSelectedWidth(int selectedWidth) {
        this.selectedWidth = clampSize(selectedWidth);
        setChanged();
    }

    public void setSelectedHeight(int selectedHeight) {
        this.selectedHeight = clampSize(selectedHeight);
        setChanged();
    }

    public void setImproveImageEnabled(boolean improveImageEnabled) {
        this.improveImageEnabled = improveImageEnabled;
        setChanged();
    }

    public boolean startDrawing(
        BufferedImage image,
        String imageLabel,
        String linkHash,
        int width,
        int height,
        int[] tileOrder,
        boolean improveImage,
        @Nullable UUID playerId
    ) {
        if (this.drawing || image == null || width <= 0 || height <= 0) {
            return false;
        }
        int max = width * height;
        int[] sanitized = sanitizeTileOrder(tileOrder, max);
        if (sanitized.length <= 0) {
            return false;
        }
        this.drawing = true;
        this.drawCurrentMapTicks = 0;
        this.drawTotalMaps = sanitized.length;
        this.drawCompletedMaps = 0;
        this.drawWidth = width;
        this.drawHeight = height;
        this.drawImproveImage = improveImage;
        this.drawLinkHash = linkHash == null ? "" : linkHash;
        this.drawImageLabel = imageLabel == null ? "" : imageLabel;
        this.drawTileOrder = sanitized;
        this.drawImage = image;
        this.drawingPlayer = playerId;
        setChanged();
        return true;
    }

    public void cancelDrawing() {
        if (!this.drawing) {
            return;
        }
        resetDrawingState();
        setChanged();
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, PainterTableBlockEntity blockEntity) {
        boolean changed = false;

        if (blockEntity.drawing) {
            changed |= blockEntity.tickDrawing((ServerLevel) level);
        }

        if (changed) {
            blockEntity.setChanged();
        }
    }

    private boolean tickDrawing(ServerLevel level) {
        if (this.drawImage == null || this.drawTotalMaps <= 0) {
            resetDrawingState();
            return true;
        }

        if (!this.items.get(OUTPUT_SLOT).isEmpty()) {
            // Wait until player takes previous map from output slot.
            return false;
        }

        if (!hasRequiredDyes(1) || !hasPaperForCurrentMap()) {
            // Do not advance progress while waiting for missing resources.
            return false;
        }

        this.drawCurrentMapTicks++;
        if (this.drawCurrentMapTicks < DRAW_TOTAL_TICKS) {
            return false;
        }
        this.drawCurrentMapTicks = 0;
        if (!consumePaperForCurrentMap()) {
            return false;
        }

        int orderIndex = this.drawCompletedMaps;
        if (orderIndex < 0 || orderIndex >= this.drawTileOrder.length) {
            resetDrawingState();
            return true;
        }
        int tileIndex = this.drawTileOrder[orderIndex];
        int tileX = tileIndex % this.drawWidth;
        int tileY = tileIndex / this.drawWidth;
        ItemStack result = MapItem.create(level, this.worldPosition.getX(), this.worldPosition.getZ(), (byte) 0, false, false);
        MapItemSavedData mapData = MapItem.getSavedData(result, level);
        if (mapData == null) {
            return false;
        }

        MapPaletteQuantizer.renderTile(
            this.drawImage,
            mapData,
            tileX * MapPaletteQuantizer.TILE_SIZE,
            tileY * MapPaletteQuantizer.TILE_SIZE,
            this.drawImproveImage
        );

        var mapId = result.get(DataComponents.MAP_ID);
        if (mapId != null) {
            level.setMapData(mapId, mapData.locked());
        }

        if (this.drawWidth == 1 && this.drawHeight == 1) {
            result.set(DataComponents.CUSTOM_NAME, Component.literal("Map Art: " + this.drawLinkHash));
        } else {
            int fullOrder = tileIndex + 1;
            int fullTotal = this.drawWidth * this.drawHeight;
            result.set(DataComponents.CUSTOM_NAME, Component.literal("Map Art: " + this.drawLinkHash + " [" + fullOrder + "/" + fullTotal + "]"));
        }

        consumeRequiredDyes(1);
        this.items.set(OUTPUT_SLOT, result);
        this.drawCompletedMaps++;

        if (this.drawCompletedMaps >= this.drawTotalMaps) {
            clearSketchSelectionOnFinish();
            notifyFinished(level);
            resetDrawingState();
        }

        return true;
    }

    private void notifyFinished(ServerLevel level) {
        ServerPlayer player = resolveDrawingPlayer(level);
        if (player != null) {
            player.displayClientMessage(Component.translatable("message.paintertable.draw_success", this.drawImageLabel), true);
        }
    }

    private void notifyDrawResourcesRuntime(ServerLevel level) {
        ServerPlayer player = resolveDrawingPlayer(level);
        if (player != null) {
            player.displayClientMessage(Component.translatable("message.paintertable.not_enough_resources_runtime"), true);
        }
    }

    @Nullable
    private ServerPlayer resolveDrawingPlayer(ServerLevel level) {
        if (this.drawingPlayer == null || level.getServer() == null) {
            return null;
        }
        return level.getServer().getPlayerList().getPlayer(this.drawingPlayer);
    }

    private static int clampSize(int value) {
        if (value <= 0) {
            return 1;
        }
        return Math.min(16, value);
    }

    private void consumeDyeFromSlot(int slot, int amount) {
        ItemStack stack = this.items.get(slot);
        if (stack.isEmpty() || !isAllowedDyeForSlot(slot, stack) || amount <= 0) {
            return;
        }
        stack.shrink(amount);
        if (stack.isEmpty()) {
            this.items.set(slot, ItemStack.EMPTY);
        }
    }

    private boolean consumePaperForCurrentMap() {
        ItemStack paper = this.items.get(EMPTY_MAP_SLOT);
        if (!paper.is(Items.PAPER) || paper.getCount() <= 0) {
            return false;
        }
        paper.shrink(1);
        if (paper.isEmpty()) {
            this.items.set(EMPTY_MAP_SLOT, ItemStack.EMPTY);
        }
        setChanged();
        return true;
    }

    private boolean hasPaperForCurrentMap() {
        ItemStack paper = this.items.get(EMPTY_MAP_SLOT);
        return paper.is(Items.PAPER) && paper.getCount() > 0;
    }

    private void resetDrawingState() {
        this.drawing = false;
        this.drawCurrentMapTicks = 0;
        this.drawTotalMaps = 0;
        this.drawCompletedMaps = 0;
        this.drawWidth = 0;
        this.drawHeight = 0;
        this.drawImproveImage = false;
        this.drawLinkHash = "";
        this.drawImageLabel = "";
        this.drawTileOrder = new int[0];
        this.drawImage = null;
        this.drawingPlayer = null;
    }

    private void clearSketchSelectionOnFinish() {
        ItemStack input = this.items.get(URL_SLOT);
        if (input.isEmpty()) {
            return;
        }
        ItemStack sketch = input.is(ModBlocks.SKETCH.get())
            ? input
            : (input.is(ModBlocks.SKETCH_BOOK.get()) ? SketchBookData.getPage(input, SketchBookData.getCurrentPage(input)) : ItemStack.EMPTY);
        if (sketch.isEmpty()) {
            return;
        }
        String selection = sketch.get(ModDataComponents.SKETCH_SELECTION);
        if (selection == null || selection.isBlank()) {
            return;
        }
        sketch.remove(ModDataComponents.SKETCH_SELECTION);
        if (input.is(ModBlocks.SKETCH_BOOK.get())) {
            SketchBookData.setPage(input, SketchBookData.getCurrentPage(input), sketch);
        }
        setChanged();
    }

    private static int[] sanitizeTileOrder(@Nullable int[] tileOrder, int maxExclusive) {
        if (maxExclusive <= 0) {
            return new int[0];
        }
        if (tileOrder == null || tileOrder.length == 0) {
            int[] all = new int[maxExclusive];
            for (int i = 0; i < maxExclusive; i++) {
                all[i] = i;
            }
            return all;
        }
        java.util.LinkedHashSet<Integer> unique = new java.util.LinkedHashSet<>();
        for (int index : tileOrder) {
            if (index >= 0 && index < maxExclusive) {
                unique.add(index);
            }
        }
        int[] out = new int[unique.size()];
        int i = 0;
        for (int value : unique) {
            out[i++] = value;
        }
        return out;
    }
}
