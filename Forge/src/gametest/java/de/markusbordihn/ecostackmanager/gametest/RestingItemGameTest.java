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
public class RestingItemGameTest {

  @GameTest(template = "eco_stack_manager:gametest.3x3x3")
  public void testRestingDropsMerge(GameTestHelper helper) {
    RestingItemTests.testRestingDropsMerge(helper);
  }

  @GameTest(template = "eco_stack_manager:gametest.3x3x3")
  public void testRestingDropsMergeBeforeTheLimitRemovesAny(GameTestHelper helper) {
    RestingItemTests.testRestingDropsMergeBeforeTheLimitRemovesAny(helper);
  }

  @GameTest(template = "eco_stack_manager:gametest.3x3x3")
  public void testRestingDropsInUseNeverMerge(GameTestHelper helper) {
    RestingItemTests.testRestingDropsInUseNeverMerge(helper);
  }

  @GameTest(template = "eco_stack_manager:gametest.3x3x3")
  public void testRestingDropsRespectTheStackLimits(GameTestHelper helper) {
    RestingItemTests.testRestingDropsRespectTheStackLimits(helper);
  }

  @GameTest(template = "eco_stack_manager:gametest.3x3x3")
  public void testRestingMergeIntervalOfZeroTurnsThePassOff(GameTestHelper helper) {
    RestingItemTests.testRestingMergeIntervalOfZeroTurnsThePassOff(helper);
  }

  @GameTest(template = "eco_stack_manager:gametest.3x3x3")
  public void testNewDropsDoNotMergeThroughWalls(GameTestHelper helper) {
    RestingItemTests.testNewDropsDoNotMergeThroughWalls(helper);
  }
}
