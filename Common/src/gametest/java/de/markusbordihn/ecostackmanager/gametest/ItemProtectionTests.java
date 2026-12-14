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
import de.markusbordihn.ecostackmanager.config.ResourcePattern;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

public final class ItemProtectionTests {

  private ItemProtectionTests() {}

  public static void testDropsWithDifferentDataStaySeparate(GameTestHelper helper) {
    GameTestHelpers.spawnItemStack(
        helper, GameTestHelpers.withTestData(new ItemStack(Items.PAPER, 1), 1));
    GameTestHelpers.spawnItemStack(
        helper, GameTestHelpers.withTestData(new ItemStack(Items.PAPER, 1), 2));
    GameTestHelpers.spawnItemStack(helper, new ItemStack(Items.PAPER, 1));

    List<ItemEntity> itemEntities = GameTestHelpers.getLivingEntities(helper, ItemEntity.class);
    GameTestHelpers.assertEquals(
        helper, "Drops with different data should not merge", 3, itemEntities.size());
    GameTestHelpers.assertTrue(
        helper, "The first drop should keep its data", hasDropWithTestData(itemEntities, 1));
    GameTestHelpers.assertTrue(
        helper, "The second drop should keep its data", hasDropWithTestData(itemEntities, 2));
    GameTestHelpers.killEntities(helper, itemEntities);
    helper.succeed();
  }

  public static void testDropsWithSameDataMergeAndKeepData(GameTestHelper helper) {
    GameTestHelpers.spawnItemStack(
        helper, GameTestHelpers.withTestData(new ItemStack(Items.BOOK, 1), 3));
    GameTestHelpers.spawnItemStack(
        helper, GameTestHelpers.withTestData(new ItemStack(Items.BOOK, 1), 3));

    List<ItemEntity> itemEntities = GameTestHelpers.getLivingEntities(helper, ItemEntity.class);
    GameTestHelpers.assertEquals(
        helper, "Drops with the same data should merge", 1, itemEntities.size());
    GameTestHelpers.assertEquals(
        helper,
        "The merged drop should hold both items",
        2,
        itemEntities.get(0).getItem().getCount());
    GameTestHelpers.assertTrue(
        helper, "The merged drop should keep its data", hasDropWithTestData(itemEntities, 3));
    GameTestHelpers.killEntities(helper, itemEntities);
    helper.succeed();
  }

  public static void testTypeLimitRemovesPlainItemsBeforeItemsWithData(GameTestHelper helper) {
    List<ItemEntity> saddles =
        spawnWithTypeLimitOnly(
            helper,
            2,
            List.of(
                GameTestHelpers.withTestData(new ItemStack(Items.SADDLE), 1),
                new ItemStack(Items.SADDLE),
                new ItemStack(Items.SADDLE),
                new ItemStack(Items.SADDLE)));

    GameTestHelpers.assertTrue(
        helper, "The saddle with data should survive the type limit", saddles.get(0).isAlive());
    GameTestHelpers.assertFalse(
        helper, "The oldest plain saddle should be removed first", saddles.get(1).isAlive());
    GameTestHelpers.assertFalse(
        helper, "The next plain saddle should be removed second", saddles.get(2).isAlive());
    GameTestHelpers.assertTrue(
        helper, "The newest saddle should survive the type limit", saddles.get(3).isAlive());
    GameTestHelpers.killEntities(helper, saddles);
    helper.succeed();
  }

  public static void testNewDropRemovedByTypeLimitIsNotAddedToTheWorld(GameTestHelper helper) {
    List<ItemEntity> horseArmors =
        spawnWithTypeLimitOnly(
            helper,
            1,
            List.of(
                GameTestHelpers.withTestData(new ItemStack(Items.IRON_HORSE_ARMOR), 1),
                new ItemStack(Items.IRON_HORSE_ARMOR)));

    GameTestHelpers.assertTrue(
        helper,
        "The new plain horse armor should be removed by the type limit",
        horseArmors.get(1).isRemoved());
    GameTestHelpers.assertFalse(
        helper,
        "The removed horse armor should not be added to the entity tick list",
        GameTestHelpers.isInEntityTickList(helper, horseArmors.get(1)));
    GameTestHelpers.killEntities(helper, horseArmors);
    helper.succeed();
  }

  public static void testRestoredDropIsLimitedLikeANewDrop(GameTestHelper helper) {
    int originalWorldLimit = ItemEntityConfig.maxNumberOfItemsPerWorld;
    int originalTypeLimit = ItemEntityConfig.maxNumberOfItemsPerType;
    ItemEntity restoredHorseArmor;
    List<ItemEntity> horseArmors;
    try {
      ItemEntityConfig.maxNumberOfItemsPerWorld = 0;
      ItemEntityConfig.maxNumberOfItemsPerType = 1;
      horseArmors =
          List.of(
              GameTestHelpers.spawnItemStack(
                  helper,
                  GameTestHelpers.withTestData(new ItemStack(Items.GOLDEN_HORSE_ARMOR), 1)),
              GameTestHelpers.spawnRestoredItemStack(
                  helper, new ItemStack(Items.GOLDEN_HORSE_ARMOR)));
      restoredHorseArmor = horseArmors.get(1);
    } finally {
      ItemEntityConfig.maxNumberOfItemsPerWorld = originalWorldLimit;
      ItemEntityConfig.maxNumberOfItemsPerType = originalTypeLimit;
    }

    GameTestHelpers.assertTrue(
        helper,
        "A drop restored from saved data (portal, /summon) should be removed by the type limit",
        restoredHorseArmor.isRemoved());
    GameTestHelpers.killEntities(helper, horseArmors);
    helper.succeed();
  }

