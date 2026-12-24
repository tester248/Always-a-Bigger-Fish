package cc.cassian.bigger_fish.gametest;

import cc.cassian.bigger_fish.CommonEvents;
import cc.cassian.bigger_fish.blocks.entity.FishBarrelBlockEntity;
import cc.cassian.bigger_fish.components.FishSize;
import cc.cassian.bigger_fish.inventory.FishBarrelMenu;
import cc.cassian.bigger_fish.items.FishBarrelItem;
import cc.cassian.bigger_fish.items.FishBarrelItemContainer;
import cc.cassian.bigger_fish.registry.BiggerFishBlocks;
import cc.cassian.bigger_fish.registry.BiggerFishComponentTypes;
import cc.cassian.bigger_fish.registry.BiggerFishItems;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.BundleContents;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.entity.EntityType;

import java.util.ArrayList;
import java.util.List;

/**
 * GameTests for the container-based fish barrel (issue #19 follow-up).
 */
public class FishBarrelGameTest {

	private static ItemStack fish(int count) {
		return BiggerFishItems.GOLDFISH.getDefaultInstance().copyWithCount(count);
	}

	private static int totalFish(ItemStack barrel) {
		ItemContainerContents contents = barrel.getOrDefault(DataComponents.CONTAINER, ItemContainerContents.EMPTY);
		return contents.nonEmptyItemCopyStream().mapToInt(ItemStack::getCount).sum();
	}

	private static int totalFish(FishBarrelBlockEntity barrel) {
		int total = 0;
		for (int i = 0; i < barrel.getContainerSize(); i++) {
			total += barrel.getItem(i).getCount();
		}
		return total;
	}

	@GameTest
	public void brokenBarrelKeepsFish(GameTestHelper helper) {
		BlockPos pos = new BlockPos(0, 1, 0);
		helper.setBlock(pos, BiggerFishBlocks.FISH_BARREL);
		FishBarrelBlockEntity barrel = helper.getBlockEntity(pos, FishBarrelBlockEntity.class);
		if (barrel == null) {
			throw new AssertionError("Fish barrel block entity not created");
		}
		barrel.setItem(0, fish(4));
		if (barrel.isEmpty()) {
			throw new AssertionError("Failed to insert fish into barrel");
		}

		// Simulate the real server break path (dropResources + block entity removal).
		BlockPos abs = helper.absolutePos(pos);
		helper.getLevel().destroyBlock(abs, true, null, 1);

		java.util.List<ItemEntity> dropped = new ArrayList<>();
		helper.getLevel().getEntities(net.minecraft.world.level.entity.EntityTypeTest.forClass(ItemEntity.class),
				e -> e.blockPosition().equals(abs)).forEach(dropped::add);

		if (dropped.size() != 1) {
			StringBuilder sb = new StringBuilder("Expected a single dropped barrel, found " + dropped.size() + " item entities:\n");
			for (ItemEntity en : dropped) {
				sb.append("  - ").append(en.getItem()).append(" at ").append(en.blockPosition()).append("\n");
			}
			throw new AssertionError(sb.toString());
		}
		ItemStack droppedItem = dropped.get(0).getItem();
		if (!droppedItem.is(BiggerFishBlocks.FISH_BARREL.asItem())) {
			throw new AssertionError("Dropped item was not a fish barrel: " + droppedItem);
		}
		int count = totalFish(droppedItem);
		if (count != 4) {
			throw new AssertionError("Barrel should retain 4 fish after breaking, found " + count + " in " + droppedItem);
		}
		helper.succeed();
	}

	@GameTest
	public void barrelIsMineableWithAxe(GameTestHelper helper) {
		BlockPos pos = new BlockPos(0, 1, 0);
		helper.setBlock(pos, BiggerFishBlocks.FISH_BARREL);
		if (!helper.getBlockState(pos).is(net.minecraft.tags.BlockTags.MINEABLE_WITH_AXE)) {
			throw new AssertionError("Fish barrel should be in #minecraft:mineable/axe");
		}
		helper.succeed();
	}

