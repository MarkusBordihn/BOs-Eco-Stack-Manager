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

import de.markusbordihn.clientruntimeinterfacetoolkit.testrunner.GameClientBuilder;
import de.markusbordihn.clientruntimeinterfacetoolkit.testrunner.GameClientExtension;
import de.markusbordihn.clientruntimeinterfacetoolkit.testrunner.Until;
import de.markusbordihn.clientruntimeinterfacetoolkit.testrunner.data.EntitySpawn;
import de.markusbordihn.clientruntimeinterfacetoolkit.testrunner.data.Parameters;
import de.markusbordihn.clientruntimeinterfacetoolkit.testrunner.data.api.Position;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

class ItemMergeClientTest {

  private static final String SUITE_NAME = "Eco Stack Manager";
  // PickupDelay 32767 marks a display item, which Eco Stack Manager leaves alone.
  private static final String UNPICKABLE_COBBLESTONE_NBT =
      "{Item:{id:\"minecraft:cobblestone\",count:1},PickupDelay:32000s}";
  private static final double DISTANCE_FROM_PLAYER = 3.0d;
  private static final int DROP_COUNT = 4;
  private static final double DROP_SPACING = 1.0d;
  private static final double DROP_LINE_TOLERANCE = 1.5d;
  private static final long ITEM_SEARCH_RADIUS = 16L;
  private static final long SETTLE_TICKS = 20L;

  @RegisterExtension
  static final GameClientExtension client =
      GameClientExtension.shared(ItemMergeClientTest::configureLaunch);

  private static GameClientBuilder configureLaunch(GameClientBuilder builder) {
    return builder
        .withSuiteName(SUITE_NAME)
        .withAllowedCommands("eco_stack_manager", "data")
        .withWorld();
  }

  private static boolean isOnDropLine(Position itemPosition, Position playerPosition) {
    double lineStartX = playerPosition.x() + DISTANCE_FROM_PLAYER;
    double lineEndX = lineStartX + (DROP_COUNT - 1) * DROP_SPACING;
    return itemPosition.x() >= lineStartX - DROP_LINE_TOLERANCE
        && itemPosition.x() <= lineEndX + DROP_LINE_TOLERANCE
        && Math.abs(itemPosition.z() - playerPosition.z()) <= DROP_LINE_TOLERANCE;
  }

  @Test
  @DisplayName("Four cobblestone drops one block apart within the collect radius end up as one entity")
  void dropsOneBlockApartMergeIntoSingleEntity() {
    Position playerPosition = client.playerPosition();

    for (int i = 0; i < DROP_COUNT; i++) {
      client.spawnEntity(
          EntitySpawn.of(
                  "minecraft:item",
                  playerPosition.x() + DISTANCE_FROM_PLAYER + i * DROP_SPACING,
                  playerPosition.y() + 1.0d,
                  playerPosition.z())
              .withNbt(UNPICKABLE_COBBLESTONE_NBT));
    }
    client.await(Until.ticksElapsed(SETTLE_TICKS));

    long itemEntitiesOnDropLine =
        client
            .state()
            .entitiesGet(
                Parameters.of("type", "minecraft:item").with("radius", ITEM_SEARCH_RADIUS))
            .entities()
            .stream()
            .filter(itemEntity -> isOnDropLine(itemEntity.position(), playerPosition))
            .count();
    assertEquals(1L, itemEntitiesOnDropLine);
  }
}
