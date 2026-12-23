/*
 * Copyright 2026 Markus Bordihn
 *
 * Permission is hereby granted, free of charge, to any person obtaining a copy of this software and
 * associated documentation files (the "Software"), to deal in the Software without restriction,
 * including without limitation the rights to use, copy, modify, merge, publish, distribute,
 * sublicense, and/or sell copies of the Software, and to permit persons to whom the Software is
 * furnished to do so, subject to the following conditions:
 *
 * The above copyright notice and this permission notice shall be included in all copies or
 * substantial portions of the Software.
 *
 * THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR IMPLIED, INCLUDING BUT
 * NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY, FITNESS FOR A PARTICULAR PURPOSE AND
 * NONINFRINGEMENT. IN NO EVENT SHALL THE AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM,
 * DAMAGES OR OTHER LIABILITY, WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM,
 * OUT OF OR IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE SOFTWARE.
 */

package de.markusbordihn.ecostackmanager.gametest;

import de.markusbordihn.ecostackmanager.config.ItemEntityConfig;
import de.markusbordihn.ecostackmanager.entity.ItemEntityManager;
import de.markusbordihn.ecostackmanager.entity.OversizedStackManager;
import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

public final class RestingItemTests {

  private static final BlockPos FIRST_ITEM_BLOCK = new BlockPos(0, 2, 1);
  private static final BlockPos WALL_BLOCK = new BlockPos(1, 2, 1);
  private static final BlockPos SECOND_ITEM_BLOCK = new BlockPos(2, 2, 1);
  private static final int TICKS_PER_SECOND = 20;

  private RestingItemTests() {}

  public static void testRestingDropsMerge(GameTestHelper helper) {
    List<ItemEntity> restingDrops = spawnRestingDrops(helper, Items.EGG, 2, 1);
    ItemEntityManager.mergeRestingItems();

    GameTestHelpers.assertFalse(
        helper, "The larger resting drop should stay", restingDrops.get(0).isRemoved());
    GameTestHelpers.assertTrue(
        helper, "The smaller resting drop should be merged", restingDrops.get(1).isRemoved());
    GameTestHelpers.assertEquals(
        helper,
        "The merged drop should hold every item",
        3,
        restingDrops.get(0).getItem().getCount());
    GameTestHelpers.killEntities(helper, restingDrops);
    helper.succeed();
  }

  public static void testRestingDropsMergeBeforeTheLimitRemovesAny(GameTestHelper helper) {
    int originalWorldLimit = ItemEntityConfig.maxNumberOfItemsPerWorld;
    int originalTypeLimit = ItemEntityConfig.maxNumberOfItemsPerType;
    int originalMinimumRemovalAge = ItemEntityConfig.minimumRemovalAgeSeconds;
    List<ItemEntity> restingDrops;
    try {
      ItemEntityConfig.maxNumberOfItemsPerWorld = 0;
      ItemEntityConfig.maxNumberOfItemsPerType = 1;
      ItemEntityConfig.minimumRemovalAgeSeconds = 0;
      restingDrops = spawnRestingDrops(helper, Items.WHEAT_SEEDS, 5, 5, 5, 5);
      ItemEntityManager.enforceItemLimits();
    } finally {
      ItemEntityConfig.maxNumberOfItemsPerWorld = originalWorldLimit;
      ItemEntityConfig.maxNumberOfItemsPerType = originalTypeLimit;
      ItemEntityConfig.minimumRemovalAgeSeconds = originalMinimumRemovalAge;
    }

    List<ItemEntity> remainingDrops = restingDrops.stream().filter(ItemEntity::isAlive).toList();
    GameTestHelpers.assertEquals(
        helper, "Resting drops should merge down to the limit", 1, remainingDrops.size());
    GameTestHelpers.assertEquals(
        helper,
        "No item may be lost when merging is enough to meet the limit",
        20,
        GameTestHelpers.countItems(remainingDrops));
    GameTestHelpers.killEntities(helper, remainingDrops);
    helper.succeed();
  }

