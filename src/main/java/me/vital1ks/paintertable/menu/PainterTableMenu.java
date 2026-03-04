package me.vital1ks.paintertable.menu;

import me.vital1ks.paintertable.block.entity.PainterTableBlockEntity;
import me.vital1ks.paintertable.image.MapArtImageService;
import me.vital1ks.paintertable.image.MapPaletteQuantizer;
import me.vital1ks.paintertable.item.SketchBookData;
import me.vital1ks.paintertable.registry.ModBlocks;
import me.vital1ks.paintertable.registry.ModDataComponents;
import me.vital1ks.paintertable.registry.ModMenus;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.registries.DeferredHolder;

import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class PainterTableMenu extends AbstractContainerMenu {
    public static final int BUTTON_WIDTH_MINUS = 0;
    public static final int BUTTON_WIDTH_PLUS = 1;
    public static final int BUTTON_HEIGHT_MINUS = 2;
    public static final int BUTTON_HEIGHT_PLUS = 3;
    public static final int BUTTON_DITHER_TOGGLE = 4;
    public static final int BUTTON_DRAW = 5;

    private static final int TABLE_SLOT_COUNT = PainterTableBlockEntity.CONTAINER_SIZE;
    private static final int PLAYER_INV_SLOT_COUNT = 27;
    private static final int HOTBAR_SLOT_COUNT = 9;
    private static final int PLAYER_SLOT_COUNT = PLAYER_INV_SLOT_COUNT + HOTBAR_SLOT_COUNT;

    private static final int TABLE_FIRST_SLOT = 0;
    private static final int PLAYER_FIRST_SLOT = TABLE_FIRST_SLOT + TABLE_SLOT_COUNT;

    private static final int MIN_MAP_SIZE = 1;
    private static final int MAX_MAP_SIZE = 16;
    private static final Pattern URL_PATTERN = Pattern.compile("(https?://\\S+)");
    private static final int DATA_WIDTH = 0;
    private static final int DATA_HEIGHT = 1;
    private static final int DATA_DITHER = 2;
    private static final int DATA_CYAN_STORED = 3;
    private static final int DATA_MAGENTA_STORED = 4;
    private static final int DATA_YELLOW_STORED = 5;
    private static final int DATA_BLACK_STORED = 6;
    private static final int DATA_DRAWING = 7;
    private static final int DATA_DRAW_COMPLETED = 8;
    private static final int DATA_DRAW_TOTAL = 9;
    private static final int DATA_DRAW_WIDTH = 10;
    private static final int DATA_DRAW_HEIGHT = 11;
    private static final int DATA_DRAW_TICKS = 12;

    private final Container container;
    private final ContainerLevelAccess access;
    private final ContainerData data;

    public PainterTableMenu(int syncId, Inventory playerInventory, FriendlyByteBuf buffer) {
        this(syncId, playerInventory, buffer.readBlockPos());
    }

    private PainterTableMenu(int syncId, Inventory playerInventory, BlockPos pos) {
        this(syncId, playerInventory, resolveContainer(playerInventory, pos), resolveAccess(playerInventory, pos), new SimpleContainerData(13));
    }

    public PainterTableMenu(int syncId, Inventory playerInventory, Container container) {
        this(syncId, playerInventory, container, resolveAccess(playerInventory, container), new SimpleContainerData(13));
    }

    private PainterTableMenu(int syncId, Inventory playerInventory, Container container, ContainerLevelAccess access, ContainerData data) {
        super(ModMenus.PAINTER_TABLE.get(), syncId);
        checkContainerSize(container, TABLE_SLOT_COUNT);
        checkContainerDataCount(data, 13);
        this.container = container;
        this.access = access;
        this.data = data;
        this.addDataSlots(data);
        this.data.set(DATA_WIDTH, 1);
        this.data.set(DATA_HEIGHT, 1);
        this.data.set(DATA_DITHER, 1);
        updateStoredDyeData();

        container.startOpen(playerInventory.player);

        this.addSlot(new Slot(container, PainterTableBlockEntity.CYAN_SLOT, 13, 20) {
            @Override
            public boolean mayPlace(ItemStack stack) {
                return PainterTableBlockEntity.isAllowedDyeForSlot(PainterTableBlockEntity.CYAN_SLOT, stack);
            }
        });
        this.addSlot(new Slot(container, PainterTableBlockEntity.MAGENTA_SLOT, 13, 60) {
            @Override
            public boolean mayPlace(ItemStack stack) {
                return PainterTableBlockEntity.isAllowedDyeForSlot(PainterTableBlockEntity.MAGENTA_SLOT, stack);
            }
        });
        this.addSlot(new Slot(container, PainterTableBlockEntity.YELLOW_SLOT, 53, 20) {
            @Override
            public boolean mayPlace(ItemStack stack) {
                return PainterTableBlockEntity.isAllowedDyeForSlot(PainterTableBlockEntity.YELLOW_SLOT, stack);
            }
        });
        this.addSlot(new Slot(container, PainterTableBlockEntity.BLACK_SLOT, 53, 60) {
            @Override
            public boolean mayPlace(ItemStack stack) {
                return PainterTableBlockEntity.isAllowedDyeForSlot(PainterTableBlockEntity.BLACK_SLOT, stack);
            }
        });
        this.addSlot(new Slot(container, PainterTableBlockEntity.EMPTY_MAP_SLOT, 33, 40) {
            @Override
            public boolean mayPlace(ItemStack stack) {
                return stack.is(Items.PAPER);
            }
        });
        this.addSlot(new Slot(container, PainterTableBlockEntity.URL_SLOT, 84, 60) {
            @Override
            public boolean mayPlace(ItemStack stack) {
                return !isDrawing() && isUrlInputItem(stack);
            }

            @Override
            public boolean mayPickup(Player player) {
                return !isDrawing();
            }
        });
        this.addSlot(new Slot(container, PainterTableBlockEntity.OUTPUT_SLOT, 120, 40) {
            @Override
            public boolean mayPlace(ItemStack stack) {
                return false;
            }
        });

        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) {
                this.addSlot(new Slot(playerInventory, col + row * 9 + 9, 48 + col * 18, 124 + row * 18));
            }
        }

        for (int col = 0; col < 9; col++) {
            this.addSlot(new Slot(playerInventory, col, 48 + col * 18, 182));
        }
    }

    @Override
    public boolean clickMenuButton(Player player, int id) {
        if (id != BUTTON_DRAW && isDrawing()) {
            return false;
        }
        switch (id) {
            case BUTTON_WIDTH_MINUS -> setSelectedWidth(this.data.get(DATA_WIDTH) - 1);
            case BUTTON_WIDTH_PLUS -> setSelectedWidth(this.data.get(DATA_WIDTH) + 1);
            case BUTTON_HEIGHT_MINUS -> setSelectedHeight(this.data.get(DATA_HEIGHT) - 1);
            case BUTTON_HEIGHT_PLUS -> setSelectedHeight(this.data.get(DATA_HEIGHT) + 1);
            case BUTTON_DITHER_TOGGLE -> {
                int next = this.data.get(DATA_DITHER) == 0 ? 1 : 0;
                if (setSelectedDither(next != 0)) {
                    this.data.set(DATA_DITHER, next);
                }
            }
            case BUTTON_DRAW -> handleDrawButton(player);
            default -> {
                return false;
            }
        }
        this.broadcastChanges();
        return true;
    }

    @Override
    public void clicked(int slotIndex, int button, ClickType actionType, Player player) {
        super.clicked(slotIndex, button, actionType, player);
    }

    @Override
    public ItemStack quickMoveStack(Player player, int slotIndex) {
        if (isDrawing() && slotIndex == TABLE_FIRST_SLOT + PainterTableBlockEntity.URL_SLOT) {
            return ItemStack.EMPTY;
        }
        Slot slot = this.slots.get(slotIndex);
        if (!slot.hasItem()) {
            return ItemStack.EMPTY;
        }

        ItemStack originalStack = slot.getItem();
        ItemStack stackCopy = originalStack.copy();

        if (slotIndex < PLAYER_FIRST_SLOT) {
            boolean isInputOrOutput = slotIndex >= TABLE_FIRST_SLOT && slotIndex < TABLE_FIRST_SLOT + TABLE_SLOT_COUNT;
            if (!isInputOrOutput) {
                return ItemStack.EMPTY;
            }
            if (!this.moveItemStackTo(originalStack, PLAYER_FIRST_SLOT, PLAYER_FIRST_SLOT + PLAYER_SLOT_COUNT, true)) {
                return ItemStack.EMPTY;
            }
        } else {
            int targetSlot = getMatchingInputMenuSlot(originalStack);
            if (targetSlot == -1 || !this.moveItemStackTo(originalStack, targetSlot, targetSlot + 1, false)) {
                return ItemStack.EMPTY;
            }
        }

        if (originalStack.isEmpty()) {
            slot.set(ItemStack.EMPTY);
        } else {
            slot.setChanged();
        }
        return stackCopy;
    }

    @Override
    public boolean stillValid(Player player) {
        return stillValid(this.access, player, ModBlocks.PAINTER_TABLE.get());
    }

    @Override
    public void removed(Player player) {
        super.removed(player);
        this.container.stopOpen(player);
    }

    @Override
    public void broadcastChanges() {
        updateStoredDyeData();
        super.broadcastChanges();
    }

    public int getSelectedWidth() {
        return this.data.get(DATA_WIDTH);
    }

    public int getSelectedHeight() {
        return this.data.get(DATA_HEIGHT);
    }

    public boolean isImproveImageEnabled() {
        return this.data.get(DATA_DITHER) != 0;
    }

    public boolean isDrawing() {
        return this.data.get(DATA_DRAWING) != 0;
    }

    public boolean hasSketchInSlot() {
        return !getActiveSketch(this.container.getItem(PainterTableBlockEntity.URL_SLOT)).isEmpty();
    }

    public void applySketchSelectionCsv(String selectionCsv) {
        ItemStack input = this.container.getItem(PainterTableBlockEntity.URL_SLOT);
        ItemStack sketch = getActiveSketch(input);
        if (sketch.isEmpty() || isDrawing()) {
            return;
        }
        int width = wrapSize(readSketchValue(sketch, ModDataComponents.SKETCH_WIDTH, 1));
        int height = wrapSize(readSketchValue(sketch, ModDataComponents.SKETCH_HEIGHT, 1));
        String normalized = normalizeSelectionCsv(selectionCsv, width, height);
        if (normalized.isEmpty()) {
            sketch.remove(ModDataComponents.SKETCH_SELECTION);
        } else {
            sketch.set(ModDataComponents.SKETCH_SELECTION, normalized);
        }
        setActiveSketch(input, sketch);
        this.container.setChanged();
        this.broadcastChanges();
    }

    public int getDrawCompletedMaps() {
        return this.data.get(DATA_DRAW_COMPLETED);
    }

    public int getDrawTotalMaps() {
        return this.data.get(DATA_DRAW_TOTAL);
    }

    public int getDrawWidth() {
        int v = this.data.get(DATA_DRAW_WIDTH);
        return v <= 0 ? Math.max(1, getSelectedWidth()) : v;
    }

    public int getDrawHeight() {
        int v = this.data.get(DATA_DRAW_HEIGHT);
        return v <= 0 ? Math.max(1, getSelectedHeight()) : v;
    }

    public int getDrawCurrentMapTicks() {
        return this.data.get(DATA_DRAW_TICKS);
    }

    public int getStoredCyan() {
        return this.data.get(DATA_CYAN_STORED);
    }

    public int getStoredMagenta() {
        return this.data.get(DATA_MAGENTA_STORED);
    }

    public int getStoredYellow() {
        return this.data.get(DATA_YELLOW_STORED);
    }

    public int getStoredBlack() {
        return this.data.get(DATA_BLACK_STORED);
    }

    private void setSelectedWidth(int width) {
        ItemStack input = this.container.getItem(PainterTableBlockEntity.URL_SLOT);
        ItemStack sketch = getActiveSketch(input);
        if (sketch.isEmpty()) {
            return;
        }
        int clamped = wrapSize(width);
        this.data.set(DATA_WIDTH, clamped);
        sketch.set(ModDataComponents.SKETCH_WIDTH, clamped);
        setActiveSketch(input, sketch);
        this.container.setChanged();
    }

    private void setSelectedHeight(int height) {
        ItemStack input = this.container.getItem(PainterTableBlockEntity.URL_SLOT);
        ItemStack sketch = getActiveSketch(input);
        if (sketch.isEmpty()) {
            return;
        }
        int clamped = wrapSize(height);
        this.data.set(DATA_HEIGHT, clamped);
        sketch.set(ModDataComponents.SKETCH_HEIGHT, clamped);
        setActiveSketch(input, sketch);
        this.container.setChanged();
    }

    private boolean setSelectedDither(boolean enabled) {
        ItemStack input = this.container.getItem(PainterTableBlockEntity.URL_SLOT);
        ItemStack sketch = getActiveSketch(input);
        if (sketch.isEmpty()) {
            return false;
        }
        sketch.set(ModDataComponents.SKETCH_DITHER, enabled);
        setActiveSketch(input, sketch);
        this.container.setChanged();
        return true;
    }

    private static int wrapSize(int value) {
        return Math.max(MIN_MAP_SIZE, Math.min(MAX_MAP_SIZE, value));
    }

    private void handleDrawButton(Player player) {
        if (!(this.container instanceof PainterTableBlockEntity tableEntity)) {
            return;
        }
        if (tableEntity.isDrawing()) {
            tableEntity.cancelDrawing();
            this.broadcastChanges();
            return;
        }
        startDrawing(player, tableEntity);
    }

    private void startDrawing(Player player, PainterTableBlockEntity tableEntity) {
        if (!(player.level() instanceof ServerLevel serverLevel)) {
            return;
        }

        ItemStack output = this.container.getItem(PainterTableBlockEntity.OUTPUT_SLOT);
        ItemStack urlInput = this.container.getItem(PainterTableBlockEntity.URL_SLOT);
        ItemStack urlSketch = getActiveSketch(urlInput);
        int width = this.getSelectedWidth();
        int height = this.getSelectedHeight();
        int requiredMaps = width * height;

        List<Container> nearbyContainers = getNeighborContainers(tableEntity);
        int totalMaps = countItemInSources(Items.PAPER, PainterTableBlockEntity.EMPTY_MAP_SLOT, nearbyContainers);
        if (!hasRequiredStoredDyes(1) || totalMaps < 1) {
            player.displayClientMessage(
                Component.translatable("message.paintertable.not_enough_resources", requiredMaps, requiredMaps, requiredMaps, requiredMaps, requiredMaps),
                true
            );
            return;
        }
        if (!output.isEmpty()) {
            player.displayClientMessage(Component.translatable("message.paintertable.output_not_empty"), true);
            return;
        }

        BufferedImage image;
        String imageLabel;
        String url = extractUrlFromPaper(urlSketch);
        String imageId = extractImageIdFromSketch(urlSketch);
        List<Integer> selectedTiles = getSelectedTileIndexes(urlSketch, width, height);
        int[] drawOrder = selectedTiles.isEmpty() ? buildFullTileOrder(width, height) : toIntArray(selectedTiles);
        if ((imageId == null || imageId.isBlank()) && url != null) {
            MapArtImageService.CacheStoreResult cached = MapArtImageService.cacheImageFromUrl(url);
            if (cached.imageId() == null || cached.imageId().isBlank()) {
                String normalized = cached.normalizedUrl() == null ? url : cached.normalizedUrl();
                player.displayClientMessage(Component.translatable("message.paintertable.image_load_failed_url", normalized), false);
                if (cached.error() != null && !cached.error().isBlank()) {
                    player.displayClientMessage(Component.translatable("message.paintertable.image_load_failed_url_reason", cached.error()), false);
                }
                return;
            }
            imageId = cached.imageId();
            String normalized = cached.normalizedUrl() == null ? url : cached.normalizedUrl();
            urlSketch.set(ModDataComponents.SKETCH_IMAGE_ID, imageId);
            urlSketch.set(ModDataComponents.SKETCH_URL, normalized);
            setActiveSketch(urlInput, urlSketch);
            this.container.setChanged();
            url = normalized;
        }

        if (imageId != null && !imageId.isBlank()) {
            image = MapArtImageService.loadScaledCachedImage(
                imageId,
                MapPaletteQuantizer.TILE_SIZE * width,
                MapPaletteQuantizer.TILE_SIZE * height
            );
            imageLabel = url == null ? imageId : url;
            if (image == null) {
                player.displayClientMessage(Component.translatable("message.paintertable.image_load_failed_url", imageLabel), false);
                return;
            }
        } else if (url != null) {
            MapArtImageService.UrlLoadResult remoteResult = MapArtImageService.loadScaledImageFromUrlDetailed(
                url,
                MapPaletteQuantizer.TILE_SIZE * width,
                MapPaletteQuantizer.TILE_SIZE * height
            );
            imageLabel = remoteResult.normalizedUrl() == null ? url : remoteResult.normalizedUrl();
            image = remoteResult.image();
            if (image == null) {
                player.displayClientMessage(Component.translatable("message.paintertable.image_load_failed_url", imageLabel), false);
                if (remoteResult.error() != null && !remoteResult.error().isBlank()) {
                    player.displayClientMessage(Component.translatable("message.paintertable.image_load_failed_url_reason", remoteResult.error()), false);
                }
                return;
            }
            imageId = hashLegacyId(imageLabel);
        } else {
            player.displayClientMessage(Component.translatable("message.paintertable.url_required"), true);
            return;
        }

        if (!tableEntity.startDrawing(image, imageLabel, imageId, width, height, drawOrder, isImproveImageEnabled(), player.getUUID())) {
            player.displayClientMessage(Component.translatable("message.paintertable.map_create_failed"), true);
            return;
        }
        this.broadcastChanges();
    }

    private boolean hasRequiredStoredDyes(int amountPerColor) {
        if (this.container instanceof PainterTableBlockEntity tableEntity) {
            return tableEntity.hasRequiredDyes(amountPerColor);
        }
        return false;
    }

    private void updateStoredDyeData() {
        if (!(this.container instanceof PainterTableBlockEntity tableEntity)) {
            return;
        }
        if (tableEntity.getLevel() == null || tableEntity.getLevel().isClientSide()) {
            return;
        }
        this.data.set(DATA_CYAN_STORED, tableEntity.getStoredDyeForSlot(PainterTableBlockEntity.CYAN_SLOT));
        this.data.set(DATA_MAGENTA_STORED, tableEntity.getStoredDyeForSlot(PainterTableBlockEntity.MAGENTA_SLOT));
        this.data.set(DATA_YELLOW_STORED, tableEntity.getStoredDyeForSlot(PainterTableBlockEntity.YELLOW_SLOT));
        this.data.set(DATA_BLACK_STORED, tableEntity.getStoredDyeForSlot(PainterTableBlockEntity.BLACK_SLOT));
        updateSketchOptionsData();
        this.data.set(DATA_DRAWING, tableEntity.isDrawing() ? 1 : 0);
        this.data.set(DATA_DRAW_COMPLETED, tableEntity.getDrawCompletedMaps());
        this.data.set(DATA_DRAW_TOTAL, tableEntity.getDrawTotalMaps());
        this.data.set(DATA_DRAW_WIDTH, tableEntity.getDrawWidth());
        this.data.set(DATA_DRAW_HEIGHT, tableEntity.getDrawHeight());
        this.data.set(DATA_DRAW_TICKS, tableEntity.getDrawCurrentMapTicks());
    }

    private void updateSketchOptionsData() {
        ItemStack input = this.container.getItem(PainterTableBlockEntity.URL_SLOT);
        ItemStack sketch = getActiveSketch(input);
        if (sketch.isEmpty()) {
            this.data.set(DATA_WIDTH, 1);
            this.data.set(DATA_HEIGHT, 1);
            this.data.set(DATA_DITHER, 1);
            return;
        }
        int width = wrapSize(readSketchValue(sketch, ModDataComponents.SKETCH_WIDTH, 1));
        int height = wrapSize(readSketchValue(sketch, ModDataComponents.SKETCH_HEIGHT, 1));
        boolean dither = readSketchValue(sketch, ModDataComponents.SKETCH_DITHER, true);
        String normalizedSelection = normalizeSelectionCsv(sketch.get(ModDataComponents.SKETCH_SELECTION), width, height);
        this.data.set(DATA_WIDTH, width);
        this.data.set(DATA_HEIGHT, height);
        this.data.set(DATA_DITHER, dither ? 1 : 0);
        sketch.set(ModDataComponents.SKETCH_WIDTH, width);
        sketch.set(ModDataComponents.SKETCH_HEIGHT, height);
        sketch.set(ModDataComponents.SKETCH_DITHER, dither);
        if (normalizedSelection.isEmpty()) {
            sketch.remove(ModDataComponents.SKETCH_SELECTION);
        } else {
            sketch.set(ModDataComponents.SKETCH_SELECTION, normalizedSelection);
        }
        setActiveSketch(input, sketch);
        this.container.setChanged();
    }

    private static <T> T readSketchValue(
        ItemStack sketch,
        DeferredHolder<DataComponentType<?>, DataComponentType<T>> component,
        T fallback
    ) {
        T value = sketch.get(component);
        return value == null ? fallback : value;
    }

    private static String hashLegacyId(String text) {
        if (text == null || text.isBlank()) {
            return "legacy";
        }
        return Integer.toHexString(text.hashCode());
    }

    private List<Container> getNeighborContainers(PainterTableBlockEntity tableEntity) {
        List<Container> containers = new ArrayList<>();
        var level = tableEntity.getLevel();
        if (level == null) {
            return containers;
        }
        for (Direction direction : Direction.values()) {
            var blockEntity = level.getBlockEntity(tableEntity.getBlockPos().relative(direction));
            if (blockEntity instanceof Container neighbor && neighbor != this.container) {
                containers.add(neighbor);
            }
        }
        return containers;
    }

    private int countItemInSources(Item item, int tableSlot, List<Container> neighbors) {
        int total = 0;
        ItemStack own = this.container.getItem(tableSlot);
        if (own.is(item)) {
            total += own.getCount();
        }
        for (Container neighbor : neighbors) {
            for (int i = 0; i < neighbor.getContainerSize(); i++) {
                ItemStack stack = neighbor.getItem(i);
                if (stack.is(item)) {
                    total += stack.getCount();
                }
            }
        }
        return total;
    }

    private boolean consumeItemFromSources(Item item, int amount, int tableSlot, List<Container> neighbors) {
        int left = amount;
        ItemStack own = this.container.getItem(tableSlot);
        if (own.is(item) && left > 0) {
            int take = Math.min(left, own.getCount());
            own.shrink(take);
            left -= take;
        }

        for (Container neighbor : neighbors) {
            if (left <= 0) {
                break;
            }
            for (int i = 0; i < neighbor.getContainerSize() && left > 0; i++) {
                ItemStack stack = neighbor.getItem(i);
                if (!stack.is(item)) {
                    continue;
                }
                int take = Math.min(left, stack.getCount());
                stack.shrink(take);
                left -= take;
                neighbor.setChanged();
            }
        }

        return left <= 0;
    }

    private static int getMatchingInputMenuSlot(ItemStack stack) {
        if (PainterTableBlockEntity.isAllowedDyeForSlot(PainterTableBlockEntity.CYAN_SLOT, stack)) {
            return TABLE_FIRST_SLOT + PainterTableBlockEntity.CYAN_SLOT;
        }
        if (PainterTableBlockEntity.isAllowedDyeForSlot(PainterTableBlockEntity.MAGENTA_SLOT, stack)) {
            return TABLE_FIRST_SLOT + PainterTableBlockEntity.MAGENTA_SLOT;
        }
        if (PainterTableBlockEntity.isAllowedDyeForSlot(PainterTableBlockEntity.YELLOW_SLOT, stack)) {
            return TABLE_FIRST_SLOT + PainterTableBlockEntity.YELLOW_SLOT;
        }
        if (PainterTableBlockEntity.isAllowedDyeForSlot(PainterTableBlockEntity.BLACK_SLOT, stack)) {
            return TABLE_FIRST_SLOT + PainterTableBlockEntity.BLACK_SLOT;
        }
        if (stack.is(Items.PAPER)) {
            return TABLE_FIRST_SLOT + PainterTableBlockEntity.EMPTY_MAP_SLOT;
        }
        if (stack.is(ModBlocks.SKETCH.get()) || stack.is(ModBlocks.SKETCH_BOOK.get())) {
            return TABLE_FIRST_SLOT + PainterTableBlockEntity.URL_SLOT;
        }
        return -1;
    }

    public static String extractUrlFromPaper(ItemStack item) {
        ItemStack sketch = getActiveSketch(item);
        if (sketch.isEmpty()) {
            return null;
        }

        String sketchUrl = sketch.get(ModDataComponents.SKETCH_URL);
        if (sketchUrl != null && !sketchUrl.isBlank()) {
            return sketchUrl;
        }

        Component customName = sketch.get(DataComponents.CUSTOM_NAME);
        if (customName == null) {
            return null;
        }
        return findFirstUrl(customName.getString());
    }

    public static String extractImageIdFromSketch(ItemStack item) {
        ItemStack sketch = getActiveSketch(item);
        if (sketch.isEmpty()) {
            return null;
        }
        String id = sketch.get(ModDataComponents.SKETCH_IMAGE_ID);
        if (id == null || id.isBlank()) {
            return null;
        }
        return id;
    }

    public static List<Integer> getSelectedTileIndexes(ItemStack item, int width, int height) {
        ItemStack sketch = getActiveSketch(item);
        if (sketch.isEmpty()) {
            return List.of();
        }
        String csv = sketch.get(ModDataComponents.SKETCH_SELECTION);
        return parseSelectionCsv(csv, width, height);
    }

    public static String encodeSelectedTileIndexes(Iterable<Integer> indexes, int width, int height) {
        if (indexes == null) {
            return "";
        }
        int max = Math.max(1, width * height);
        Set<Integer> unique = new LinkedHashSet<>();
        for (Integer index : indexes) {
            if (index == null || index < 0 || index >= max) {
                continue;
            }
            unique.add(index);
        }
        if (unique.isEmpty()) {
            return "";
        }
        StringBuilder builder = new StringBuilder();
        for (int index : unique) {
            if (builder.length() > 0) {
                builder.append(',');
            }
            builder.append(index);
        }
        return builder.toString();
    }

    private static String normalizeSelectionCsv(String selectionCsv, int width, int height) {
        List<Integer> parsed = parseSelectionCsv(selectionCsv, width, height);
        return encodeSelectedTileIndexes(parsed, width, height);
    }

    private static List<Integer> parseSelectionCsv(String selectionCsv, int width, int height) {
        if (selectionCsv == null || selectionCsv.isBlank()) {
            return List.of();
        }
        int max = Math.max(1, width * height);
        Set<Integer> unique = new LinkedHashSet<>();
        String[] parts = selectionCsv.split(",");
        for (String part : parts) {
            if (part == null) {
                continue;
            }
            String token = part.trim();
            if (token.isEmpty()) {
                continue;
            }
            try {
                int value = Integer.parseInt(token);
                if (value >= 0 && value < max) {
                    unique.add(value);
                }
            } catch (NumberFormatException ignored) {
            }
        }
        if (unique.isEmpty()) {
            return List.of();
        }
        return List.copyOf(unique);
    }

    private static int[] buildFullTileOrder(int width, int height) {
        int total = Math.max(1, width * height);
        int[] order = new int[total];
        for (int i = 0; i < total; i++) {
            order[i] = i;
        }
        return order;
    }

    private static int[] toIntArray(List<Integer> values) {
        int[] out = new int[values.size()];
        for (int i = 0; i < values.size(); i++) {
            out[i] = values.get(i);
        }
        return out;
    }

    private static String findFirstUrl(String text) {
        Matcher matcher = URL_PATTERN.matcher(text == null ? "" : text.trim());
        if (!matcher.find()) {
            return null;
        }
        String url = matcher.group(1);
        while (!url.isEmpty() && ".,;:!?)]}\"'".indexOf(url.charAt(url.length() - 1)) >= 0) {
            url = url.substring(0, url.length() - 1);
        }
        if (url.startsWith("http://") || url.startsWith("https://")) {
            return url;
        }
        return null;
    }

    private static boolean isUrlInputItem(ItemStack stack) {
        if (stack.isEmpty()) {
            return false;
        }
        return stack.is(ModBlocks.SKETCH.get()) || stack.is(ModBlocks.SKETCH_BOOK.get());
    }

    private static ItemStack getActiveSketch(ItemStack input) {
        if (input.isEmpty()) {
            return ItemStack.EMPTY;
        }
        if (input.is(ModBlocks.SKETCH.get())) {
            return input;
        }
        if (input.is(ModBlocks.SKETCH_BOOK.get())) {
            return SketchBookData.getPage(input, SketchBookData.getCurrentPage(input));
        }
        return ItemStack.EMPTY;
    }

    private static void setActiveSketch(ItemStack input, ItemStack sketch) {
        if (input.is(ModBlocks.SKETCH.get())) {
            return;
        }
        if (input.is(ModBlocks.SKETCH_BOOK.get())) {
            SketchBookData.setPage(input, SketchBookData.getCurrentPage(input), sketch);
        }
    }

    private static Container resolveContainer(Inventory playerInventory, BlockPos pos) {
        if (playerInventory.player.level().getBlockEntity(pos) instanceof Container container) {
            return container;
        }
        return new SimpleContainer(TABLE_SLOT_COUNT);
    }

    private static ContainerLevelAccess resolveAccess(Inventory playerInventory, BlockPos pos) {
        return ContainerLevelAccess.create(playerInventory.player.level(), pos);
    }

    private static ContainerLevelAccess resolveAccess(Inventory playerInventory, Container container) {
        if (container instanceof PainterTableBlockEntity tableBlockEntity) {
            return ContainerLevelAccess.create(playerInventory.player.level(), tableBlockEntity.getBlockPos());
        }
        return ContainerLevelAccess.NULL;
    }
}