  public static void testItemsWithDataAreOnlyRemovedAboveTwiceTheLimit(GameTestHelper helper) {
    List<ItemStack> itemStacks = new ArrayList<>();
    for (int testData = 1; testData <= 5; testData++) {
      itemStacks.add(GameTestHelpers.withTestData(new ItemStack(Items.MINECART), testData));
    }
    List<ItemEntity> minecarts = spawnWithTypeLimitOnly(helper, 2, itemStacks);

    GameTestHelpers.assertFalse(
        helper,
        "The oldest item with data should be removed above twice the limit",
        minecarts.get(0).isAlive());
    GameTestHelpers.assertEquals(
        helper,
        "Items with data up to twice the limit should survive",
        4,
        (int) minecarts.stream().filter(ItemEntity::isAlive).count());
    GameTestHelpers.killEntities(helper, minecarts);
    helper.succeed();
  }

  public static void testAllowListLimitsMergingToListedItems(GameTestHelper helper) {
    List<ResourcePattern> originalAllowList = ItemEntityConfig.allowList;
    try {
      ItemEntityConfig.allowList = ResourcePattern.parseAll(List.of("minecraft:brick"));
      GameTestHelpers.spawnItemStack(helper, new ItemStack(Items.BRICK, 1));
      GameTestHelpers.spawnItemStack(helper, new ItemStack(Items.BRICK, 1));
      GameTestHelpers.spawnItemStack(helper, new ItemStack(Items.CLAY_BALL, 1));
      GameTestHelpers.spawnItemStack(helper, new ItemStack(Items.CLAY_BALL, 1));
    } finally {
      ItemEntityConfig.allowList = originalAllowList;
    }

    List<ItemEntity> itemEntities = GameTestHelpers.getLivingEntities(helper, ItemEntity.class);
    GameTestHelpers.assertEquals(
        helper,
        "Items on the allow list should merge",
        1,
        countEntities(itemEntities, Items.BRICK));
    GameTestHelpers.assertEquals(
        helper,
        "Items missing from the allow list should not merge",
        2,
        countEntities(itemEntities, Items.CLAY_BALL));
    GameTestHelpers.killEntities(helper, itemEntities);
    helper.succeed();
  }

  public static void testZeroLimitsKeepEveryDrop(GameTestHelper helper) {
    int originalWorldLimit = ItemEntityConfig.maxNumberOfItemsPerWorld;
    int originalTypeLimit = ItemEntityConfig.maxNumberOfItemsPerType;
    try {
      ItemEntityConfig.maxNumberOfItemsPerWorld = 0;
      ItemEntityConfig.maxNumberOfItemsPerType = 0;
      for (int i = 0; i < 40; i++) {
        GameTestHelpers.spawnItemStack(helper, new ItemStack(Items.OAK_BOAT));
      }
    } finally {
      ItemEntityConfig.maxNumberOfItemsPerWorld = originalWorldLimit;
      ItemEntityConfig.maxNumberOfItemsPerType = originalTypeLimit;
    }

    List<ItemEntity> itemEntities = GameTestHelpers.getLivingEntities(helper, ItemEntity.class);
    GameTestHelpers.assertEquals(
        helper, "Limits set to 0 should keep every drop", 40, itemEntities.size());
    GameTestHelpers.killEntities(helper, itemEntities);
    helper.succeed();
  }

  public static void testLowerMaxStackSizeKeepsRemainder(GameTestHelper helper) {
    int originalMaxStackSize = ItemEntityConfig.maxStackSize;
    try {
      ItemEntityConfig.maxStackSize = 16;
      GameTestHelpers.spawnItemStack(helper, new ItemStack(Items.NETHER_BRICK, 10));
      GameTestHelpers.spawnItemStack(helper, new ItemStack(Items.NETHER_BRICK, 10));
    } finally {
      ItemEntityConfig.maxStackSize = originalMaxStackSize;
    }

    List<ItemEntity> itemEntities = GameTestHelpers.getLivingEntities(helper, ItemEntity.class);
    GameTestHelpers.assertEquals(
        helper,
        "The merge should stop at max_stack_size and keep the remainder",
        List.of(4, 16),
        itemEntities.stream().map(itemEntity -> itemEntity.getItem().getCount()).sorted().toList());
    GameTestHelpers.killEntities(helper, itemEntities);
    helper.succeed();
  }

  private static List<ItemEntity> spawnWithTypeLimitOnly(
      GameTestHelper helper, int typeLimit, List<ItemStack> itemStacks) {
    int originalWorldLimit = ItemEntityConfig.maxNumberOfItemsPerWorld;
    int originalTypeLimit = ItemEntityConfig.maxNumberOfItemsPerType;
    try {
      ItemEntityConfig.maxNumberOfItemsPerWorld = 0;
      ItemEntityConfig.maxNumberOfItemsPerType = typeLimit;
      return itemStacks.stream()
          .map(itemStack -> GameTestHelpers.spawnItemStack(helper, itemStack))
          .toList();
    } finally {
      ItemEntityConfig.maxNumberOfItemsPerWorld = originalWorldLimit;
      ItemEntityConfig.maxNumberOfItemsPerType = originalTypeLimit;
    }
  }

  private static boolean hasDropWithTestData(List<ItemEntity> itemEntities, int testData) {
    return itemEntities.stream()
        .anyMatch(itemEntity -> GameTestHelpers.hasTestData(itemEntity.getItem(), testData));
  }

  private static int countEntities(List<ItemEntity> itemEntities, Item item) {
    return (int) itemEntities.stream().filter(itemEntity -> itemEntity.getItem().is(item)).count();
  }
}
