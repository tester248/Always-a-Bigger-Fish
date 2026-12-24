package cc.cassian.bigger_fish.items;

import cc.cassian.bigger_fish.blocks.entity.FishBarrelBlockEntity;
import cc.cassian.bigger_fish.registry.BiggerFishTags;
import net.minecraft.core.NonNullList;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemContainerContents;

import java.util.List;

/**
 * A {@link Container} view over the {@code minecraft:container} component of a
 * fish barrel item stack. Used to open the barrel GUI directly from the item
 * without placing it.
 */
public class FishBarrelItemContainer implements Container {
	private final Player player;
	private final InteractionHand hand;
	private final ItemStack barrel;
	private final NonNullList<ItemStack> items = NonNullList.withSize(FishBarrelBlockEntity.SIZE, ItemStack.EMPTY);

	public FishBarrelItemContainer(Player player, InteractionHand hand, ItemStack barrel) {
		this.player = player;
		this.hand = hand;
		this.barrel = barrel;
		List<ItemStack> overflow = FishBarrelItem.migrateLegacyContents(barrel);
		FishBarrelItem.giveOrDrop(player, overflow);
		barrel.getOrDefault(DataComponents.CONTAINER, ItemContainerContents.EMPTY).copyInto(this.items);
	}

	@Override
	public int getContainerSize() {
		return FishBarrelBlockEntity.SIZE;
	}

	@Override
	public boolean isEmpty() {
		for (ItemStack stack : this.items) {
			if (!stack.isEmpty()) return false;
		}
		return true;
	}

	@Override
	public ItemStack getItem(int slot) {
		return this.items.get(slot);
	}

	@Override
	public ItemStack removeItem(int slot, int amount) {
		ItemStack result = ContainerHelper.removeItem(this.items, slot, amount);
		if (!result.isEmpty()) {
			setChanged();
		}
		return result;
	}

	@Override
	public ItemStack removeItemNoUpdate(int slot) {
		return ContainerHelper.takeItem(this.items, slot);
	}

	@Override
	public void setItem(int slot, ItemStack stack) {
		if (!stack.isEmpty() && !canPlaceItem(slot, stack)) {
			return;
		}
		this.items.set(slot, stack);
		if (stack.getCount() > getMaxStackSize()) {
			stack.setCount(getMaxStackSize());
		}
		setChanged();
	}

	public boolean isFor(ItemStack stack) {
		return this.barrel == stack;
	}

	/**
	 * Inserts fish into the live container (reflecting in an open GUI) and
	 * writes the result back to the barrel stack.
	 */
	public int insert(ItemStack fish) {
		int inserted = FishBarrelItem.insertIntoItems(this.items, fish);
		if (inserted > 0) {
			setChanged();
			if (this.player.containerMenu != null) {
				this.player.containerMenu.broadcastChanges();
			}
		}
		return inserted;
	}

	@Override
	public void setChanged() {
		if (!stillValid(this.player)) {
			return;
		}
		this.barrel.set(DataComponents.CONTAINER, ItemContainerContents.fromItems(this.items));
		Inventory inventory = this.player.getInventory();
		inventory.setChanged();
		if (this.player instanceof ServerPlayer serverPlayer && serverPlayer.connection != null) {
			int slot = this.hand == InteractionHand.MAIN_HAND ? inventory.getSelectedSlot() : Inventory.SLOT_OFFHAND;
			serverPlayer.connection.send(inventory.createInventoryUpdatePacket(slot));
		}
	}

	@Override
	public boolean stillValid(Player player) {
		return player == this.player && player.getItemInHand(this.hand) == this.barrel;
	}

	@Override
	public void clearContent() {
		for (int i = 0; i < this.items.size(); i++) {
			this.items.set(i, ItemStack.EMPTY);
		}
		setChanged();
	}

	@Override
	public boolean canPlaceItem(int slot, ItemStack stack) {
		return stack.is(BiggerFishTags.ALLOWED_IN_FISH_BARREL);
	}
}
