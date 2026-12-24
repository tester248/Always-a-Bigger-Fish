package cc.cassian.bigger_fish.gametest;

import cc.cassian.bigger_fish.CommonEvents;
import cc.cassian.bigger_fish.blocks.entity.FishBarrelBlockEntity;
import cc.cassian.bigger_fish.items.FishBarrelItemContainer;
import cc.cassian.bigger_fish.registry.BiggerFishBlocks;
import cc.cassian.bigger_fish.registry.BiggerFishItems;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;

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

		List<ItemStack> drops = Block.getDrops(helper.getBlockState(pos), helper.getLevel(), pos, barrel);
		if (drops.size() != 1) {
			throw new AssertionError("Expected exactly one drop, got " + drops.size() + ": " + drops);
		}
		ItemStack dropped = drops.getFirst();
		if (!dropped.is(BiggerFishBlocks.FISH_BARREL.asItem())) {
			throw new AssertionError("Dropped item was not a fish barrel: " + dropped);
		}
		int count = totalFish(dropped);
		if (count != 4) {
			throw new AssertionError("Barrel should retain 4 fish after breaking, found " + count);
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
		if (!container.stillValid(player)) {
			throw new AssertionError("Item barrel container should be valid while held");
		}
		container.setItem(1, fish(3));
		if (totalFish(barrelItem) != 5) {
			throw new AssertionError("Item barrel should contain 5 fish after editing, found " + totalFish(barrelItem));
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
}