  public static void testRestingDropsInUseNeverMerge(GameTestHelper helper) {
    assertBlockPreventsMerge(helper, WALL_BLOCK, Blocks.GLASS);
    assertBlockPreventsMerge(helper, FIRST_ITEM_BLOCK.below(), Blocks.HOPPER);
    assertBlockPreventsMerge(helper, FIRST_ITEM_BLOCK, Blocks.STONE_PRESSURE_PLATE);
    assertBlockPreventsMerge(helper, FIRST_ITEM_BLOCK, Blocks.TRIPWIRE);
    assertBlockPreventsMerge(helper, FIRST_ITEM_BLOCK, Blocks.WATER);

    List<ItemEntity> differentHeights = spawnRestingDrops(helper, Items.SNOWBALL, 1, 1);
    differentHeights.get(1).setPos(differentHeights.get(1).position().add(0.0, 0.5, 0.0));
    assertNotMerged(helper, "on different heights", differentHeights);

    List<ItemEntity> movingDrops = spawnRestingDrops(helper, Items.SNOWBALL, 1, 1);
    movingDrops.get(1).setDeltaMovement(0.2, 0.0, 0.0);
    assertNotMerged(helper, "that still move", movingDrops);

    List<ItemEntity> namedDrops = spawnRestingDrops(helper, Items.SNOWBALL, 1, 1);
    namedDrops.get(1).setCustomName(Component.literal("Named"));
    assertNotMerged(helper, "with a name", namedDrops);

    List<ItemEntity> displayDrops = spawnRestingDrops(helper, Items.SNOWBALL, 1, 1);
    displayDrops.get(1).setNeverPickUp();
    assertNotMerged(helper, "that can never be picked up", displayDrops);

    List<ItemEntity> reservedDrops = spawnRestingDrops(helper, Items.SNOWBALL, 1, 1);
    reservedDrops.get(1).setTarget(reservedDrops.get(1).getUUID());
    assertNotMerged(helper, "reserved for one player", reservedDrops);
    helper.succeed();
  }

  public static void testRestingDropsRespectTheStackLimits(GameTestHelper helper) {
    int originalMaxStackSize = ItemEntityConfig.maxStackSize;
    boolean originalOversizedStacks = ItemEntityConfig.oversizedStacks;
    List<ItemEntity> limitedDrops;
    List<Integer> limitedCounts;
    List<ItemEntity> oversizedDrops;
    try {
      ItemEntityConfig.maxStackSize = 16;
      limitedDrops = spawnRestingDrops(helper, Items.BEETROOT_SEEDS, 10, 10);
      ItemEntityManager.mergeRestingItems();
      limitedCounts =
          limitedDrops.stream().map(itemEntity -> itemEntity.getItem().getCount()).toList();
      GameTestHelpers.killEntities(helper, limitedDrops);
      ItemEntityConfig.maxStackSize = originalMaxStackSize;

      ItemEntityConfig.oversizedStacks = true;
      oversizedDrops = spawnRestingDrops(helper, Items.MELON_SEEDS, 64, 64);
      ItemEntityManager.mergeRestingItems();
    } finally {
      ItemEntityConfig.maxStackSize = originalMaxStackSize;
      ItemEntityConfig.oversizedStacks = originalOversizedStacks;
    }

    GameTestHelpers.assertEquals(
        helper,
        "Resting drops that would exceed max_stack_size should stay as they are",
        List.of(10, 10),
        limitedCounts);
    List<ItemEntity> piles = oversizedDrops.stream().filter(ItemEntity::isAlive).toList();
    GameTestHelpers.assertEquals(
        helper, "Full resting stacks should form one pile", 1, piles.size());
    GameTestHelpers.assertEquals(
        helper, "The pile should hold every item", 128, GameTestHelpers.countItems(piles));
    piles.forEach(OversizedStackManager::clearReserve);
    GameTestHelpers.killEntities(helper, piles);
    helper.succeed();
  }

  public static void testRestingMergeIntervalOfZeroTurnsThePassOff(GameTestHelper helper) {
    int originalInterval = ItemEntityConfig.restingMergeIntervalSeconds;
    List<ItemEntity> restingDrops = spawnRestingDrops(helper, Items.PUMPKIN_SEEDS, 1, 1);
    try {
      ItemEntityConfig.restingMergeIntervalSeconds = 0;
      runServerTicks(originalInterval * TICKS_PER_SECOND * 2);
      GameTestHelpers.assertEquals(
          helper,
          "An interval of 0 should never merge resting drops",
          2,
          (int) restingDrops.stream().filter(ItemEntity::isAlive).count());

      ItemEntityConfig.restingMergeIntervalSeconds = 1;
      runServerTicks(TICKS_PER_SECOND);
    } finally {
      ItemEntityConfig.restingMergeIntervalSeconds = originalInterval;
    }

    GameTestHelpers.assertEquals(
        helper,
        "Resting drops should merge once the interval has passed",
        1,
        (int) restingDrops.stream().filter(ItemEntity::isAlive).count());
    GameTestHelpers.killEntities(helper, restingDrops);

    int ticksBefore = readTicksSinceLimitCheck();
    helper.runAfterDelay(
        5,
        () -> {
          GameTestHelpers.assertTrue(
              helper,
              "The server tick event of the loader should drive the limits and the merge pass",
              readTicksSinceLimitCheck() != ticksBefore);
          helper.succeed();
        });
  }

  private static int readTicksSinceLimitCheck() {
    try {
      Field tickCounter = ItemEntityManager.class.getDeclaredField("ticksSinceLimitCheck");
      tickCounter.setAccessible(true);
      return tickCounter.getInt(null);
    } catch (ReflectiveOperationException e) {
      throw new IllegalStateException("Unable to read the limit check counter", e);
    }
  }

