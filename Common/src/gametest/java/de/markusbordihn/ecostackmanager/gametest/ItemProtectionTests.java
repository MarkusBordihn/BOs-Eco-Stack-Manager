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
import de.markusbordihn.ecostackmanager.entity.DeathDropProtection;
import de.markusbordihn.ecostackmanager.entity.DropProtection;
import de.markusbordihn.ecostackmanager.entity.ItemEntityManager;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Prediction;
import net.minecraft.world.Container;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;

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
            1,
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

  public static void testYoungDropsSurviveTheTypeLimit(GameTestHelper helper) {
    List<ItemEntity> horseArmors =
        spawnWithTypeLimitOnly(
            helper,
            1,
            ItemEntityConfig.minimumRemovalAgeSeconds,
            List.of(
                new ItemStack(Items.IRON_HORSE_ARMOR),
                new ItemStack(Items.IRON_HORSE_ARMOR),
                new ItemStack(Items.IRON_HORSE_ARMOR)));

    GameTestHelpers.assertTrue(
        helper,
        "Fresh drops should survive an exceeded type limit",
        horseArmors.stream().allMatch(ItemEntity::isAlive));
    GameTestHelpers.killEntities(helper, horseArmors);
    helper.succeed();
  }

  public static void testContainerContentsSurviveTheTypeLimit(GameTestHelper helper) {
    BlockPos chestPosition = new BlockPos(1, 1, 1);
    helper.setBlock(chestPosition, Blocks.CHEST);
    Container chest =
        (Container) helper.getLevel().getBlockEntity(helper.absolutePos(chestPosition));
    for (int slot = 0; slot < 4; slot++) {
      chest.setItem(slot, new ItemStack(Items.PRISMARINE_SHARD, 64));
    }

    runWithTypeLimitOnly(1, 0, () -> helper.setBlock(chestPosition, Blocks.AIR));

    List<ItemEntity> containerDrops =
        GameTestHelpers.getLivingEntities(helper, ItemEntity.class).stream()
            .filter(itemEntity -> itemEntity.getItem().is(Items.PRISMARINE_SHARD))
            .toList();
    GameTestHelpers.assertEquals(
        helper,
        "The limits should never remove the contents of a broken container",
        256,
        GameTestHelpers.countItems(containerDrops));
    GameTestHelpers.killEntities(helper, containerDrops);
    helper.succeed();
  }

  public static void testPlayerDropsSurviveTheTypeLimit(GameTestHelper helper) {
    ServerPlayer player = DeathDropTests.createPlayerInTestArea(helper);
    List<ItemEntity> playerDrops = new ArrayList<>();
    runWithTypeLimitOnly(
        1,
        0,
        () -> {
          for (int i = 0; i < 3; i++) {
            playerDrops.add(
                player.drop(
                    new ItemStack(Items.DIAMOND_HORSE_ARMOR), false, Prediction.PREDICTED));
          }
        });

    GameTestHelpers.assertTrue(
        helper,
        "The limits should never remove items dropped by a player",
        playerDrops.stream().allMatch(ItemEntity::isAlive));
    GameTestHelpers.killEntities(helper, playerDrops);
    player.discard();
    helper.succeed();
  }

  public static void testDecorationSurvivesMergingAndLimits(GameTestHelper helper) {
    ItemEntity namedItem = GameTestHelpers.createItemEntity(helper, new ItemStack(Items.FEATHER));
    namedItem.setCustomName(Component.literal("Named"));
    ItemEntity floatingItem =
        GameTestHelpers.createItemEntity(helper, new ItemStack(Items.FEATHER));
    floatingItem.setNoGravity(true);
    ItemEntity invulnerableItem =
        GameTestHelpers.createItemEntity(helper, new ItemStack(Items.FEATHER));
    invulnerableItem.setPermanentlyInvulnerable(true);
    ItemEntity taggedItem = GameTestHelpers.createItemEntity(helper, new ItemStack(Items.FEATHER));
    taggedItem.addTag("hologram");
    ItemEntity displayItem =
        GameTestHelpers.createItemEntity(helper, new ItemStack(Items.FEATHER));
    displayItem.setNeverPickUp();
    List<ItemEntity> decorations =
        List.of(namedItem, floatingItem, invulnerableItem, taggedItem, displayItem);

    runWithTypeLimitOnly(
        1,
        0,
        () -> {
          decorations.forEach(helper.getLevel()::addFreshEntity);
          GameTestHelpers.spawnItemStack(helper, new ItemStack(Items.FEATHER));
          GameTestHelpers.spawnItemStack(helper, new ItemStack(Items.FEATHER));
        });

    GameTestHelpers.assertTrue(
        helper,
        "Decoration should keep its single item and never be removed",
        decorations.stream()
            .allMatch(itemEntity -> itemEntity.isAlive() && itemEntity.getItem().getCount() == 1));
    GameTestHelpers.killEntities(
        helper, GameTestHelpers.getLivingEntities(helper, ItemEntity.class));
    helper.succeed();
  }

  public static void testRestoredDropIsLimitedLikeANewDrop(GameTestHelper helper) {
    List<ItemEntity> horseArmors = new ArrayList<>();
    runWithTypeLimitOnly(
        1,
        0,
        () -> {
          horseArmors.add(
              GameTestHelpers.spawnItemStack(helper, new ItemStack(Items.GOLDEN_HORSE_ARMOR)));
          horseArmors.add(
              GameTestHelpers.spawnRestoredItemStack(
                  helper, new ItemStack(Items.GOLDEN_HORSE_ARMOR)));
        });

    GameTestHelpers.assertTrue(
        helper,
        "A drop restored from saved data (portal, /summon) should trigger the type limit",
        horseArmors.get(0).isRemoved());
    GameTestHelpers.killEntities(helper, horseArmors);
    helper.succeed();
  }

  public static void testItemsWithDataAreNeverRemoved(GameTestHelper helper) {
    List<ItemStack> itemStacks = new ArrayList<>();
    for (int testData = 1; testData <= 5; testData++) {
      itemStacks.add(GameTestHelpers.withTestData(new ItemStack(Items.MINECART), testData));
    }
    List<ItemEntity> minecarts = spawnWithTypeLimitOnly(helper, 1, itemStacks);

    GameTestHelpers.assertTrue(
        helper,
        "The limits should never remove items with data",
        minecarts.stream().allMatch(ItemEntity::isAlive));
    GameTestHelpers.killEntities(helper, minecarts);
    helper.succeed();
  }

  public static void testVanillaMergeKeepsTheProtection(GameTestHelper helper) {
    ItemEntity containerDrop =
        GameTestHelpers.createItemEntity(helper, new ItemStack(Items.COPPER_INGOT));
    DropProtection.protectContainerDrop(containerDrop);
    assertVanillaMergeKeepsMarker(helper, containerDrop, DropProtection::isProtectedDrop);

    ItemEntity deathDrop =
        GameTestHelpers.createItemEntity(helper, new ItemStack(Items.GOLD_INGOT));
    DeathDropProtection.markDeathDrop(deathDrop);
    assertVanillaMergeKeepsMarker(helper, deathDrop, DeathDropProtection::isDeathDrop);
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

  private static void assertVanillaMergeKeepsMarker(
      GameTestHelper helper, ItemEntity markedDrop, Predicate<ItemEntity> hasMarker) {
    ItemEntity largerDrop =
        GameTestHelpers.createItemEntity(
            helper, new ItemStack(markedDrop.getItem().getItem(), 5));
    largerDrop.setPos(markedDrop.getX() + 0.25, markedDrop.getY(), markedDrop.getZ());
    int originalCollectRadius = ItemEntityConfig.collectRadius;
    try {
      ItemEntityConfig.collectRadius = 0;
      helper.getLevel().addFreshEntity(markedDrop);
      helper.getLevel().addFreshEntity(largerDrop);
      largerDrop.tick();
    } finally {
      ItemEntityConfig.collectRadius = originalCollectRadius;
    }

    GameTestHelpers.assertTrue(
        helper, "Minecraft should merge the smaller marked drop", markedDrop.isRemoved());
    GameTestHelpers.assertEquals(
        helper, "The larger drop should hold every item", 6, largerDrop.getItem().getCount());
    GameTestHelpers.assertTrue(
        helper, "The larger drop should take over the protection", hasMarker.test(largerDrop));
    GameTestHelpers.killEntities(helper, List.of(largerDrop));
  }

  private static List<ItemEntity> spawnWithTypeLimitOnly(
      GameTestHelper helper, int typeLimit, List<ItemStack> itemStacks) {
    return spawnWithTypeLimitOnly(helper, typeLimit, 0, itemStacks);
  }

  private static List<ItemEntity> spawnWithTypeLimitOnly(
      GameTestHelper helper,
      int typeLimit,
      int minimumRemovalAgeSeconds,
      List<ItemStack> itemStacks) {
    List<ItemEntity> itemEntities = new ArrayList<>();
    runWithTypeLimitOnly(
        typeLimit,
        minimumRemovalAgeSeconds,
        () ->
            itemStacks.forEach(
                itemStack -> itemEntities.add(GameTestHelpers.spawnItemStack(helper, itemStack))));
    return itemEntities;
  }

  private static void runWithTypeLimitOnly(
      int typeLimit, int minimumRemovalAgeSeconds, Runnable spawnDrops) {
    int originalWorldLimit = ItemEntityConfig.maxNumberOfItemsPerWorld;
    int originalTypeLimit = ItemEntityConfig.maxNumberOfItemsPerType;
    int originalMinimumRemovalAge = ItemEntityConfig.minimumRemovalAgeSeconds;
    try {
      ItemEntityConfig.maxNumberOfItemsPerWorld = 0;
      ItemEntityConfig.maxNumberOfItemsPerType = typeLimit;
      ItemEntityConfig.minimumRemovalAgeSeconds = minimumRemovalAgeSeconds;
      spawnDrops.run();
      ItemEntityManager.enforceItemLimits();
    } finally {
      ItemEntityConfig.maxNumberOfItemsPerWorld = originalWorldLimit;
      ItemEntityConfig.maxNumberOfItemsPerType = originalTypeLimit;
      ItemEntityConfig.minimumRemovalAgeSeconds = originalMinimumRemovalAge;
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
