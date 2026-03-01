package me.vital1ks.menu;

import me.vital1ks.block.entity.PainterTableBlockEntity;
import me.vital1ks.image.MapArtImageService;
import me.vital1ks.image.MapPaletteQuantizer;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.MapItem;
import net.minecraft.world.item.component.WritableBookContent;
import net.minecraft.world.item.component.WrittenBookContent;
import net.minecraft.world.level.saveddata.maps.MapItemSavedData;

import java.awt.image.BufferedImage;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class PainterTableMenu extends AbstractContainerMenu {
	private static final int TABLE_SLOT_COUNT = PainterTableBlockEntity.CONTAINER_SIZE;
	private static final int GUIDE_SLOT_COUNT = 9;
	private static final int INPUT_ROW_SLOT_COUNT = 9;
	private static final int CONTROL_ROW_SLOT_COUNT = 9;
	private static final int UI_SLOT_COUNT = GUIDE_SLOT_COUNT + INPUT_ROW_SLOT_COUNT + CONTROL_ROW_SLOT_COUNT;
	private static final int PLAYER_INV_SLOT_COUNT = 27;
	private static final int HOTBAR_SLOT_COUNT = 9;
	private static final int PLAYER_SLOT_COUNT = PLAYER_INV_SLOT_COUNT + HOTBAR_SLOT_COUNT;

	private static final int GUIDE_FIRST_SLOT = 0;
	private static final int INPUT_FIRST_SLOT = GUIDE_FIRST_SLOT + GUIDE_SLOT_COUNT;
	private static final int CONTROL_FIRST_SLOT = INPUT_FIRST_SLOT + INPUT_ROW_SLOT_COUNT;
	private static final int PLAYER_FIRST_SLOT = CONTROL_FIRST_SLOT + CONTROL_ROW_SLOT_COUNT;

	private static final int MIN_MAP_SIZE = 1;
	private static final int MAX_MAP_SIZE = 16;
	private static final Pattern URL_PATTERN = Pattern.compile("(https?://\\S+)");
	private static final int WIDTH_BUTTON_UI_SLOT = 6;
	private static final int HEIGHT_BUTTON_UI_SLOT = 7;
	private static final int DRAW_BUTTON_UI_SLOT = 8;
	private static final int DITHER_BUTTON_UI_SLOT = 5;

	private final Container container;
	private final Container guideContainer;
	private final Container controlContainer;
	private int selectedWidth;
	private int selectedHeight;
	private boolean improveImageEnabled;

	public PainterTableMenu(int syncId, Inventory playerInventory, Container container) {
		super(MenuType.GENERIC_9x3, syncId);
		checkContainerSize(container, TABLE_SLOT_COUNT);
		this.container = container;
		this.guideContainer = new SimpleContainer(GUIDE_SLOT_COUNT);
		this.controlContainer = new SimpleContainer(CONTROL_ROW_SLOT_COUNT);
		this.selectedWidth = 1;
		this.selectedHeight = 1;
		this.improveImageEnabled = true;

		container.startOpen(playerInventory.player);

		// Top row: hints only for input slots.
		for (int i = 0; i < GUIDE_SLOT_COUNT; i++) {
			this.addSlot(createLockedSlot(this.guideContainer, i, 8 + i * 18, 20));
		}

		// Middle row: inputs + output.
		this.addSlot(new Slot(container, PainterTableBlockEntity.CYAN_SLOT, 8, 38) {
			@Override
			public boolean mayPlace(ItemStack stack) {
				return PainterTableBlockEntity.isAllowedDyeForSlot(PainterTableBlockEntity.CYAN_SLOT, stack);
			}
		});
		this.addSlot(new Slot(container, PainterTableBlockEntity.MAGENTA_SLOT, 26, 38) {
			@Override
			public boolean mayPlace(ItemStack stack) {
				return PainterTableBlockEntity.isAllowedDyeForSlot(PainterTableBlockEntity.MAGENTA_SLOT, stack);
			}
		});
		this.addSlot(new Slot(container, PainterTableBlockEntity.YELLOW_SLOT, 44, 38) {
			@Override
			public boolean mayPlace(ItemStack stack) {
				return PainterTableBlockEntity.isAllowedDyeForSlot(PainterTableBlockEntity.YELLOW_SLOT, stack);
			}
		});
		this.addSlot(new Slot(container, PainterTableBlockEntity.BLACK_SLOT, 62, 38) {
			@Override
			public boolean mayPlace(ItemStack stack) {
				return PainterTableBlockEntity.isAllowedDyeForSlot(PainterTableBlockEntity.BLACK_SLOT, stack);
			}
		});
		this.addSlot(new Slot(container, PainterTableBlockEntity.EMPTY_MAP_SLOT, 80, 38) {
			@Override
			public boolean mayPlace(ItemStack stack) {
				return stack.is(Items.MAP);
			}
		});
		this.addSlot(new Slot(container, PainterTableBlockEntity.URL_SLOT, 98, 38) {
			@Override
			public boolean mayPlace(ItemStack stack) {
				return isUrlInputItem(stack);
			}
		});
		this.addSlot(createLockedSlot(this.controlContainer, 0, 116, 38));
		this.addSlot(createLockedSlot(this.controlContainer, 1, 134, 38));
		this.addSlot(new Slot(container, PainterTableBlockEntity.OUTPUT_SLOT, 152, 38) {
			@Override
			public boolean mayPlace(ItemStack stack) {
				return false;
			}
		});

		// Bottom row: controls.
		this.addSlot(createLockedSlot(this.controlContainer, 2, 8, 56));
		this.addSlot(createLockedSlot(this.controlContainer, 3, 26, 56));
		this.addSlot(createLockedSlot(this.controlContainer, 4, 44, 56));
		this.addSlot(createLockedSlot(this.controlContainer, 1, 62, 56));
		this.addSlot(createLockedSlot(this.controlContainer, 0, 80, 56));
		this.addSlot(createButtonSlot(this.controlContainer, DITHER_BUTTON_UI_SLOT, 98, 56));
		this.addSlot(createButtonSlot(this.controlContainer, WIDTH_BUTTON_UI_SLOT, 116, 56));
		this.addSlot(createButtonSlot(this.controlContainer, HEIGHT_BUTTON_UI_SLOT, 134, 56));
		this.addSlot(createButtonSlot(this.controlContainer, DRAW_BUTTON_UI_SLOT, 152, 56));

		for (int row = 0; row < 3; row++) {
			for (int col = 0; col < 9; col++) {
				this.addSlot(new Slot(playerInventory, col + row * 9 + 9, 8 + col * 18, 84 + row * 18));
			}
		}

		for (int col = 0; col < 9; col++) {
			this.addSlot(new Slot(playerInventory, col, 8 + col * 18, 142));
		}

		updateGuideRow();
		updateButtons();
	}

	@Override
	public void clicked(int slotIndex, int button, ClickType actionType, Player player) {
		if (slotIndex == CONTROL_FIRST_SLOT + 6) {
			changeWidth(button == 1 ? -1 : 1);
			return;
		}
		if (slotIndex == CONTROL_FIRST_SLOT + 7) {
			changeHeight(button == 1 ? -1 : 1);
			return;
		}
		if (slotIndex == CONTROL_FIRST_SLOT + 8) {
			draw(player);
			return;
		}
		if (slotIndex == CONTROL_FIRST_SLOT + 5) {
			this.improveImageEnabled = !this.improveImageEnabled;
			updateButtons();
			return;
		}
		super.clicked(slotIndex, button, actionType, player);
	}

	@Override
	public ItemStack quickMoveStack(Player player, int slotIndex) {
		Slot slot = this.slots.get(slotIndex);
		if (!slot.hasItem()) {
			return ItemStack.EMPTY;
		}

		ItemStack originalStack = slot.getItem();
		ItemStack stackCopy = originalStack.copy();

		if (slotIndex < PLAYER_FIRST_SLOT) {
			boolean isInputSlot =
				(slotIndex >= INPUT_FIRST_SLOT && slotIndex <= INPUT_FIRST_SLOT + 5)
					|| slotIndex == INPUT_FIRST_SLOT + 8;
			if (!isInputSlot) {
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
		return this.container.stillValid(player);
	}

	@Override
	public void removed(Player player) {
		super.removed(player);
		this.container.stopOpen(player);
	}

	private void updateGuideRow() {
		this.guideContainer.setItem(0, namedHintItem(Items.CYAN_DYE, "tooltip.paintertable.hint_cyan"));
		this.guideContainer.setItem(1, namedHintItem(Items.MAGENTA_DYE, "tooltip.paintertable.hint_magenta"));
		this.guideContainer.setItem(2, namedHintItem(Items.YELLOW_DYE, "tooltip.paintertable.hint_yellow"));
		this.guideContainer.setItem(3, namedHintItem(Items.BLACK_DYE, "tooltip.paintertable.hint_black"));
		this.guideContainer.setItem(4, namedHintItem(Items.MAP, "tooltip.paintertable.hint_empty_map"));
		this.guideContainer.setItem(5, namedHintItem(Items.PAPER, "tooltip.paintertable.hint_url"));
		this.guideContainer.setItem(6, fillerPane());
		this.guideContainer.setItem(7, fillerPane());
		this.guideContainer.setItem(8, fillerPane());
	}

	private Slot createLockedSlot(Container owner, int index, int x, int y) {
		return new Slot(owner, index, x, y) {
			@Override
			public boolean mayPlace(ItemStack stack) {
				return false;
			}

			@Override
			public boolean mayPickup(Player player) {
				return false;
			}
		};
	}

	private Slot createButtonSlot(Container owner, int index, int x, int y) {
		return new Slot(owner, index, x, y) {
			@Override
			public boolean mayPlace(ItemStack stack) {
				return false;
			}

			@Override
			public boolean mayPickup(Player player) {
				return false;
			}
		};
	}

	private void changeWidth(int delta) {
		this.selectedWidth = wrapSize(this.selectedWidth + delta);
		updateButtons();
	}

	private void changeHeight(int delta) {
		this.selectedHeight = wrapSize(this.selectedHeight + delta);
		updateButtons();
	}

	private static int wrapSize(int value) {
		if (value < MIN_MAP_SIZE) {
			return MAX_MAP_SIZE;
		}
		if (value > MAX_MAP_SIZE) {
			return MIN_MAP_SIZE;
		}
		return value;
	}

	private void draw(Player player) {
		if (!(player.level() instanceof ServerLevel serverLevel)) {
			return;
		}

		ItemStack cyan = this.container.getItem(PainterTableBlockEntity.CYAN_SLOT);
		ItemStack magenta = this.container.getItem(PainterTableBlockEntity.MAGENTA_SLOT);
		ItemStack yellow = this.container.getItem(PainterTableBlockEntity.YELLOW_SLOT);
		ItemStack black = this.container.getItem(PainterTableBlockEntity.BLACK_SLOT);
		ItemStack emptyMap = this.container.getItem(PainterTableBlockEntity.EMPTY_MAP_SLOT);
		ItemStack output = this.container.getItem(PainterTableBlockEntity.OUTPUT_SLOT);
		ItemStack urlPaper = this.container.getItem(PainterTableBlockEntity.URL_SLOT);
		int requiredMaps = this.selectedWidth * this.selectedHeight;

		List<Container> nearbyContainers = getNeighborContainers();
		int totalCyan = countItemInSources(Items.CYAN_DYE, PainterTableBlockEntity.CYAN_SLOT, nearbyContainers);
		int totalMagenta = countItemInSources(Items.MAGENTA_DYE, PainterTableBlockEntity.MAGENTA_SLOT, nearbyContainers);
		int totalYellow = countItemInSources(Items.YELLOW_DYE, PainterTableBlockEntity.YELLOW_SLOT, nearbyContainers);
		int totalBlack = countItemInSources(Items.BLACK_DYE, PainterTableBlockEntity.BLACK_SLOT, nearbyContainers);
		int totalMaps = countItemInSources(Items.MAP, PainterTableBlockEntity.EMPTY_MAP_SLOT, nearbyContainers);
		if (totalCyan < requiredMaps || totalMagenta < requiredMaps || totalYellow < requiredMaps || totalBlack < requiredMaps || totalMaps < requiredMaps) {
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

		if (!cyan.is(Items.CYAN_DYE) || !magenta.is(Items.MAGENTA_DYE) || !yellow.is(Items.YELLOW_DYE) || !black.is(Items.BLACK_DYE) || !emptyMap.is(Items.MAP)) {
			// Missing local stack can still be compensated by neighboring storage.
		}

		String imageLabel;
		BufferedImage image;
		String linkHash;
		String url = extractUrlFromPaper(urlPaper);
		if (url != null) {
			MapArtImageService.UrlLoadResult remoteResult = MapArtImageService.loadScaledImageFromUrlDetailed(
				url,
				MapPaletteQuantizer.TILE_SIZE * this.selectedWidth,
				MapPaletteQuantizer.TILE_SIZE * this.selectedHeight
			);
			imageLabel = remoteResult.normalizedUrl() == null ? url : remoteResult.normalizedUrl();
			linkHash = hashUrl(imageLabel);
			image = remoteResult.image();
			if (image == null) {
				player.displayClientMessage(Component.translatable("message.paintertable.image_load_failed_url", imageLabel), false);
				if (remoteResult.error() != null && !remoteResult.error().isBlank()) {
					player.displayClientMessage(Component.translatable("message.paintertable.image_load_failed_url_reason", remoteResult.error()), false);
				}
				return;
			}
		} else {
			player.displayClientMessage(Component.translatable("message.paintertable.url_required"), true);
			return;
		}

		List<ItemStack> results = new ArrayList<>();
		for (int tileY = 0; tileY < this.selectedHeight; tileY++) {
			for (int tileX = 0; tileX < this.selectedWidth; tileX++) {
				ItemStack result = MapItem.create(serverLevel, player.blockPosition().getX(), player.blockPosition().getZ(), (byte) 0, false, false);
				MapItemSavedData mapData = MapItem.getSavedData(result, serverLevel);
				if (mapData == null) {
					player.displayClientMessage(Component.translatable("message.paintertable.map_create_failed"), true);
					return;
				}

				MapPaletteQuantizer.renderTile(
					image,
					mapData,
					tileX * MapPaletteQuantizer.TILE_SIZE,
					tileY * MapPaletteQuantizer.TILE_SIZE,
					this.improveImageEnabled
				);

				var mapId = result.get(DataComponents.MAP_ID);
				if (mapId != null) {
					serverLevel.setMapData(mapId, mapData.locked());
				}

				if (this.selectedWidth == 1 && this.selectedHeight == 1) {
					result.set(DataComponents.CUSTOM_NAME, Component.literal("Map Art: " + linkHash));
				} else {
					int index = tileY * this.selectedWidth + tileX + 1;
					int total = this.selectedWidth * this.selectedHeight;
					result.set(DataComponents.CUSTOM_NAME, Component.literal("Map Art: " + linkHash + " [" + index + "/" + total + "]"));
				}
				results.add(result);
			}
		}

		boolean consumed =
			consumeItemFromSources(Items.CYAN_DYE, requiredMaps, PainterTableBlockEntity.CYAN_SLOT, nearbyContainers)
				&& consumeItemFromSources(Items.MAGENTA_DYE, requiredMaps, PainterTableBlockEntity.MAGENTA_SLOT, nearbyContainers)
				&& consumeItemFromSources(Items.YELLOW_DYE, requiredMaps, PainterTableBlockEntity.YELLOW_SLOT, nearbyContainers)
				&& consumeItemFromSources(Items.BLACK_DYE, requiredMaps, PainterTableBlockEntity.BLACK_SLOT, nearbyContainers)
				&& consumeItemFromSources(Items.MAP, requiredMaps, PainterTableBlockEntity.EMPTY_MAP_SLOT, nearbyContainers);
		if (!consumed) {
			player.displayClientMessage(Component.translatable("message.paintertable.not_enough_resources_runtime"), true);
			return;
		}

		this.container.setItem(PainterTableBlockEntity.OUTPUT_SLOT, results.get(0));
		List<Container> storageTargets = getNeighborContainers();
		for (int i = 1; i < results.size(); i++) {
			deliverResultStack(player, results.get(i), storageTargets);
		}

		this.container.setChanged();
		this.broadcastChanges();
		player.displayClientMessage(Component.translatable("message.paintertable.draw_success", imageLabel), true);
	}

	private static String hashUrl(String url) {
		try {
			MessageDigest digest = MessageDigest.getInstance("SHA-256");
			byte[] bytes = digest.digest(url.getBytes(StandardCharsets.UTF_8));
			StringBuilder hex = new StringBuilder(bytes.length * 2);
			for (byte b : bytes) {
				hex.append(String.format("%02x", b));
			}
			// Keep item names short and readable.
			return hex.substring(0, 16);
		} catch (Exception ignored) {
			return Integer.toHexString(url.hashCode());
		}
	}

	private void updateButtons() {
		this.controlContainer.setItem(0, fillerPane());
		this.controlContainer.setItem(1, fillerPane());
		this.controlContainer.setItem(2, fillerPane());
		this.controlContainer.setItem(3, fillerPane());
		this.controlContainer.setItem(4, fillerPane());
		this.controlContainer.setItem(5, fillerPane());

		ItemStack width = new ItemStack(Items.MAP);
		width.set(DataComponents.CUSTOM_NAME, Component.translatable("ui.paintertable.width_button", this.selectedWidth));
		this.controlContainer.setItem(WIDTH_BUTTON_UI_SLOT, width);

		ItemStack height = new ItemStack(Items.MAP);
		height.set(DataComponents.CUSTOM_NAME, Component.translatable("ui.paintertable.height_button", this.selectedHeight));
		this.controlContainer.setItem(HEIGHT_BUTTON_UI_SLOT, height);

		ItemStack draw = new ItemStack(Items.PAINTING);
		draw.set(DataComponents.CUSTOM_NAME, Component.translatable("ui.paintertable.draw_button"));
		this.controlContainer.setItem(DRAW_BUTTON_UI_SLOT, draw);

		ItemStack dither = new ItemStack(this.improveImageEnabled ? Items.LIME_DYE : Items.GRAY_DYE);
		dither.set(DataComponents.CUSTOM_NAME, Component.translatable("ui.paintertable.dither_button"));
		this.controlContainer.setItem(DITHER_BUTTON_UI_SLOT, dither);

		this.container.setChanged();
		this.broadcastChanges();
	}

	private static ItemStack namedHintItem(Item item, String translationKey) {
		ItemStack stack = new ItemStack(item);
		stack.set(DataComponents.CUSTOM_NAME, Component.translatable(translationKey));
		return stack;
	}

	private static ItemStack fillerPane() {
		return new ItemStack(Items.BLACK_STAINED_GLASS_PANE);
	}

	private List<Container> getNeighborContainers() {
		List<Container> containers = new ArrayList<>();
		if (!(this.container instanceof PainterTableBlockEntity tableEntity)) {
			return containers;
		}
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

	private void deliverResultStack(Player player, ItemStack stack, List<Container> storageTargets) {
		ItemStack remaining = stack.copy();

		for (Container storage : storageTargets) {
			if (remaining.isEmpty()) {
				break;
			}
			remaining = tryInsertIntoContainerPartial(storage, remaining);
		}

		if (!remaining.isEmpty()) {
			player.getInventory().add(remaining);
		}
		if (!remaining.isEmpty()) {
			player.drop(remaining.copy(), false);
			remaining.setCount(0);
		}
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

	private static ItemStack tryInsertIntoContainerPartial(Container container, ItemStack stack) {
		ItemStack remaining = stack.copy();

		for (int slot = 0; slot < container.getContainerSize(); slot++) {
			if (remaining.isEmpty()) {
				break;
			}

			ItemStack existing = container.getItem(slot);
			if (existing.isEmpty()) {
				continue;
			}
			if (!ItemStack.isSameItemSameComponents(existing, remaining)) {
				continue;
			}
			if (!container.canPlaceItem(slot, remaining)) {
				continue;
			}

			int maxInSlot = Math.min(existing.getMaxStackSize(), container.getMaxStackSize(remaining));
			int free = maxInSlot - existing.getCount();
			if (free <= 0) {
				continue;
			}
			int move = Math.min(free, remaining.getCount());
			existing.grow(move);
			remaining.shrink(move);
			container.setChanged();
		}

		for (int slot = 0; slot < container.getContainerSize(); slot++) {
			if (remaining.isEmpty()) {
				break;
			}
			ItemStack existing = container.getItem(slot);
			if (!existing.isEmpty()) {
				continue;
			}
			if (!container.canPlaceItem(slot, remaining)) {
				continue;
			}

			int move = Math.min(container.getMaxStackSize(remaining), remaining.getCount());
			container.setItem(slot, remaining.copyWithCount(move));
			remaining.shrink(move);
			container.setChanged();
		}

		return remaining;
	}

	private static int getMatchingInputMenuSlot(ItemStack stack) {
		if (PainterTableBlockEntity.isAllowedDyeForSlot(PainterTableBlockEntity.CYAN_SLOT, stack)) {
			return INPUT_FIRST_SLOT;
		}
		if (PainterTableBlockEntity.isAllowedDyeForSlot(PainterTableBlockEntity.MAGENTA_SLOT, stack)) {
			return INPUT_FIRST_SLOT + 1;
		}
		if (PainterTableBlockEntity.isAllowedDyeForSlot(PainterTableBlockEntity.YELLOW_SLOT, stack)) {
			return INPUT_FIRST_SLOT + 2;
		}
		if (PainterTableBlockEntity.isAllowedDyeForSlot(PainterTableBlockEntity.BLACK_SLOT, stack)) {
			return INPUT_FIRST_SLOT + 3;
		}
		if (stack.is(Items.MAP)) {
			return INPUT_FIRST_SLOT + 4;
		}
		if (stack.is(Items.PAPER) || stack.is(Items.WRITABLE_BOOK) || stack.is(Items.WRITTEN_BOOK)) {
			return INPUT_FIRST_SLOT + 5;
		}
		return -1;
	}

	private static String extractUrlFromPaper(ItemStack item) {
		if (!isUrlInputItem(item)) {
			return null;
		}

		if (item.is(Items.PAPER)) {
			Component customName = item.get(DataComponents.CUSTOM_NAME);
			if (customName == null) {
				return null;
			}
			return findFirstUrl(customName.getString());
		}

		if (item.is(Items.WRITABLE_BOOK)) {
			WritableBookContent content = item.get(DataComponents.WRITABLE_BOOK_CONTENT);
			if (content == null) {
				return null;
			}
			String text = content.getPages(false).reduce("", (a, b) -> a + "\n" + b);
			return findFirstUrl(text);
		}

		if (item.is(Items.WRITTEN_BOOK)) {
			WrittenBookContent content = item.get(DataComponents.WRITTEN_BOOK_CONTENT);
			if (content == null) {
				return null;
			}
			StringBuilder text = new StringBuilder();
			for (Component page : content.getPages(false)) {
				if (text.length() > 0) {
					text.append('\n');
				}
				text.append(page.getString());
			}
			return findFirstUrl(text.toString());
		}

		return null;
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
		if (stack.is(Items.PAPER)) {
			return true;
		}
		if (stack.is(Items.WRITABLE_BOOK)) {
			return true;
		}
		return stack.is(Items.WRITTEN_BOOK);
	}
}