  public static void testNewDropsDoNotMergeThroughWalls(GameTestHelper helper) {
    helper.setBlock(WALL_BLOCK, Blocks.GLASS);
    ItemEntity dropBehindWall = spawnDropAt(helper, Items.COCOA_BEANS, FIRST_ITEM_BLOCK);
    ItemEntity dropInFrontOfWall = spawnDropAt(helper, Items.COCOA_BEANS, SECOND_ITEM_BLOCK);
    helper.setBlock(WALL_BLOCK, Blocks.AIR);
    GameTestHelpers.assertTrue(
        helper,
        "Drops on both sides of a wall should stay separate",
        dropBehindWall.isAlive() && dropInFrontOfWall.isAlive());

    dropInFrontOfWall.discard();
    ItemEntity dropWithoutWall = spawnDropAt(helper, Items.COCOA_BEANS, SECOND_ITEM_BLOCK);
    GameTestHelpers.assertTrue(
        helper, "Drops without a wall between them should merge", dropWithoutWall.isRemoved());

    helper.setBlock(SECOND_ITEM_BLOCK, Blocks.MELON);
    ItemEntity dropInsideBrokenBlock = spawnDropAt(helper, Items.COCOA_BEANS, SECOND_ITEM_BLOCK);
    helper.setBlock(WALL_BLOCK, Blocks.GLASS);
    ItemEntity dropInsideBlockBehindWall =
        spawnDropAt(helper, Items.COCOA_BEANS, SECOND_ITEM_BLOCK);
    helper.setBlock(WALL_BLOCK, Blocks.AIR);
    helper.setBlock(SECOND_ITEM_BLOCK, Blocks.AIR);
    GameTestHelpers.assertTrue(
        helper,
        "A drop inside the block it comes from should merge",
        dropInsideBrokenBlock.isRemoved());
    GameTestHelpers.assertTrue(
        helper,
        "A drop inside its block should not merge through a wall next to it",
        dropInsideBlockBehindWall.isAlive());
    dropInsideBlockBehindWall.discard();
    GameTestHelpers.killEntities(helper, List.of(dropBehindWall));
    helper.succeed();
  }

  private static void assertBlockPreventsMerge(
      GameTestHelper helper, BlockPos blockPosition, Block block) {
    List<ItemEntity> restingDrops = spawnRestingDrops(helper, Items.SNOWBALL, 1, 1);
    helper.setBlock(blockPosition, block);
    try {
      assertNotMerged(helper, "next to " + block.getDescriptionId(), restingDrops);
    } finally {
      helper.setBlock(blockPosition, Blocks.AIR);
    }
  }

  private static void assertNotMerged(
      GameTestHelper helper, String reason, List<ItemEntity> restingDrops) {
    ItemEntityManager.mergeRestingItems();
    GameTestHelpers.assertTrue(
        helper,
        "Resting drops " + reason + " should never merge",
        restingDrops.stream().allMatch(ItemEntity::isAlive));
    restingDrops.forEach(ItemEntity::discard);
  }

  private static void runServerTicks(int ticks) {
    for (int tick = 0; tick < ticks; tick++) {
      ItemEntityManager.handleServerTick();
    }
  }

  private static List<ItemEntity> spawnRestingDrops(
      GameTestHelper helper, Item item, int... stackCounts) {
    int originalCollectRadius = ItemEntityConfig.collectRadius;
    List<ItemEntity> restingDrops = new ArrayList<>();
    try {
      ItemEntityConfig.collectRadius = 0;
      for (int index = 0; index < stackCounts.length; index++) {
        BlockPos itemBlock = index % 2 == 0 ? FIRST_ITEM_BLOCK : SECOND_ITEM_BLOCK;
        ItemEntity restingDrop =
            spawnAt(
                helper,
                new ItemStack(item, stackCounts[index]),
                Vec3.atBottomCenterOf(itemBlock).add(0.0, 0.0, index * 0.1));
        restingDrop.setOnGround(true);
        restingDrops.add(restingDrop);
      }
    } finally {
      ItemEntityConfig.collectRadius = originalCollectRadius;
    }
    return restingDrops;
  }

  private static ItemEntity spawnDropAt(GameTestHelper helper, Item item, BlockPos itemBlock) {
    return spawnAt(helper, new ItemStack(item), Vec3.atBottomCenterOf(itemBlock));
  }

  private static ItemEntity spawnAt(
      GameTestHelper helper, ItemStack itemStack, Vec3 relativePosition) {
    ItemEntity itemEntity = GameTestHelpers.createItemEntity(helper, itemStack);
    itemEntity.setPos(helper.absoluteVec(relativePosition));
    helper.getLevel().addFreshEntity(itemEntity);
    return itemEntity;
  }
}
