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
public class ExperienceOrbMergeGameTest {

  @GameTest(template = "eco_stack_manager:gametest.3x3x3")
  public void testOrbsWithinRadiusMergeIntoOne(GameTestHelper helper) {
    ExperienceOrbMergeTests.testOrbsWithinRadiusMergeIntoOne(helper);
  }

  @GameTest(template = "eco_stack_manager:gametest.3x3x3")
  public void testManyOrbsKeepTheirTotalExperience(GameTestHelper helper) {
    ExperienceOrbMergeTests.testManyOrbsKeepTheirTotalExperience(helper);
  }

  @GameTest(template = "eco_stack_manager:gametest.3x3x3")
  public void testMergeAboveMaximumValueKeepsAllExperience(GameTestHelper helper) {
    ExperienceOrbMergeTests.testMergeAboveMaximumValueKeepsAllExperience(helper);
  }

  @GameTest(template = "eco_stack_manager:gametest.3x3x3")
  public void testMergedOrbKeepsEntityTags(GameTestHelper helper) {
    ExperienceOrbMergeTests.testMergedOrbKeepsEntityTags(helper);
  }

  @GameTest(template = "eco_stack_manager:gametest.3x3x3")
  public void testStaleOrbIsRemovedOnceItReachesTheStaleAge(GameTestHelper helper) {
    ExperienceOrbMergeTests.testStaleOrbIsRemovedOnceItReachesTheStaleAge(helper);
  }

  @GameTest(template = "eco_stack_manager:gametest.3x3x3")
  public void testDisabledStaleOrbRemovalKeepsOldOrbs(GameTestHelper helper) {
    ExperienceOrbMergeTests.testDisabledStaleOrbRemovalKeepsOldOrbs(helper);
  }

  @GameTest(template = "eco_stack_manager:gametest.3x3x3")
  public void testMovePositionToLastDropMovesOrbOnlyWhenEnabled(GameTestHelper helper) {
    ExperienceOrbMergeTests.testMovePositionToLastDropMovesOrbOnlyWhenEnabled(helper);
  }

  @GameTest(template = "eco_stack_manager:gametest.3x3x3")
  public void testMergedOrbIsSentToClientsAgainOnlyWhenItGrows(GameTestHelper helper) {
    ExperienceOrbMergeTests.testMergedOrbIsSentToClientsAgainOnlyWhenItGrows(helper);
  }
}
