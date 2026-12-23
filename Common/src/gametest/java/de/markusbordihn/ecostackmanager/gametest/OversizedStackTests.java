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
import de.markusbordihn.ecostackmanager.entity.OversizedStackManager;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.TextColor;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.Container;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.HopperBlockEntity;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.level.storage.TagValueOutput;
import net.minecraft.world.phys.Vec3;

public final class OversizedStackTests {

  private static final BlockPos HOPPER_POSITION = new BlockPos(1, 1, 1);
  // Minecraft before 1.21.11 reads a missing Health as 0, newer versions as 5.
  private static final String SUMMON_PACKED_MUD_COMMAND =
      "summon minecraft:item ~ ~ ~ {Item:{id:\"minecraft:packed_mud\",count:64},Health:0s}";

  private OversizedStackTests() {}

  public static void testThousandDropsBecomeOnePile(GameTestHelper helper) {
    spawnWithOversizedStacks(helper, Items.ANDESITE, 1000, 1);

    List<ItemEntity> itemEntities = GameTestHelpers.getLivingEntities(helper, ItemEntity.class);
    GameTestHelpers.assertEquals(
        helper, "A thousand drops should end up in one pile", 1, itemEntities.size());
    ItemEntity pile = itemEntities.get(0);
    GameTestHelpers.assertEquals(
        helper, "The pile should hold all items", 1000, OversizedStackManager.getTotalCount(pile));
    GameTestHelpers.assertEquals(
        helper, "The visible stack should stay at 64", 64, pile.getItem().getCount());
    GameTestHelpers.assertTrue(helper, "The pile should show its amount", pile.hasCustomName());
    pile.kill(helper.getLevel());
    helper.succeed();
  }

  public static void testHopperDrainsPileWithoutLoss(GameTestHelper helper) {
    helper.setBlock(HOPPER_POSITION, Blocks.HOPPER);
    spawnWithOversizedStacks(helper, Items.DIORITE, 5, 60);

    helper.succeedWhen(
        () -> {
          GameTestHelpers.assertEquals(
              helper,
              "The hopper should hold every item of the pile",
              300,
              countItems(
                  helper.getBlockEntity(HOPPER_POSITION, HopperBlockEntity.class), Items.DIORITE));
          GameTestHelpers.assertEquals(
              helper,
              "No item of the pile should remain above the hopper",
              0,
              GameTestHelpers.getLivingEntities(helper, ItemEntity.class).stream()
                  .filter(itemEntity -> itemEntity.getItem().is(Items.DIORITE))
                  .mapToInt(OversizedStackManager::getTotalCount)
                  .sum());
        });
  }

  public static void testPlayerPicksUpSummonedPileWithoutLoss(GameTestHelper helper) {
    Player player = helper.makeMockPlayer(GameType.SURVIVAL);
    summonWithoutHealthAndWithOversizedStacks(helper, 3);

    helper.succeedWhen(
        () -> {
          List<ItemEntity> itemEntities =
              GameTestHelpers.getLivingEntities(helper, ItemEntity.class);
          itemEntities.forEach(itemEntity -> itemEntity.playerTouch(player));
          GameTestHelpers.assertEquals(
              helper,
              "The player should receive every item of the pile",
              192,
              countItems(player.getInventory(), Items.PACKED_MUD));
          GameTestHelpers.assertEquals(
              helper,
              "No item of the pile should remain on the ground",
              0,
              countItemEntitiesInLevel(helper, Items.PACKED_MUD));
        });
  }

