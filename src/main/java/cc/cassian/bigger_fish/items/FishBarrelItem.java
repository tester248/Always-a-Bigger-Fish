package cc.cassian.bigger_fish.items;

import cc.cassian.bigger_fish.blocks.entity.FishBarrelBlockEntity;
import cc.cassian.bigger_fish.registry.BiggerFishBlocks;
import cc.cassian.bigger_fish.registry.BiggerFishTags;
import net.minecraft.core.NonNullList;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;

public class FishBarrelItem extends BlockItem {
	public FishBarrelItem(Properties properties) {
		super(BiggerFishBlocks.FISH_BARREL, properties);
	}

	@Override
	public InteractionResult use(Level level, Player player, InteractionHand hand) {
		if (level instanceof ServerLevel) {
			openBarrel(player, hand);
		}
		return InteractionResult.SUCCESS;
	}

	@Override
	public InteractionResult useOn(UseOnContext context) {
		if (context.isSecondaryUseActive()) {
			return super.useOn(context);
		}
		if (context.getLevel() instanceof ServerLevel && context.getPlayer() != null) {
			openBarrel(context.getPlayer(), context.getHand());
		}
		return InteractionResult.SUCCESS;
	}

	private static void openBarrel(Player player, InteractionHand hand) {
		ItemStack barrel = player.getItemInHand(hand);
		if (!barrel.is(BiggerFishBlocks.FISH_BARREL.asItem())) {
			return;
		}
		FishBarrelItemContainer container = new FishBarrelItemContainer(player, hand, barrel);
		player.openMenu(new SimpleMenuProvider(
				(id, inventory, p) -> new ChestMenu(MenuType.GENERIC_9x6, id, inventory, container, 6),
				barrel.getHoverName()));
	}

	/**
	 * Inserts as much of the given fish stack as possible into the barrel item
	 * stack's container component. Returns the number of items inserted.
	 */
	public static int insertIntoStack(ItemStack barrel, ItemStack fish) {
		if (!barrel.is(BiggerFishBlocks.FISH_BARREL.asItem()) || !fish.is(BiggerFishTags.ALLOWED_IN_FISH_BARREL)) {
			return 0;
		}
		NonNullList<ItemStack> items = NonNullList.withSize(FishBarrelBlockEntity.SIZE, ItemStack.EMPTY);
		barrel.getOrDefault(DataComponents.CONTAINER, ItemContainerContents.EMPTY).copyInto(items);
		int inserted = insertIntoItems(items, fish);
		if (inserted > 0) {
			barrel.set(DataComponents.CONTAINER, ItemContainerContents.fromItems(items));
		}
		return inserted;
	}

	/**
	 * Inserts as much of the given fish stack as possible into an already
	 * decoded slot list. Returns the number of items inserted.
	 */
	public static int insertIntoItems(NonNullList<ItemStack> items, ItemStack fish) {
		if (fish.isEmpty() || !fish.is(BiggerFishTags.ALLOWED_IN_FISH_BARREL)) {
			return 0;
		}
		int remaining = fish.getCount();
		int inserted = 0;
		// Merge into existing matching stacks first.
		for (int i = 0; i < items.size() && remaining > 0; i++) {
			ItemStack existing = items.get(i);
			if (!existing.isEmpty() && ItemStack.isSameItemSameComponents(existing, fish)) {
				int moved = Math.min(existing.getMaxStackSize() - existing.getCount(), remaining);
				if (moved > 0) {
					existing.grow(moved);
					remaining -= moved;
					inserted += moved;
				}
			}
		}
		// Then use empty slots.
		for (int i = 0; i < items.size() && remaining > 0; i++) {
			if (items.get(i).isEmpty()) {
				int moved = Math.min(fish.getMaxStackSize(), remaining);
				items.set(i, fish.copyWithCount(moved));
				remaining -= moved;
				inserted += moved;
			}
		}
		return inserted;
	}
}
