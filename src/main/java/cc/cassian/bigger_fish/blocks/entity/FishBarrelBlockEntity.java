package cc.cassian.bigger_fish.blocks.entity;

import cc.cassian.bigger_fish.blocks.FishBarrelBlock;
import cc.cassian.bigger_fish.inventory.FishBarrelMenu;
import cc.cassian.bigger_fish.items.FishBarrelItem;
import cc.cassian.bigger_fish.registry.BiggerFishBlockEntityTypes;
import cc.cassian.bigger_fish.registry.BiggerFishTags;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.Direction;
import net.minecraft.core.NonNullList;
import net.minecraft.core.component.DataComponentGetter;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Container;
import net.minecraft.world.Containers;
import net.minecraft.world.entity.ContainerUser;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.BundleContents;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BaseContainerBlockEntity;
import net.minecraft.world.level.block.entity.ContainerOpenersCounter;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

import java.util.ArrayList;
import java.util.List;

public class FishBarrelBlockEntity extends BaseContainerBlockEntity {

	public static final int SIZE = 54;

	private NonNullList<ItemStack> items = NonNullList.withSize(SIZE, ItemStack.EMPTY);
	private final List<ItemStack> overflowItems = new ArrayList<>();
	private final ContainerOpenersCounter openersCounter = new ContainerOpenersCounter() {
		@Override
		protected void onOpen(Level level, BlockPos pos, BlockState state) {
			FishBarrelBlockEntity.this.playSound(state, SoundEvents.BARREL_OPEN);
			FishBarrelBlockEntity.this.updateBlockState(state, true);
		}

		@Override
		protected void onClose(Level level, BlockPos pos, BlockState state) {
			FishBarrelBlockEntity.this.playSound(state, SoundEvents.BARREL_CLOSE);
			FishBarrelBlockEntity.this.updateBlockState(state, false);
		}

		@Override
		protected void openerCountChanged(Level level, BlockPos pos, BlockState state, int count, int openCount) {
		}

		@Override
		public boolean isOwnContainer(Player player) {
			if (player.containerMenu instanceof ChestMenu chestMenu) {
				Container container = chestMenu.getContainer();
				return container == FishBarrelBlockEntity.this;
			}
			return false;
		}
	};

	public FishBarrelBlockEntity(BlockPos pos, BlockState state) {
		super(BiggerFishBlockEntityTypes.FISH_BARREL_BLOCK_ENTITY, pos, state);
	}

	@Override
	public ClientboundBlockEntityDataPacket getUpdatePacket() {
		return ClientboundBlockEntityDataPacket.create(this);
	}