  public static void testSavedPileKeepsReserve(GameTestHelper helper) {
    spawnWithOversizedStacks(helper, Items.GRANITE, 3, 64);
    ItemEntity pile = GameTestHelpers.getLivingEntities(helper, ItemEntity.class).get(0);

    TagValueOutput pileOutput =
        TagValueOutput.createWithContext(ProblemReporter.DISCARDING, pile.registryAccess());
    pile.saveWithoutId(pileOutput);
    CompoundTag pileTag = pileOutput.buildResult();
    ItemEntity loadedPile = EntityTypes.ITEM.create(helper.getLevel(), EntitySpawnReason.LOAD);
    GameTestHelpers.assertNotNull(helper, "An item entity should be created", loadedPile);
    loadedPile.load(
        TagValueInput.create(ProblemReporter.DISCARDING, pile.registryAccess(), pileTag));

    GameTestHelpers.assertFalse(
        helper, "The amount label must not be saved", pileTag.contains("CustomName"));
    GameTestHelpers.assertEquals(
        helper,
        "The loaded pile should keep all items",
        192,
        OversizedStackManager.getTotalCount(loadedPile));
    pile.kill(helper.getLevel());
    helper.succeed();
  }

  public static void testDefaultsKeepVanillaStackLimit(GameTestHelper helper) {
    GameTestHelpers.spawnItemStack(helper, new ItemStack(Items.TUFF, 64));
    GameTestHelpers.spawnItemStack(helper, new ItemStack(Items.TUFF, 64));

    List<ItemEntity> itemEntities = GameTestHelpers.getLivingEntities(helper, ItemEntity.class);
    GameTestHelpers.assertEquals(
        helper, "Full stacks should stay separate by default", 2, itemEntities.size());
    GameTestHelpers.assertFalse(
        helper,
        "No pile label should appear by default",
        itemEntities.stream().anyMatch(ItemEntity::hasCustomName));
    helper.succeed();
  }

  public static void testPileStopsAtMaxOversizedCountAndKeepsRemainder(GameTestHelper helper) {
    int originalMaxOversizedCount = ItemEntityConfig.maxOversizedCount;
    try {
      ItemEntityConfig.maxOversizedCount = 100;
      spawnWithOversizedStacks(helper, Items.POLISHED_ANDESITE, 2, 64);
    } finally {
      ItemEntityConfig.maxOversizedCount = originalMaxOversizedCount;
    }

    List<ItemEntity> itemEntities = GameTestHelpers.getLivingEntities(helper, ItemEntity.class);
    GameTestHelpers.assertEquals(
        helper,
        "No item may be lost when a pile reaches max_oversized_count",
        128,
        GameTestHelpers.countItems(itemEntities));
    GameTestHelpers.assertTrue(
        helper,
        "No pile may exceed max_oversized_count",
        itemEntities.stream()
            .allMatch(itemEntity -> OversizedStackManager.getTotalCount(itemEntity) <= 100));
    GameTestHelpers.killEntities(helper, itemEntities);
    helper.succeed();
  }

  public static void testBurnedPileIsLostLikeVanillaStack(GameTestHelper helper) {
    spawnWithOversizedStacks(helper, Items.MAGMA_BLOCK, 3, 64);
    ItemEntity pile = GameTestHelpers.getLivingEntities(helper, ItemEntity.class).get(0);
    GameTestHelpers.assertTrue(helper, "The pile should hold a reserve", pile.hasCustomName());

    pile.hurtServer(
        helper.getLevel(), helper.getLevel().damageSources().lava(), Float.MAX_VALUE);

    GameTestHelpers.assertTrue(helper, "The burned pile should be removed", pile.isRemoved());
    helper
        .startSequence()
        .thenExecuteAfter(
            5,
            () ->
                GameTestHelpers.assertEquals(
                    helper,
                    "A burned pile should not respawn its reserve",
                    0,
                    countItemEntitiesInLevel(helper, Items.MAGMA_BLOCK)))
        .thenSucceed();
  }

  public static void testPileFallenOutOfWorldIsLostLikeVanillaStack(GameTestHelper helper) {
    spawnWithOversizedStacks(helper, Items.END_STONE, 3, 64);
    ItemEntity pile = GameTestHelpers.getLivingEntities(helper, ItemEntity.class).get(0);
    GameTestHelpers.assertTrue(helper, "The pile should hold a reserve", pile.hasCustomName());

    pile.setPos(pile.getX(), helper.getLevel().getMinY() - 65.0, pile.getZ());

    helper
        .startSequence()
        .thenExecuteAfter(
            5,
            () -> {
              GameTestHelpers.assertTrue(
                  helper, "The pile below the world should be removed", pile.isRemoved());
              GameTestHelpers.assertEquals(
                  helper,
                  "A pile below the world should not respawn its reserve",
                  0,
                  countItemEntitiesInLevel(helper, Items.END_STONE));
            })
        .thenSucceed();
  }

