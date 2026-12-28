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

package de.markusbordihn.ecostackmanager.server.commands;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class StatsCommandTest {

  @Test
  @DisplayName("A dimension without drops takes one short line")
  void dimensionLineIsShortWithoutDrops() {
    assertEquals(
        "- minecraft:the_nether: no drops",
        StatsCommand.createDimensionLine("minecraft:the_nether", 0, 0, 0, 0, 0, 0));
    assertEquals(
        "- minecraft:overworld: items 46 (40 tracked), orbs 2 (1 tracked), piles 3 (+960 items)",
        StatsCommand.createDimensionLine("minecraft:overworld", 46, 40, 2, 1, 3, 960));
  }

  @Test
  @DisplayName("Hotspot teleport stays in the hotspot's dimension")
  void teleportCommandTargetsHotspotDimension() {
    assertEquals(
        "/execute in minecraft:the_nether run tp @s 8 ~ -24",
        StatsCommand.createTeleportCommand("minecraft:the_nether", 8, -24));
  }
}
