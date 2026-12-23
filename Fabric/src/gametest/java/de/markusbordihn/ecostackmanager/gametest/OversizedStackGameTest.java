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
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;

@SuppressWarnings("unused")
public class OversizedStackGameTest {

  private static final String STRUCTURE = Constants.MOD_ID + ":gametest.3x3x3";

  @GameTest(structure = STRUCTURE)
  public void testThousandDropsBecomeOnePile(GameTestHelper helper) {
    OversizedStackTests.testThousandDropsBecomeOnePile(helper);
  }

  @GameTest(structure = STRUCTURE, maxTicks = 200)
  public void testHopperDrainsPileWithoutLoss(GameTestHelper helper) {
    OversizedStackTests.testHopperDrainsPileWithoutLoss(helper);
  }

  @GameTest(structure = STRUCTURE)
  public void testPlayerPicksUpSummonedPileWithoutLoss(GameTestHelper helper) {
    OversizedStackTests.testPlayerPicksUpSummonedPileWithoutLoss(helper);
  }

  @GameTest(structure = STRUCTURE)
  public void testSavedPileKeepsReserve(GameTestHelper helper) {
    OversizedStackTests.testSavedPileKeepsReserve(helper);
  }

  @GameTest(structure = STRUCTURE)
  public void testDefaultsKeepVanillaStackLimit(GameTestHelper helper) {
    OversizedStackTests.testDefaultsKeepVanillaStackLimit(helper);
  }

  @GameTest(structure = STRUCTURE)
  public void testPileStopsAtMaxOversizedCountAndKeepsRemainder(GameTestHelper helper) {
    OversizedStackTests.testPileStopsAtMaxOversizedCountAndKeepsRemainder(helper);
  }

  @GameTest(structure = STRUCTURE)
  public void testBurnedPileIsLostLikeVanillaStack(GameTestHelper helper) {
    OversizedStackTests.testBurnedPileIsLostLikeVanillaStack(helper);
  }

  @GameTest(structure = STRUCTURE)
  public void testPileFallenOutOfWorldIsLostLikeVanillaStack(GameTestHelper helper) {
    OversizedStackTests.testPileFallenOutOfWorldIsLostLikeVanillaStack(helper);
  }

  @GameTest(structure = STRUCTURE)
  public void testPileLabelColorShowsItemValue(GameTestHelper helper) {
    OversizedStackTests.testPileLabelColorShowsItemValue(helper);
  }
}