	@GameTest
	public void placedBarrelRestoresFish(GameTestHelper helper) {
		ServerPlayer player = (ServerPlayer) helper.makeMockServerPlayer(GameType.SURVIVAL);
		ItemStack barrelItem = new ItemStack(BiggerFishBlocks.FISH_BARREL);
		barrelItem.set(DataComponents.CONTAINER, ItemContainerContents.fromItems(List.of(fish(3))));
		player.setItemInHand(InteractionHand.MAIN_HAND, barrelItem);
		player.setShiftKeyDown(true);
		helper.placeAt(player, barrelItem, new BlockPos(0, 1, 0), Direction.UP);

		BlockPos placed = helper.absolutePos(new BlockPos(0, 1, 0).relative(Direction.UP));
		BlockEntity entity = helper.getLevel().getBlockEntity(placed);
		if (!(entity instanceof FishBarrelBlockEntity barrel)) {
			throw new AssertionError("Fish barrel was not placed at " + placed + ": " + helper.getLevel().getBlockState(placed));
		}
		int count = totalFish(barrel);
		if (count != 3) {
			throw new AssertionError("Placed barrel should contain 3 fish, found " + count);
		}
		helper.succeed();
	}

	@GameTest
	public void barrelMenuIsChestAndRestrictsItems(GameTestHelper helper) {
		BlockPos pos = new BlockPos(0, 1, 0);
		helper.setBlock(pos, BiggerFishBlocks.FISH_BARREL);
		FishBarrelBlockEntity barrel = helper.getBlockEntity(pos, FishBarrelBlockEntity.class);
		ServerPlayer player = (ServerPlayer) helper.makeMockServerPlayer(GameType.SURVIVAL);
		AbstractContainerMenu menu = barrel.createMenu(0, player.getInventory(), player);
		if (!(menu instanceof ChestMenu)) {
			throw new AssertionError("Expected a ChestMenu, got " + menu);
		}
		if (menu.getType() != MenuType.GENERIC_9x6) {
			throw new AssertionError("Expected GENERIC_9x6 menu, got " + menu.getType());
		}
		if (barrel.getContainerSize() != 54) {
			throw new AssertionError("Expected 54 slots, got " + barrel.getContainerSize());
		}
		if (!barrel.canPlaceItem(0, fish(1))) {
			throw new AssertionError("Barrel should accept mod fish");
		}
		if (!barrel.canPlaceItem(0, new ItemStack(Items.COD))) {
			throw new AssertionError("Barrel should accept vanilla fish");
		}
		if (barrel.canPlaceItem(0, new ItemStack(Items.STONE))) {
			throw new AssertionError("Barrel should reject non-fish items");
		}
		if (barrel.canPlaceItem(0, new ItemStack(Items.STICK))) {
			throw new AssertionError("Barrel should reject fishing junk (stick)");
		}
		if (barrel.canPlaceItem(0, new ItemStack(Items.BOW))) {
			throw new AssertionError("Barrel should reject fishing treasure (bow)");
		}
		if (menu.slots.get(0).mayPlace(new ItemStack(Items.STONE))) {
			throw new AssertionError("Menu slot should reject non-fish items");
		}
		if (!menu.slots.get(0).mayPlace(fish(1))) {
			throw new AssertionError("Menu slot should accept fish");
		}
		barrel.setItem(1, new ItemStack(Items.STONE));
		if (!barrel.getItem(1).isEmpty()) {
			throw new AssertionError("setItem should reject non-fish items, found " + barrel.getItem(1));
		}
		helper.succeed();
	}

