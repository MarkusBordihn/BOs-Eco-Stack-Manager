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

import de.markusbordihn.ecostackmanager.accessor.ItemEntityAccessor;
import de.markusbordihn.ecostackmanager.config.ItemEntityConfig;
import de.markusbordihn.ecostackmanager.config.ResourcePattern;
import de.markusbordihn.ecostackmanager.entity.DeathDropProtection;
import java.util.List;
import java.util.Map;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;

public final class ItemMergeTests {

  private ItemMergeTests() {}

  public static void testDropsOfSameTypeMergeIntoOneEntity(GameTestHelper helper) {
    for (int i = 0; i < 10; i++) {
      helper.spawnItem(Items.COBBLESTONE, 1.5f, 2.0f, 1.5f);
    }

    List<ItemEntity> itemEntities = GameTestHelpers.getLivingEntities(helper, ItemEntity.class);
    GameTestHelpers.assertEquals(
        helper, "Ten drops should end up in one item entity", 1, itemEntities.size());
    GameTestHelpers.assertEquals(
        helper,
        "The merged item entity should hold all ten items",
        10,
        itemEntities.get(0).getItem().getCount());
    helper.succeed();
  }

  public static void testMergedDropIsNotLeftInTheTickList(GameTestHelper helper) {
    ItemEntity firstDrop = GameTestHelpers.spawnItemStack(helper, new ItemStack(Items.GRAVEL, 1));
    ItemEntity secondDrop = GameTestHelpers.spawnItemStack(helper, new ItemStack(Items.GRAVEL, 1));
    ItemEntity mergedDrop = firstDrop.isRemoved() ? firstDrop : secondDrop;

    GameTestHelpers.assertTrue(
        helper, "One drop should be merged into the other", mergedDrop.isRemoved());
    GameTestHelpers.assertFalse(
        helper,
        "The merged drop should not stay in the entity tick list",
        GameTestHelpers.isInEntityTickList(helper, mergedDrop));
    GameTestHelpers.killEntities(helper, List.of(firstDrop, secondDrop));
    helper.succeed();
  }

  public static void testDropsOfDifferentTypesStaySeparate(GameTestHelper helper) {
    helper.spawnItem(Items.COBBLESTONE, 1.5f, 2.0f, 1.5f);
    helper.spawnItem(Items.DIRT, 1.5f, 2.0f, 1.5f);

    GameTestHelpers.assertEquals(
        helper,
        "Different item types should not merge",
        2,
        GameTestHelpers.getLivingEntities(helper, ItemEntity.class).size());
    helper.succeed();
  }

  public static void testMergeAboveStackLimitKeepsAllItems(GameTestHelper helper) {
    GameTestHelpers.spawnItemStack(helper, new ItemStack(Items.COBBLESTONE, 60));
    GameTestHelpers.spawnItemStack(helper, new ItemStack(Items.COBBLESTONE, 10));

    int totalCount =
        GameTestHelpers.getLivingEntities(helper, ItemEntity.class).stream()
            .mapToInt(itemEntity -> itemEntity.getItem().getCount())
            .sum();
    GameTestHelpers.assertEquals(
        helper, "No item may be lost when the merged stack would exceed 64", 70, totalCount);
    helper.succeed();
  }

  public static void testMergedStackTakesYoungerAge(GameTestHelper helper) {
    ItemEntity olderItemEntity =
        GameTestHelpers.createItemEntity(helper, new ItemStack(Items.COBBLESTONE, 1));
    ((ItemEntityAccessor) olderItemEntity).setAge(5000);
    helper.getLevel().addFreshEntity(olderItemEntity);
    GameTestHelpers.spawnItemStack(helper, new ItemStack(Items.COBBLESTONE, 1));

    GameTestHelpers.assertEquals(
        helper,
        "The merged stack should take the age of the fresh drop",
        0,
        olderItemEntity.getAge());
    helper.succeed();
  }

  public static void testItemTagDenyListKeepsDropsSeparate(GameTestHelper helper) {
    List<ResourcePattern> originalDenyList = ItemEntityConfig.denyList;
    try {
      ItemEntityConfig.denyList = ResourcePattern.parseAll(List.of("#minecraft:logs"));
      GameTestHelpers.spawnItemStack(helper, new ItemStack(Items.OAK_LOG, 1));
      GameTestHelpers.spawnItemStack(helper, new ItemStack(Items.OAK_LOG, 1));

      GameTestHelpers.assertEquals(
          helper,
          "Items in a denied item tag should not merge",
          2,
          GameTestHelpers.getLivingEntities(helper, ItemEntity.class).size());
      helper.succeed();
    } finally {
      ItemEntityConfig.denyList = originalDenyList;
    }
  }