	@Override
	public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
		return saveWithoutMetadata(registries);
	}

	@Override
	protected void loadAdditional(ValueInput tag) {
		super.loadAdditional(tag);
		this.items = NonNullList.withSize(SIZE, ItemStack.EMPTY);
		this.overflowItems.clear();
		// Old versions stored one item per entry; merge identical stacks and
		// spill any excess rather than silently losing fish.
		tag.read("inventory", ItemStack.CODEC.listOf()).ifPresent(list -> {
			for (ItemStack stack : list) {
				if (stack.isEmpty()) {
					continue;
				}
				int moved = FishBarrelItem.insertIntoItems(this.items, stack);
				if (moved < stack.getCount()) {
					this.overflowItems.add(stack.copyWithCount(stack.getCount() - moved));
				}
			}
		});
		spillOverflow();
	}

	@Override
	protected void saveAdditional(ValueOutput tag) {
		super.saveAdditional(tag);
		List<ItemStack> stored = this.items.stream().filter(stack -> !stack.isEmpty()).toList();
		tag.store("inventory", ItemStack.CODEC.listOf(), stored);
	}

	@Override
	protected void applyImplicitComponents(DataComponentGetter components) {
		super.applyImplicitComponents(components);
		if (components.get(DataComponents.CONTAINER) == null) {
			BundleContents bundleContents = components.get(DataComponents.BUNDLE_CONTENTS);
			if (bundleContents != null) {
				bundleContents.itemCopies().forEach(stack -> {
					if (stack.isEmpty()) {
						return;
					}
					int moved = FishBarrelItem.insertIntoItems(this.items, stack);
					if (moved < stack.getCount()) {
						this.overflowItems.add(stack.copyWithCount(stack.getCount() - moved));
					}
				});
				spillOverflow();
			}
		}
	}

	@Override
	public void setLevel(Level level) {
		super.setLevel(level);
		spillOverflow();
	}

	private void spillOverflow() {
		if (this.level instanceof ServerLevel serverLevel && !this.overflowItems.isEmpty()) {
			for (ItemStack stack : this.overflowItems) {
				Containers.dropItemStack(serverLevel, this.worldPosition.getX() + 0.5, this.worldPosition.getY() + 0.5, this.worldPosition.getZ() + 0.5, stack);
			}
			this.overflowItems.clear();
		}
	}

	@Override
	protected Component getDefaultName() {
		return Component.translatable("container.bigger_fish.fish_barrel");
	}

	@Override
	public int getContainerSize() {
		return SIZE;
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
	public void preRemoveSideEffects(BlockPos pos, BlockState state) {
		// Contents are carried on the dropped barrel item (shulker-style), so do
		// not let the default BlockEntity behaviour spill them on removal.
	}

	@Override
	public void setItem(int slot, ItemStack stack) {
		// Guard against anything that bypasses the menu slot's mayPlace check.
		if (!stack.isEmpty() && !canPlaceItem(slot, stack)) {
			return;
		}
		super.setItem(slot, stack);
	}

	@Override
	public boolean canPlaceItem(int slot, ItemStack stack) {
		return stack.is(BiggerFishTags.ALLOWED_IN_FISH_BARREL);
	}

	@Override
	protected AbstractContainerMenu createMenu(int containerId, Inventory inventory) {
		return new FishBarrelMenu(containerId, inventory, this);
	}

	@Override
	public void startOpen(ContainerUser user) {
		if (!this.remove && !user.getLivingEntity().isSpectator()) {
			this.openersCounter.incrementOpeners(user.getLivingEntity(), this.getLevel(), this.getBlockPos(), this.getBlockState(), user.getContainerInteractionRange());
		}
	}

	@Override
	public void stopOpen(ContainerUser user) {
		if (!this.remove && !user.getLivingEntity().isSpectator()) {
			this.openersCounter.decrementOpeners(user.getLivingEntity(), this.getLevel(), this.getBlockPos(), this.getBlockState());
		}
	}

	@Override
	public List<ContainerUser> getEntitiesWithContainerOpen() {
		return this.openersCounter.getEntitiesWithContainerOpen(this.getLevel(), this.getBlockPos());
	}

	public void recheckOpen() {
		if (!this.remove) {
			this.openersCounter.recheckOpeners(this.getLevel(), this.getBlockPos(), this.getBlockState());
		}
	}

	private void updateBlockState(BlockState state, boolean open) {
		if (this.level != null) {
			this.level.setBlockAndUpdate(this.worldPosition, state.setValue(FishBarrelBlock.OPEN, open));
		}
	}

	private void playSound(BlockState state, SoundEvent soundEvent) {
		if (this.level == null) return;
		Direction direction = state.getValue(FishBarrelBlock.FACING);
		double x = this.worldPosition.getX() + 0.5D + direction.getStepX() / 2.0D;
		double y = this.worldPosition.getY() + 0.5D + direction.getStepY() / 2.0D;
		double z = this.worldPosition.getZ() + 0.5D + direction.getStepZ() / 2.0D;
		this.level.playSound(null, x, y, z, soundEvent, SoundSource.BLOCKS, 0.5F, this.level.getRandom().nextFloat() * 0.1F + 0.9F);
	}
}