	@GameTest
	public void itemBarrelContainerWritesToStack(GameTestHelper helper) {
		ServerPlayer player = (ServerPlayer) helper.makeMockServerPlayer(GameType.SURVIVAL);
		ItemStack barrelItem = new ItemStack(BiggerFishBlocks.FISH_BARREL);
		barrelItem.set(DataComponents.CONTAINER, ItemContainerContents.fromItems(List.of(fish(2))));
		player.setItemInHand(InteractionHand.MAIN_HAND, barrelItem);
		FishBarrelItemContainer container = new FishBarrelItemContainer(player, InteractionHand.MAIN_HAND, barrelItem);
		if (container.getItem(0).getCount() != 2) {
			throw new AssertionError("Item barrel container should be initialised with 2 existing fish, found " + container.getItem(0));
		}
		if (!container.canPlaceItem(0, fish(1))) {
			throw new AssertionError("Item barrel container should accept fish");
		}
		if (container.canPlaceItem(0, new ItemStack(Items.STONE))) {
			throw new AssertionError("Item barrel container should reject non-fish");
		}
		if (container.canPlaceItem(0, new ItemStack(Items.STICK))) {
			throw new AssertionError("Item barrel container should reject fishing junk (stick)");
		}
		if (!container.stillValid(player)) {
			throw new AssertionError("Item barrel container should be valid while held");
		}
		container.setItem(1, fish(3));
		if (totalFish(barrelItem) != 5) {
			throw new AssertionError("Item barrel should contain 5 fish after editing, found " + totalFish(barrelItem));
		}
		FishBarrelMenu itemMenu = new FishBarrelMenu(0, player.getInventory(), container);
		if (itemMenu.slots.get(0).mayPlace(new ItemStack(Items.STONE))) {
			throw new AssertionError("Item barrel menu slot should reject non-fish items");
		}
		if (!itemMenu.slots.get(0).mayPlace(fish(1))) {
			throw new AssertionError("Item barrel menu slot should accept fish");
		}
		helper.succeed();
	}

	@GameTest
	public void offhandBarrelCollectsCaughtFish(GameTestHelper helper) {
		ServerPlayer player = (ServerPlayer) helper.makeMockServerPlayer(GameType.SURVIVAL);
		ItemStack barrelItem = new ItemStack(BiggerFishBlocks.FISH_BARREL);
		player.setItemInHand(InteractionHand.OFF_HAND, barrelItem);
		ItemEntity itemEntity = new ItemEntity(helper.getLevel(), 0, 0, 0, fish(3));
		CommonEvents.tryInsertingIntoFishBarrel(player.getInventory(), itemEntity);
		if (totalFish(player.getOffhandItem()) != 3) {
			throw new AssertionError("Offhand barrel should have collected 3 fish, found " + totalFish(player.getOffhandItem()));
		}
		if (!itemEntity.getItem().isEmpty()) {
			throw new AssertionError("Fish item entity should be empty after collection, found " + itemEntity.getItem());
		}
		helper.succeed();
	}

	@GameTest
	public void offhandBarrelCollectsWhileOpen(GameTestHelper helper) {
		ServerPlayer player = (ServerPlayer) helper.makeMockServerPlayer(GameType.SURVIVAL);
		ItemStack barrelItem = new ItemStack(BiggerFishBlocks.FISH_BARREL);
		player.setItemInHand(InteractionHand.OFF_HAND, barrelItem);
		FishBarrelItemContainer container = new FishBarrelItemContainer(player, InteractionHand.OFF_HAND, barrelItem);
		player.containerMenu = new ChestMenu(MenuType.GENERIC_9x6, 0, player.getInventory(), container, 6);
		ItemEntity itemEntity = new ItemEntity(helper.getLevel(), 0, 0, 0, fish(2));
		CommonEvents.tryInsertingIntoFishBarrel(player.getInventory(), itemEntity);
		if (container.getItem(0).getCount() != 2) {
			throw new AssertionError("Open barrel container should show 2 collected fish, found " + container.getItem(0));
		}
		if (totalFish(player.getOffhandItem()) != 2) {
			throw new AssertionError("Offhand barrel should have collected 2 fish, found " + totalFish(player.getOffhandItem()));
		}
		helper.succeed();
	}

