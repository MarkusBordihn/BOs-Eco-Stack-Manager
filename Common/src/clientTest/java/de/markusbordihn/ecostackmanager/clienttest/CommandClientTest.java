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

package de.markusbordihn.ecostackmanager.clienttest;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import de.markusbordihn.clientruntimeinterfacetoolkit.testrunner.GameClientBuilder;
import de.markusbordihn.clientruntimeinterfacetoolkit.testrunner.GameClientExtension;
import de.markusbordihn.clientruntimeinterfacetoolkit.testrunner.GameLog;
import de.markusbordihn.clientruntimeinterfacetoolkit.testrunner.Until;
import de.markusbordihn.clientruntimeinterfacetoolkit.testrunner.data.EntitySpawn;
import de.markusbordihn.clientruntimeinterfacetoolkit.testrunner.data.api.Position;
import java.util.regex.Pattern;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

class CommandClientTest {

  private static final String SUITE_NAME = "Eco Stack Manager";
  private static final String IRON_INGOT = "minecraft:iron_ingot";
  private static final String IRON_BLOCK = "minecraft:iron_block";
  private static final String COBBLESTONE = "minecraft:cobblestone";
  private static final String COBBLESTONE_NBT = "{Item:{id:\"minecraft:cobblestone\",Count:1b}}";
  private static final double DISTANCE_FROM_PLAYER = 10.0d;
  private static final int DROPPED_COBBLESTONE = 3;
  private static final Pattern RELOAD_ADMIN_ECHO =
      Pattern.compile(Pattern.quote(": Reloaded the Eco Stack Manager configuration.]"));

  @RegisterExtension
  static final GameClientExtension client =
      GameClientExtension.shared(CommandClientTest::configureLaunch);

  private static GameClientBuilder configureLaunch(GameClientBuilder builder) {
    return builder
        .withSuiteName(SUITE_NAME)
        .withAllowedCommands("eco_stack_manager", "data")
        .withWorld();
  }

  @BeforeEach
  void prepareEmptyInventory() {
    client.await(Until.playerAvailable(true));
    client.clearInventory();
  }

  @Test
  @DisplayName("Compact turns 18 iron ingots into 2 iron blocks")
  void compactTurnsIngotsIntoBlocks() {
    client.giveItem(IRON_INGOT, 18);

    client.runCommand("eco_stack_manager compact");
    client.await(Until.itemCount(IRON_BLOCK, 2));

    assertEquals(0L, client.itemCount(IRON_INGOT));
    assertEquals(2L, client.itemCount(IRON_BLOCK));
  }

  @Test
  @DisplayName("Collect pulls drops from 10 blocks away into the inventory")
  void collectPullsDistantDropsToPlayer() {
    Position playerPosition = client.playerPosition();
    for (int i = 0; i < DROPPED_COBBLESTONE; i++) {
      client.spawnEntity(
          EntitySpawn.of(
                  "minecraft:item",
                  playerPosition.x() + DISTANCE_FROM_PLAYER,
                  playerPosition.y() + 1.0d,
                  playerPosition.z() + i)
              .withNbt(COBBLESTONE_NBT));
    }

    client.runCommand("eco_stack_manager collect 16");
    client.await(Until.itemCount(COBBLESTONE, DROPPED_COBBLESTONE));

    assertEquals(DROPPED_COBBLESTONE, client.itemCount(COBBLESTONE));
  }

  @Test
  @DisplayName("Stats runs and a following reload confirms in the server log")
  void statsAndReloadRunInOrder() {
    GameLog.Mark commandStart = client.gameLog().mark();
    assertTrue(client.runCommand("eco_stack_manager stats").sent());
    assertTrue(client.runCommand("eco_stack_manager reload").sent());

    client.awaitLogLine(commandStart, RELOAD_ADMIN_ECHO);
  }
}
