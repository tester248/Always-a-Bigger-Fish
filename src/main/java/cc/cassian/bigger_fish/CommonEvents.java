package cc.cassian.bigger_fish;

import cc.cassian.bigger_fish.entity.GrapplingHookEntity;
import cc.cassian.bigger_fish.helpers.ModHelpers;
import cc.cassian.bigger_fish.items.FishBarrelItem;
import cc.cassian.bigger_fish.items.FishBarrelItemContainer;
import cc.cassian.bigger_fish.registry.BiggerFishItems;
import cc.cassian.bigger_fish.registry.BiggerFishTags;
//? fabric {
import net.fabricmc.fabric.api.creativetab.v1.FabricCreativeModeTabOutput;
//?} else {
/*import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.event.EventHooks;
*///?}
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.NonNullList;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.item.*;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.HitResult;

import java.util.List;

import static net.minecraft.world.level.block.Block.popResourceFromFace;

public class CommonEvents {
	//? fabric {
	public static void modifyOutput(CreativeModeTab creativeModeTab, FabricCreativeModeTabOutput tab) {
		ResourceKey<CreativeModeTab> tabKey = BuiltInRegistries.CREATIVE_MODE_TAB.getResourceKey(creativeModeTab).orElse(null);
		if (tabKey == null) {
			return;
		}
	//?} else {
	/*public static void modifyOutput(ResourceKey<CreativeModeTab> tabKey, BuildCreativeModeTabContentsEvent tab) {
	*///?}
		if (tabKey.equals(CreativeModeTabs.TOOLS_AND_UTILITIES))
			insertAfter(tab, Items.FISHING_ROD, ModHelpers.toCollection(BiggerFishItems.TOOLS));
		else if (tabKey.equals(CreativeModeTabs.FOOD_AND_DRINKS)) {
			var group = ModHelpers.toCollection(BiggerFishItems.FISH);
			group.addAll(ModHelpers.toCollection(BiggerFishItems.FOOD));
			insertAfter(tab, Items.PUFFERFISH, group);
		}
		else if (tabKey.equals(CreativeModeTabs.INGREDIENTS)) {
			insertAfter(tab, Items.BONE_MEAL, ModHelpers.toCollection(BiggerFishItems.INGREDIENTS));
		}
	}

	//? fabric {
	private static void insertAfter(FabricCreativeModeTabOutput tab, Item anchor, List<ItemStack> collection) {
		tab.insertAfter(anchor, collection);
	}
	//?}

	//? neoforge {
	/*private static void insertAfter(BuildCreativeModeTabContentsEvent tab, Item anchor, List<ItemStack> collection) {
		collection.reversed().forEach(stack -> {
			tab.insertAfter(anchor.getDefaultInstance(), stack, CreativeModeTab.TabVisibility.PARENT_AND_SEARCH_TABS);
		});
	}
	*///?}

	public static void tryInsertingIntoFishBarrel(Inventory inventory, ItemEntity itemEntity) {
		ItemStack fish = itemEntity.getItem();
		if (!fish.is(BiggerFishTags.FISH)) {
			return;
		}
		Player player = inventory.player;
		// A barrel held in the offhand takes priority, matching the mod's documentation.
		ItemStack offhand = player.getOffhandItem();
		if (offhand.is(BiggerFishTags.PICKS_UP_FISH)) {
			int moved = insertIntoBarrel(player, offhand, fish);
			if (moved > 0) {
				fish.setCount(fish.getCount() - moved);
				itemEntity.setItem(fish);
				syncInventorySlot(player, inventory, Inventory.SLOT_OFFHAND);
				return;
			}
		}
		// Otherwise fall back to the first barrel in the main inventory/hotbar.
		NonNullList<ItemStack> slots = inventory.getNonEquipmentItems();
		for (int i = 0; i < slots.size(); i++) {
			ItemStack container = slots.get(i);
			if (!container.is(BiggerFishTags.PICKS_UP_FISH)) {
				continue;
			}
			int moved = insertIntoBarrel(player, container, fish);
			if (moved > 0) {
				fish.setCount(fish.getCount() - moved);
				itemEntity.setItem(fish);
				syncInventorySlot(player, inventory, i);
				return;
			}
		}
	}

	private static int insertIntoBarrel(Player player, ItemStack barrel, ItemStack fish) {
		FishBarrelItem.giveOrDrop(player, FishBarrelItem.migrateLegacyContents(barrel));
		if (player.containerMenu instanceof ChestMenu chestMenu
				&& chestMenu.getContainer() instanceof FishBarrelItemContainer openContainer
				&& openContainer.isFor(barrel)) {
			return openContainer.insert(fish);
		}
		return FishBarrelItem.insertIntoStack(barrel, fish, player);
	}

	private static void syncInventorySlot(Player player, Inventory inventory, int slot) {
		inventory.setChanged();
		if (player instanceof ServerPlayer serverPlayer && serverPlayer.connection != null) {
			serverPlayer.connection.send(inventory.createInventoryUpdatePacket(slot));
		}
	}

	public static void giveToPlayer(Player player, InteractionHand interactionHand, Level level, BlockPos pos, Direction direction, ItemStack stack) {
		if (player != null) {
			if (interactionHand != null && player.getItemInHand(interactionHand).isEmpty()) {
				player.setItemInHand(interactionHand, stack);
			} else {
				player.addItem(stack);
			}
		} else {
			popResourceFromFace(level, pos, direction, stack);
		}
	}

    public static boolean onProjectileImpact(GrapplingHookEntity grapplingHookEntity, HitResult hitresult) {
		//? neoforge
		//return EventHooks.onProjectileImpact(grapplingHookEntity, hitresult);
		//? fabric
        return false;
    }
}
