package me.vital1ks.paintertable.block.entity;

import me.vital1ks.paintertable.menu.PainterTableMenu;
import me.vital1ks.paintertable.image.MapPaletteQuantizer;
import me.vital1ks.paintertable.registry.ModBlockEntities;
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

public class PainterTableBlockEntity extends BaseContainerBlockEntity {
    public static final int MAX_STORED_DYE = 100;
    public static final int CONTAINER_SIZE = 7;
    public static final int CYAN_SLOT = 0;
    public static final int MAGENTA_SLOT = 1;
    public static final int YELLOW_SLOT = 2;
    public static final int BLACK_SLOT = 3;
    public static final int EMPTY_MAP_SLOT = 4;
    public static final int URL_SLOT = 5;
    public static final int OUTPUT_SLOT = 6;

    private static final int DRAW_TOTAL_TICKS = 40;

    private NonNullList<ItemStack> items = NonNullList.withSize(CONTAINER_SIZE, ItemStack.EMPTY);
    private int cyanStored;
    private int magentaStored;
    private int yellowStored;
    private int blackStored;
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
            return stack.is(Items.MAP);
        }
        if (slot == URL_SLOT) {
            return !this.drawing && (stack.is(Items.PAPER) || stack.is(Items.WRITABLE_BOOK) || stack.is(Items.WRITTEN_BOOK));
        }
        if (slot == OUTPUT_SLOT) {
            return false;
        }
        return isAllowedDyeForSlot(slot, stack);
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
        this.cyanStored = clampStored(tag.getInt("CyanStored"));
        this.magentaStored = clampStored(tag.getInt("MagentaStored"));
        this.yellowStored = clampStored(tag.getInt("YellowStored"));
        this.blackStored = clampStored(tag.getInt("BlackStored"));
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
        this.drawImage = null;
        this.drawingPlayer = null;
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        ContainerHelper.saveAllItems(tag, this.items, registries);
        tag.putInt("CyanStored", this.cyanStored);
        tag.putInt("MagentaStored", this.magentaStored);
        tag.putInt("YellowStored", this.yellowStored);
        tag.putInt("BlackStored", this.blackStored);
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
        return switch (slot) {
            case CYAN_SLOT -> this.cyanStored;
            case MAGENTA_SLOT -> this.magentaStored;
            case YELLOW_SLOT -> this.yellowStored;
            case BLACK_SLOT -> this.blackStored;
            default -> 0;
        };
    }

    public int addStoredDyeForSlot(int slot, int amount) {
        if (amount <= 0) {
            return 0;
        }
        int current = getStoredDyeForSlot(slot);
        int accepted = Math.min(MAX_STORED_DYE - current, amount);
        if (accepted <= 0) {
            return 0;
        }
        setStoredDyeForSlot(slot, current + accepted);
        return accepted;
    }

    public boolean hasRequiredDyes(int amountPerColor) {
        return this.cyanStored >= amountPerColor
            && this.magentaStored >= amountPerColor
            && this.yellowStored >= amountPerColor
            && this.blackStored >= amountPerColor;
    }

    public boolean consumeRequiredDyes(int amountPerColor) {
        if (!hasRequiredDyes(amountPerColor)) {
            return false;
        }
        this.cyanStored -= amountPerColor;
        this.magentaStored -= amountPerColor;
        this.yellowStored -= amountPerColor;
        this.blackStored -= amountPerColor;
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

    public boolean startDrawing(BufferedImage image, String imageLabel, String linkHash, int width, int height, boolean improveImage, @Nullable UUID playerId) {
        if (this.drawing || image == null || width <= 0 || height <= 0) {
            return false;
        }
        this.drawing = true;
        this.drawCurrentMapTicks = 0;
        this.drawTotalMaps = width * height;
        this.drawCompletedMaps = 0;
        this.drawWidth = width;
        this.drawHeight = height;
        this.drawImproveImage = improveImage;
        this.drawLinkHash = linkHash == null ? "" : linkHash;
        this.drawImageLabel = imageLabel == null ? "" : imageLabel;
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
        changed |= blockEntity.absorbOneDye(PainterTableBlockEntity.CYAN_SLOT);
        changed |= blockEntity.absorbOneDye(PainterTableBlockEntity.MAGENTA_SLOT);
        changed |= blockEntity.absorbOneDye(PainterTableBlockEntity.YELLOW_SLOT);
        changed |= blockEntity.absorbOneDye(PainterTableBlockEntity.BLACK_SLOT);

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

        this.drawCurrentMapTicks++;
        if (this.drawCurrentMapTicks < DRAW_TOTAL_TICKS) {
            return false;
        }
        this.drawCurrentMapTicks = 0;

        int index = this.drawCompletedMaps;
        int tileX = index % this.drawWidth;
        int tileY = index / this.drawWidth;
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
            int order = this.drawCompletedMaps + 1;
            result.set(DataComponents.CUSTOM_NAME, Component.literal("Map Art: " + this.drawLinkHash + " [" + order + "/" + this.drawTotalMaps + "]"));
        }

        this.items.set(OUTPUT_SLOT, result);
        this.drawCompletedMaps++;

        if (this.drawCompletedMaps >= this.drawTotalMaps) {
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

    @Nullable
    private ServerPlayer resolveDrawingPlayer(ServerLevel level) {
        if (this.drawingPlayer == null || level.getServer() == null) {
            return null;
        }
        return level.getServer().getPlayerList().getPlayer(this.drawingPlayer);
    }

    private void setStoredDyeForSlot(int slot, int value) {
        int clamped = clampStored(value);
        switch (slot) {
            case CYAN_SLOT -> this.cyanStored = clamped;
            case MAGENTA_SLOT -> this.magentaStored = clamped;
            case YELLOW_SLOT -> this.yellowStored = clamped;
            case BLACK_SLOT -> this.blackStored = clamped;
            default -> {
                return;
            }
        }
        setChanged();
    }

    private static int clampStored(int value) {
        return Math.max(0, Math.min(MAX_STORED_DYE, value));
    }

    private static int clampSize(int value) {
        if (value <= 0) {
            return 1;
        }
        return Math.min(16, value);
    }

    private boolean absorbOneDye(int slot) {
        ItemStack stack = this.items.get(slot);
        if (stack.isEmpty() || !isAllowedDyeForSlot(slot, stack)) {
            return false;
        }
        int accepted = addStoredDyeForSlot(slot, 1);
        if (accepted <= 0) {
            return false;
        }
        stack.shrink(1);
        if (stack.isEmpty()) {
            this.items.set(slot, ItemStack.EMPTY);
        }
        return true;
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
        this.drawImage = null;
        this.drawingPlayer = null;
    }
}