  public static void testDeathDropsStaySeparate(GameTestHelper helper) {
    GameTestHelpers.spawnItemStack(helper, new ItemStack(Items.COBBLESTONE, 1));
    ItemEntity deathDrop =
        GameTestHelpers.createItemEntity(helper, new ItemStack(Items.COBBLESTONE, 1));
    DeathDropProtection.markDeathDrop(deathDrop);
    helper.getLevel().addFreshEntity(deathDrop);

    GameTestHelpers.assertEquals(
        helper,
        "A death drop should not merge with other drops",
        2,
        GameTestHelpers.getLivingEntities(helper, ItemEntity.class).size());
    helper.succeed();
  }

  public static void testDespawnTimeIsAppliedToNewDrops(GameTestHelper helper) {
    Map<ResourcePattern, Integer> originalDespawnSeconds = ItemEntityConfig.despawnSeconds;
    try {
      ItemEntityConfig.despawnSeconds =
          Map.of(ResourcePattern.parse("minecraft:gravel").orElseThrow(), 60);
      ItemEntity itemEntity =
          GameTestHelpers.createItemEntity(helper, new ItemStack(Items.GRAVEL, 1));
      helper.getLevel().addFreshEntity(itemEntity);

      GameTestHelpers.assertEquals(
          helper,
          "A drop with 60 seconds despawn time should start with the matching age",
          (ItemEntityConfig.VANILLA_DESPAWN_SECONDS - 60) * 20,
          itemEntity.getAge());
      helper.succeed();
    } finally {
      ItemEntityConfig.despawnSeconds = originalDespawnSeconds;
    }
  }

  public static void testMovePositionToLastDropMovesStackOnlyWhenEnabled(GameTestHelper helper) {
    ItemEntity mergedItemEntity =
        GameTestHelpers.spawnItemStack(helper, new ItemStack(Items.BRICK, 1));
    Vec3 originalPosition = mergedItemEntity.position();
    spawnItemAt(helper, new ItemStack(Items.BRICK, 1), new Vec3(2.5, 2.0, 0.5));
    GameTestHelpers.assertEquals(
        helper,
        "A merged stack should stay in place by default",
        originalPosition,
        mergedItemEntity.position());

    boolean originalMovePositionToLastDrop = ItemEntityConfig.movePositionToLastDrop;
    Vec3 lastDropPosition;
    try {
      ItemEntityConfig.movePositionToLastDrop = true;
      lastDropPosition =
          spawnItemAt(helper, new ItemStack(Items.BRICK, 1), new Vec3(0.5, 1.2, 2.5));
    } finally {
      ItemEntityConfig.movePositionToLastDrop = originalMovePositionToLastDrop;
    }

    List<ItemEntity> itemEntities = GameTestHelpers.getLivingEntities(helper, ItemEntity.class);
    GameTestHelpers.assertEquals(
        helper, "All drops should merge into one stack", 1, itemEntities.size());
    GameTestHelpers.assertEquals(
        helper, "No item may be lost while moving", 3, mergedItemEntity.getItem().getCount());
    GameTestHelpers.assertTrue(
        helper,
        "An enabled move_position_to_last_drop should move the stack toward the last drop",
        GameTestHelpers.isNear(
            new Vec3(
                lastDropPosition.x,
                originalPosition.y + (lastDropPosition.y - originalPosition.y) / 4,
                lastDropPosition.z),
            mergedItemEntity.position()));
    GameTestHelpers.killEntities(helper, itemEntities);
    helper.succeed();
  }

  private static Vec3 spawnItemAt(GameTestHelper helper, ItemStack itemStack, Vec3 position) {
    ItemEntity itemEntity = GameTestHelpers.createItemEntity(helper, itemStack);
    Vec3 absolutePosition = helper.absoluteVec(position);
    itemEntity.setPos(absolutePosition);
    helper.getLevel().addFreshEntity(itemEntity);
    return absolutePosition;
  }
}