	private static ItemStack legacyBundleBarrel(int count, boolean uniqueSizes) {
		ItemStack barrel = new ItemStack(BiggerFishBlocks.FISH_BARREL);
		BundleContents.Mutable mutable = BundleContents.EMPTY.asMutable();
		for (int i = 0; i < count; i++) {
			ItemStack stack = fish(1);
			if (uniqueSizes) {
				stack.set(BiggerFishComponentTypes.SIZE.get(), new FishSize(i + 1));
			}
			mutable.tryInsert(stack);
		}
		barrel.set(DataComponents.BUNDLE_CONTENTS, mutable.toImmutable());
		return barrel;
	}

	@GameTest
	public void legacyPlacedBarrelLoadsInventory(GameTestHelper helper) {
		BlockPos pos = helper.absolutePos(new BlockPos(0, 1, 0));
		List<ItemStack> legacyItems = new ArrayList<>();
		for (int i = 0; i < 64; i++) {
			legacyItems.add(fish(1));
		}
		Tag encoded = ItemStack.CODEC.listOf().encodeStart(NbtOps.INSTANCE, legacyItems).getOrThrow();
		CompoundTag tag = new CompoundTag();
		tag.putString("id", "bigger_fish:fish_barrel_block_entity");
		tag.put("inventory", encoded);
		BlockEntity loaded = BlockEntity.loadStatic(pos, helper.getLevel().getBlockState(pos).is(BiggerFishBlocks.FISH_BARREL)
				? helper.getLevel().getBlockState(pos)
				: BiggerFishBlocks.FISH_BARREL.defaultBlockState(), tag, helper.getLevel().registryAccess());
		if (!(loaded instanceof FishBarrelBlockEntity barrel)) {
			throw new AssertionError("Legacy barrel NBT did not create a FishBarrelBlockEntity: " + loaded);
		}
		if (totalFish(barrel) != 64) {
			throw new AssertionError("Legacy placed barrel should keep all 64 fish, found " + totalFish(barrel));
		}
		if (barrel.getItem(0).getCount() != 64) {
			throw new AssertionError("Identical legacy fish should merge into one stack of 64, found " + barrel.getItem(0));
		}
		helper.succeed();
	}

	@GameTest
	public void legacyItemBarrelMigratesToContainer(GameTestHelper helper) {
		ServerPlayer player = (ServerPlayer) helper.makeMockServerPlayer(GameType.SURVIVAL);
		ItemStack barrel = legacyBundleBarrel(4, false);
		player.setItemInHand(InteractionHand.MAIN_HAND, barrel);
		FishBarrelItemContainer container = new FishBarrelItemContainer(player, InteractionHand.MAIN_HAND, barrel);
		if (barrel.has(DataComponents.BUNDLE_CONTENTS)) {
			throw new AssertionError("Legacy bundle_contents should be removed after migration");
		}
		if (!barrel.has(DataComponents.CONTAINER)) {
			throw new AssertionError("Migrated barrel should have a container component");
		}
		if (totalFish(barrel) != 4) {
			throw new AssertionError("Migrated barrel should contain 4 fish, found " + totalFish(barrel));
		}
		if (container.getItem(0).getCount() != 4) {
			throw new AssertionError("Migrated container should show 4 fish, found " + container.getItem(0));
		}
		helper.succeed();
	}

	@GameTest
	public void legacyItemBarrelOverflowIsReturned(GameTestHelper helper) {
		ServerPlayer player = (ServerPlayer) helper.makeMockServerPlayer(GameType.SURVIVAL);
		ItemStack barrel = legacyBundleBarrel(60, true);
		player.setItemInHand(InteractionHand.MAIN_HAND, barrel);
		List<ItemStack> overflow = FishBarrelItem.migrateLegacyContents(barrel);
		int overflowCount = overflow.stream().mapToInt(ItemStack::getCount).sum();
		if (totalFish(barrel) != 54) {
			throw new AssertionError("Migrated barrel should hold 54 unique fish, found " + totalFish(barrel));
		}
		if (overflowCount != 6) {
			throw new AssertionError("Expected 6 overflow fish returned, found " + overflowCount);
		}
		helper.succeed();
	}
}
