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

package de.markusbordihn.ecostackmanager.mods;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import de.markusbordihn.ecostackmanager.Constants;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class ConflictingModsTest {

  private boolean previousClumpsLoaded;
  private boolean previousGetItTogetherDropsLoaded;

  @BeforeEach
  void setUp() {
    this.previousClumpsLoaded = Constants.MOD_CLUMPS_LOADED;
    this.previousGetItTogetherDropsLoaded = Constants.MOD_GET_IT_TOGETHER_DROPS_LOADED;
    Constants.MOD_CLUMPS_LOADED = false;
    Constants.MOD_GET_IT_TOGETHER_DROPS_LOADED = false;
  }

  @AfterEach
  void tearDown() {
    Constants.MOD_CLUMPS_LOADED = this.previousClumpsLoaded;
    Constants.MOD_GET_IT_TOGETHER_DROPS_LOADED = this.previousGetItTogetherDropsLoaded;
  }

  @Test
  @DisplayName("Without conflicting mods both item and orb merging are active")
  void withoutConflictingModsEverythingIsActive() {
    assertTrue(ConflictingMods.allowsItemMerging());
    assertTrue(ConflictingMods.allowsExperienceOrbMerging());
  }

  @Test
  @DisplayName("Clumps disables only experience orb merging")
  void clumpsDisablesOnlyExperienceOrbMerging() {
    Constants.MOD_CLUMPS_LOADED = true;

    assertTrue(ConflictingMods.allowsItemMerging());
    assertFalse(ConflictingMods.allowsExperienceOrbMerging());
  }

  @Test
  @DisplayName("Get It Together, Drops! disables only item merging")
  void getItTogetherDropsDisablesOnlyItemMerging() {
    Constants.MOD_GET_IT_TOGETHER_DROPS_LOADED = true;

    assertFalse(ConflictingMods.allowsItemMerging());
    assertTrue(ConflictingMods.allowsExperienceOrbMerging());
  }
}
