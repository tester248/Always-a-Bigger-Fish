package cc.cassian.bigger_fish.inventory;

import net.minecraft.world.Container;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

/**
 * Six-row container menu for the fish barrel.
 * <p>
 * Vanilla's {@link Slot#mayPlace(ItemStack)} returns {@code true} for the generic
 * slots created by {@link ChestMenu}, so the container's
 * {@link Container#canPlaceItem(int, ItemStack)} is never consulted for player
 * clicks. Replace those slots with ones that do consult it, enforcing the
 * fish-only restriction on the server while keeping the vanilla 6-row chest
 * screen on the client.
 */
public class FishBarrelMenu extends ChestMenu {
	public static final int ROWS = 6;
	public static final int CONTAINER_SIZE = ROWS * 9;

	public FishBarrelMenu(int containerId, Inventory playerInventory, Container container) {
		super(MenuType.GENERIC_9x6, containerId, playerInventory, container, ROWS);
		for (int i = 0; i < CONTAINER_SIZE; i++) {
			Slot vanillaSlot = this.slots.get(i);
			Slot slot = new Slot(container, i, vanillaSlot.x, vanillaSlot.y) {
				@Override
				public boolean mayPlace(ItemStack stack) {
					return container.canPlaceItem(this.getContainerSlot(), stack);
				}
			};
			slot.index = i;
			this.slots.set(i, slot);
		}
	}
}
