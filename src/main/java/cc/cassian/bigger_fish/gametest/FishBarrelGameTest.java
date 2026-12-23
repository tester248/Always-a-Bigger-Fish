package cc.cassian.bigger_fish.gametest;

import cc.cassian.bigger_fish.blocks.entity.FishContainerBlockEntity;
import cc.cassian.bigger_fish.registry.BiggerFishBlocks;
import cc.cassian.bigger_fish.registry.BiggerFishItems;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.BundleContents;
import net.minecraft.world.level.block.Block;

import java.util.List;

/**
 * Regression test for cassiancc/Always-a-Bigger-Fish#19: breaking a fish
 * barrel (or trap) must keep the stored fish rather than dropping an empty
 * container. Exercises the real drop path (Block.getDrops), which is what
 * runs when the block is broken in survival.
 */
public class FishBarrelGameTest {

	@GameTest
	public void brokenBarrelKeepsFish(GameTestHelper helper) {
		BlockPos pos = new BlockPos(0, 1, 0);
		helper.setBlock(pos, BiggerFishBlocks.FISH_BARREL);

		FishContainerBlockEntity container = helper.getBlockEntity(pos, FishContainerBlockEntity.class);
		if (container == null) {
			throw new AssertionError("Fish barrel block entity not created");
		}
		ItemStack fish = BiggerFishItems.GOLDFISH.getDefaultInstance();
		container.insert(fish.copyWithCount(4));
		if (container.isEmpty()) {
			throw new AssertionError("Failed to insert fish into barrel");
		}

		List<ItemStack> drops = Block.getDrops(helper.getBlockState(pos), helper.getLevel(), pos, container);

		if (drops.size() != 1) {
			throw new AssertionError("Expected exactly one drop, got " + drops.size() + ": " + drops);
		}
		ItemStack dropped = drops.getFirst();
		if (!dropped.is(BiggerFishBlocks.FISH_BARREL.asItem())) {
			throw new AssertionError("Dropped item was not a fish barrel: " + dropped);
		}

		BundleContents contents = dropped.getOrDefault(DataComponents.BUNDLE_CONTENTS, BundleContents.EMPTY);
		int totalFish = contents.itemCopies().mapToInt(ItemStack::getCount).sum();
		if (totalFish != 4) {
			throw new AssertionError("Barrel should retain 4 fish after breaking, found " + totalFish);
		}

		helper.succeed();
	}
}