  public static void testPileLabelColorShowsItemValue(GameTestHelper helper) {
    spawnWithOversizedStacks(helper, Items.COBBLED_DEEPSLATE, 2, 64);
    spawnWithOversizedStacks(helper, Items.EXPERIENCE_BOTTLE, 2, 64);
    spawnWithOversizedStacks(helper, Items.EMERALD_BLOCK, 2, 64);

    List<ItemEntity> itemEntities = GameTestHelpers.getLivingEntities(helper, ItemEntity.class);
    assertLabelColor(helper, itemEntities, Items.COBBLED_DEEPSLATE, ChatFormatting.WHITE);
    assertLabelColor(helper, itemEntities, Items.EXPERIENCE_BOTTLE, ChatFormatting.YELLOW);
    assertLabelColor(helper, itemEntities, Items.EMERALD_BLOCK, ChatFormatting.GOLD);

    itemEntities.forEach(itemEntity -> ((ItemEntityAccessor) itemEntity).setAge(5500));
    OversizedStackManager.handleServerTick();
    assertLabelColor(helper, itemEntities, Items.COBBLED_DEEPSLATE, ChatFormatting.RED);
    assertLabelColor(helper, itemEntities, Items.EMERALD_BLOCK, ChatFormatting.RED);
    GameTestHelpers.killEntities(helper, itemEntities);
    helper.succeed();
  }

  private static void assertLabelColor(
      GameTestHelper helper,
      List<ItemEntity> itemEntities,
      Item item,
      ChatFormatting expectedColor) {
    ItemEntity pile =
        itemEntities.stream()
            .filter(itemEntity -> itemEntity.getItem().is(item) && itemEntity.hasCustomName())
            .findFirst()
            .orElse(null);
    GameTestHelpers.assertNotNull(helper, item + " should form a labelled pile", pile);
    GameTestHelpers.assertEquals(
        helper,
        "The label of " + item + " should be " + expectedColor.name(),
        TextColor.fromLegacyFormat(expectedColor),
        pile.getCustomName().getStyle().getColor());
  }

  private static void spawnWithOversizedStacks(
      GameTestHelper helper, Item item, int drops, int count) {
    boolean previousOversizedStacks = ItemEntityConfig.oversizedStacks;
    ItemEntityConfig.oversizedStacks = true;
    try {
      for (int i = 0; i < drops; i++) {
        GameTestHelpers.spawnItemStack(helper, new ItemStack(item, count));
      }
    } finally {
      ItemEntityConfig.oversizedStacks = previousOversizedStacks;
    }
  }

  private static void summonWithoutHealthAndWithOversizedStacks(GameTestHelper helper, int drops) {
    Vec3 position = helper.absoluteVec(new Vec3(1.5, 2.0, 1.5));
    MinecraftServer server = helper.getLevel().getServer();
    boolean previousOversizedStacks = ItemEntityConfig.oversizedStacks;
    ItemEntityConfig.oversizedStacks = true;
    try {
      for (int i = 0; i < drops; i++) {
        server
            .getCommands()
            .performPrefixedCommand(
                server.createCommandSourceStack().withPosition(position).withSuppressedOutput(),
                SUMMON_PACKED_MUD_COMMAND);
      }
    } finally {
      ItemEntityConfig.oversizedStacks = previousOversizedStacks;
    }
  }

  private static int countItemEntitiesInLevel(GameTestHelper helper, Item item) {
    return helper
        .getLevel()
        .getEntities(EntityTypes.ITEM, itemEntity -> itemEntity.getItem().is(item))
        .size();
  }

  private static int countItems(Container container, Item item) {
    int count = 0;
    for (int slot = 0; slot < container.getContainerSize(); slot++) {
      ItemStack itemStack = container.getItem(slot);
      if (itemStack.is(item)) {
        count += itemStack.getCount();
      }
    }
    return count;
  }
}
