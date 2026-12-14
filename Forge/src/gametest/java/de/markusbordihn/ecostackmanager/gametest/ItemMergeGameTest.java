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

import de.markusbordihn.ecostackmanager.Constants;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraftforge.gametest.GameTestHolder;

@SuppressWarnings("unused")
@GameTestHolder(Constants.MOD_ID)
public class ItemMergeGameTest {

  @GameTest(template = "eco_stack_manager:gametest.3x3x3")
  public void testDropsOfSameTypeMergeIntoOneEntity(GameTestHelper helper) {
    ItemMergeTests.testDropsOfSameTypeMergeIntoOneEntity(helper);
  }

  @GameTest(template = "eco_stack_manager:gametest.3x3x3")
  public void testMergedDropIsNotLeftInTheTickList(GameTestHelper helper) {
    ItemMergeTests.testMergedDropIsNotLeftInTheTickList(helper);
  }

  @GameTest(template = "eco_stack_manager:gametest.3x3x3")
  public void testDropsOfDifferentTypesStaySeparate(GameTestHelper helper) {
    ItemMergeTests.testDropsOfDifferentTypesStaySeparate(helper);
  }

  @GameTest(template = "eco_stack_manager:gametest.3x3x3")
  public void testMergeAboveStackLimitKeepsAllItems(GameTestHelper helper) {
    ItemMergeTests.testMergeAboveStackLimitKeepsAllItems(helper);
  }

  @GameTest(template = "eco_stack_manager:gametest.3x3x3")
  public void testMergedStackTakesYoungerAge(GameTestHelper helper) {
    ItemMergeTests.testMergedStackTakesYoungerAge(helper);
  }

  @GameTest(template = "eco_stack_manager:gametest.3x3x3")
  public void testItemTagDenyListKeepsDropsSeparate(GameTestHelper helper) {
    ItemMergeTests.testItemTagDenyListKeepsDropsSeparate(helper);
  }

  @GameTest(template = "eco_stack_manager:gametest.3x3x3")
  public void testDeathDropsStaySeparate(GameTestHelper helper) {
    ItemMergeTests.testDeathDropsStaySeparate(helper);
  }

  @GameTest(template = "eco_stack_manager:gametest.3x3x3")
  public void testDespawnTimeIsAppliedToNewDrops(GameTestHelper helper) {
    ItemMergeTests.testDespawnTimeIsAppliedToNewDrops(helper);
  }

  @GameTest(template = "eco_stack_manager:gametest.3x3x3")
  public void testMovePositionToLastDropMovesStackOnlyWhenEnabled(GameTestHelper helper) {
    ItemMergeTests.testMovePositionToLastDropMovesStackOnlyWhenEnabled(helper);
  }
}
