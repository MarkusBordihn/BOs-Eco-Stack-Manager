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
import java.util.List;
import java.util.Map;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

public final class ItemDespawnTests {

  private static final int UNLIMITED_LIFETIME_AGE = -32768;

  private ItemDespawnTests() {}

  public static void testDropDespawnsAfterConfiguredSeconds(GameTestHelper helper) {
    ItemEntity itemEntity =
        spawnWithDespawnSeconds(helper, "minecraft:flint", 1, new ItemStack(Items.FLINT, 1));

    helper
        .startSequence()
        .thenExecuteAfter(
            5,
            () ->
                GameTestHelpers.assertTrue(
                    helper,
                    "The drop should stay until its despawn time is reached",
                    itemEntity.isAlive()))
        .thenWaitUntil(
            () ->
                GameTestHelpers.assertFalse(
                    helper, "The drop should despawn after one second", itemEntity.isAlive()))
        .thenSucceed();
  }

  public static void testNeverDespawningDropKeepsItsAge(GameTestHelper helper) {
    ItemEntity itemEntity =
        spawnWithDespawnSeconds(
            helper,
            "minecraft:phantom_membrane",
            ItemEntityConfig.NEVER_DESPAWN_SECONDS,
            new ItemStack(Items.PHANTOM_MEMBRANE, 1));

    helper
        .startSequence()
        .thenExecuteAfter(
            20,
            () -> {
              GameTestHelpers.assertTrue(
                  helper, "A never despawning drop should stay", itemEntity.isAlive());
              GameTestHelpers.assertEquals(
                  helper,
                  "A never despawning drop should not age",
                  UNLIMITED_LIFETIME_AGE,
                  itemEntity.getAge());
              GameTestHelpers.killEntities(helper, List.of(itemEntity));
            })
        .thenSucceed();
  }

  private static ItemEntity spawnWithDespawnSeconds(
      GameTestHelper helper, String itemPattern, int despawnSeconds, ItemStack itemStack) {
    Map<ResourcePattern, Integer> originalDespawnSeconds = ItemEntityConfig.despawnSeconds;
    try {
      ItemEntityConfig.despawnSeconds =
          Map.of(ResourcePattern.parse(itemPattern).orElseThrow(), despawnSeconds);
      return GameTestHelpers.spawnItemStack(helper, itemStack);
    } finally {
      ItemEntityConfig.despawnSeconds = originalDespawnSeconds;
    }
  }
}
