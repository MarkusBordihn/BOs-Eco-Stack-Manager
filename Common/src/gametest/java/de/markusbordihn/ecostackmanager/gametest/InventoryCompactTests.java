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

import de.markusbordihn.ecostackmanager.inventory.InventoryCompactor;
import java.util.Map;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;

public final class InventoryCompactTests {

  private InventoryCompactTests() {}

  public static void testIngotsCompactIntoBlockAndNuggetsStay(GameTestHelper helper) {
    Player player = helper.makeMockPlayer(GameType.SURVIVAL);
    player.getInventory().add(new ItemStack(Items.IRON_INGOT, 18));
    player.getInventory().add(new ItemStack(Items.IRON_NUGGET, 5));

    InventoryCompactor.compact(player);

    GameTestHelpers.assertEquals(
        helper,
        "18 ingots should become 2 blocks",
        2,
        player.getInventory().countItem(Items.IRON_BLOCK));
    GameTestHelpers.assertEquals(
        helper, "No ingots should remain", 0, player.getInventory().countItem(Items.IRON_INGOT));
    GameTestHelpers.assertEquals(
        helper,
        "Nuggets below 9 should stay",
        5,
        player.getInventory().countItem(Items.IRON_NUGGET));
    helper.succeed();
  }

  public static void testNuggetsCompactThroughIngotsIntoBlock(GameTestHelper helper) {
    Player player = helper.makeMockPlayer(GameType.SURVIVAL);
    player.getInventory().add(new ItemStack(Items.GOLD_NUGGET, 64));
    player.getInventory().add(new ItemStack(Items.GOLD_NUGGET, 17));

    InventoryCompactor.CompactResult compactResult = InventoryCompactor.compact(player);

    GameTestHelpers.assertEquals(
        helper,
        "Only the nuggets and the block should be reported, not the ingots in between",
        new InventoryCompactor.CompactResult(81, Map.of(Items.GOLD_BLOCK, 1)),
        compactResult);
    GameTestHelpers.assertEquals(
        helper,
        "81 nuggets should become 1 block",
        1,
        player.getInventory().countItem(Items.GOLD_BLOCK));
    GameTestHelpers.assertEquals(
        helper, "No ingots should remain", 0, player.getInventory().countItem(Items.GOLD_INGOT));
    GameTestHelpers.assertEquals(
        helper, "No nuggets should remain", 0, player.getInventory().countItem(Items.GOLD_NUGGET));
    helper.succeed();
  }

  public static void testIrreversibleRecipeIsSkipped(GameTestHelper helper) {
    Player player = helper.makeMockPlayer(GameType.SURVIVAL);
    player.getInventory().add(new ItemStack(Items.SAND, 4));
    player.getInventory().add(new ItemStack(Items.MELON_SLICE, 9));

    int consumedItems = InventoryCompactor.compact(player).consumedItems();

    GameTestHelpers.assertEquals(helper, "Nothing should be compacted", 0, consumedItems);
    GameTestHelpers.assertEquals(
        helper, "Sand should stay", 4, player.getInventory().countItem(Items.SAND));
    GameTestHelpers.assertEquals(
        helper, "Melon slices should stay", 9, player.getInventory().countItem(Items.MELON_SLICE));
    helper.succeed();
  }

  public static void testNamedItemsAreNotCompacted(GameTestHelper helper) {
    Player player = helper.makeMockPlayer(GameType.SURVIVAL);
    ItemStack namedIngots = new ItemStack(Items.IRON_INGOT, 9);
    namedIngots.set(DataComponents.CUSTOM_NAME, Component.literal("Named"));
    player.getInventory().add(namedIngots);

    int consumedItems = InventoryCompactor.compact(player).consumedItems();

    GameTestHelpers.assertEquals(helper, "Named ingots should not be compacted", 0, consumedItems);
    GameTestHelpers.assertEquals(
        helper, "Named ingots should stay", 9, player.getInventory().countItem(Items.IRON_INGOT));
    helper.succeed();
  }
}
