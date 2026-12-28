/*
 * Copyright 2024 Markus Bordihn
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

import de.markusbordihn.ecostackmanager.accessor.ExperienceOrbAccessor;
import de.markusbordihn.ecostackmanager.config.ExperienceOrbConfig;
import de.markusbordihn.ecostackmanager.entity.ExperienceOrbManager;
import java.util.List;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.phys.Vec3;

public final class ExperienceOrbMergeTests {

  private static final int TICKS_PER_SECOND = 20;
  private static final String TEST_TAG = "eco_stack_manager.test_tag";

  private ExperienceOrbMergeTests() {}

  public static void testOrbsWithinRadiusMergeIntoOne(GameTestHelper helper) {
    spawnExperienceOrb(helper, 3);
    spawnExperienceOrb(helper, 5);

    List<ExperienceOrb> experienceOrbs =
        GameTestHelpers.getLivingEntities(helper, ExperienceOrb.class);
    GameTestHelpers.assertEquals(
        helper, "Two orbs should end up in one orb", 1, experienceOrbs.size());
    GameTestHelpers.assertEquals(
        helper,
        "The merged orb should hold the experience of both",
        8L,
        getTotalExperience(experienceOrbs));
    GameTestHelpers.killEntities(helper, experienceOrbs);
    helper.succeed();
  }

  public static void testManyOrbsKeepTheirTotalExperience(GameTestHelper helper) {
    for (int value = 1; value <= 200; value++) {
      spawnExperienceOrb(helper, value);
    }

    List<ExperienceOrb> experienceOrbs =
        GameTestHelpers.getLivingEntities(helper, ExperienceOrb.class);
    GameTestHelpers.assertEquals(
        helper, "200 orbs should end up in one orb", 1, experienceOrbs.size());
    GameTestHelpers.assertEquals(
        helper,
        "No experience may be lost when 200 orbs merge",
        20100L,
        getTotalExperience(experienceOrbs));
    GameTestHelpers.killEntities(helper, experienceOrbs);
    helper.succeed();
  }

  public static void testMergeAboveMaximumValueKeepsAllExperience(GameTestHelper helper) {
    spawnExperienceOrb(helper, 20000);
    spawnExperienceOrb(helper, 20000);
    spawnExperienceOrb(helper, 20000);

    List<ExperienceOrb> experienceOrbs =
        GameTestHelpers.getLivingEntities(helper, ExperienceOrb.class);
    GameTestHelpers.assertEquals(
        helper,
        "No experience may be lost when merged orbs would exceed the maximum value",
        60000L,
        getTotalExperience(experienceOrbs));
    GameTestHelpers.assertTrue(
        helper,
        "No orb may exceed the value that can be saved",
        experienceOrbs.stream()
            .allMatch(experienceOrb -> experienceOrb.getValue() <= Short.MAX_VALUE));
    GameTestHelpers.killEntities(helper, experienceOrbs);
    helper.succeed();
  }

  public static void testMergedOrbKeepsEntityTags(GameTestHelper helper) {
    spawnExperienceOrb(helper, 2);
    ExperienceOrb taggedExperienceOrb = createExperienceOrb(helper, 3);
    taggedExperienceOrb.addTag(TEST_TAG);
    helper.getLevel().addFreshEntity(taggedExperienceOrb);

    List<ExperienceOrb> experienceOrbs =
        GameTestHelpers.getLivingEntities(helper, ExperienceOrb.class);
    GameTestHelpers.assertEquals(
        helper, "The tagged orb should merge into the existing orb", 1, experienceOrbs.size());
    GameTestHelpers.assertTrue(
        helper,
        "The merged orb should keep the tag of the absorbed orb",
        experienceOrbs.get(0).getTags().contains(TEST_TAG));
    GameTestHelpers.killEntities(helper, experienceOrbs);
    helper.succeed();
  }

  public static void testStaleOrbIsRemovedOnceItReachesTheStaleAge(GameTestHelper helper) {
    int staleTicks = ExperienceOrbConfig.staleOrbAgeSeconds * TICKS_PER_SECOND;
    ExperienceOrb freshExperienceOrb = spawnUnmergedExperienceOrb(helper, 5, 0);
    ExperienceOrb agingExperienceOrb = spawnUnmergedExperienceOrb(helper, 7, staleTicks - 10);

    ExperienceOrbManager.removeStaleExperienceOrbs();
    GameTestHelpers.assertTrue(
        helper,
        "An orb below the stale age should not be removed",
        agingExperienceOrb.isAlive());

    helper
        .startSequence()
        .thenExecuteAfter(
            20,
            () -> {
              ExperienceOrbManager.removeStaleExperienceOrbs();
              GameTestHelpers.assertFalse(
                  helper,
                  "An orb should be removed once it reaches the stale age",
                  agingExperienceOrb.isAlive());
              GameTestHelpers.assertTrue(
                  helper, "A fresh orb should not be removed", freshExperienceOrb.isAlive());
              GameTestHelpers.killEntities(helper, List.of(freshExperienceOrb));
            })
        .thenSucceed();
  }

  public static void testDisabledStaleOrbRemovalKeepsOldOrbs(GameTestHelper helper) {
    ExperienceOrb staleExperienceOrb =
        spawnUnmergedExperienceOrb(
            helper, 9, ExperienceOrbConfig.staleOrbAgeSeconds * TICKS_PER_SECOND + 100);

    boolean originalRemoveStaleOrbs = ExperienceOrbConfig.removeStaleOrbs;
    try {
      ExperienceOrbConfig.removeStaleOrbs = false;
      runStaleOrbCheckInterval();
      GameTestHelpers.assertTrue(
          helper,
          "A stale orb should stay while remove_stale_orbs is disabled",
          staleExperienceOrb.isAlive());

      ExperienceOrbConfig.removeStaleOrbs = true;
      runStaleOrbCheckInterval();
      GameTestHelpers.assertFalse(
          helper,
          "A stale orb should be removed while remove_stale_orbs is enabled",
          staleExperienceOrb.isAlive());
    } finally {
      ExperienceOrbConfig.removeStaleOrbs = originalRemoveStaleOrbs;
    }
    helper.succeed();
  }

  public static void testMovePositionToLastDropMovesOrbOnlyWhenEnabled(GameTestHelper helper) {
    ExperienceOrb mergedExperienceOrb = createExperienceOrb(helper, 1);
    helper.getLevel().addFreshEntity(mergedExperienceOrb);
    Vec3 originalPosition = mergedExperienceOrb.position();
    spawnExperienceOrbAt(helper, 2, new Vec3(2.5, 2.0, 0.5));
    GameTestHelpers.assertEquals(
        helper,
        "A merged orb should stay in place by default",
        originalPosition,
        mergedExperienceOrb.position());

    boolean originalMovePositionToLastDrop = ExperienceOrbConfig.movePositionToLastDrop;
    Vec3 lastDropPosition;
    try {
      ExperienceOrbConfig.movePositionToLastDrop = true;
      lastDropPosition = spawnExperienceOrbAt(helper, 4, new Vec3(0.5, 1.2, 2.5));
    } finally {
      ExperienceOrbConfig.movePositionToLastDrop = originalMovePositionToLastDrop;
    }

    List<ExperienceOrb> experienceOrbs =
        GameTestHelpers.getLivingEntities(helper, ExperienceOrb.class);
    GameTestHelpers.assertEquals(
        helper, "All orbs should merge into one orb", 1, experienceOrbs.size());
    GameTestHelpers.assertEquals(
        helper, "No experience may be lost while moving", 7L, getTotalExperience(experienceOrbs));
    GameTestHelpers.assertTrue(
        helper,
        "An enabled move_position_to_last_drop should move the orb toward the last drop",
        GameTestHelpers.isNear(
            new Vec3(
                lastDropPosition.x,
                originalPosition.y + (lastDropPosition.y - originalPosition.y) / 4,
                lastDropPosition.z),
            mergedExperienceOrb.position()));
    GameTestHelpers.killEntities(helper, experienceOrbs);
    helper.succeed();
  }

  public static void testMergedOrbIsSentToClientsAgainOnlyWhenItGrows(GameTestHelper helper) {
    ExperienceOrb mergedExperienceOrb = createExperienceOrb(helper, 3);
    helper.getLevel().addFreshEntity(mergedExperienceOrb);
    Object originalTracker = GameTestHelpers.getClientTracker(helper, mergedExperienceOrb);
    GameTestHelpers.assertNotNull(helper, "The first orb should be tracked", originalTracker);

    spawnExperienceOrb(helper, 1);
    GameTestHelpers.assertTrue(
        helper,
        "An orb that keeps its size should not be sent again",
        GameTestHelpers.getClientTracker(helper, mergedExperienceOrb) == originalTracker);

    spawnExperienceOrb(helper, 3);
    Object trackerAfterGrowth = GameTestHelpers.getClientTracker(helper, mergedExperienceOrb);
    GameTestHelpers.assertNotNull(helper, "The grown orb should be tracked", trackerAfterGrowth);
    GameTestHelpers.assertFalse(
        helper, "A grown orb should be sent again", trackerAfterGrowth == originalTracker);
    GameTestHelpers.assertEquals(
        helper, "The grown orb should hold all experience", 7, mergedExperienceOrb.getValue());
    GameTestHelpers.killEntities(helper, List.of(mergedExperienceOrb));
    helper.succeed();
  }

  private static void runStaleOrbCheckInterval() {
    for (int tick = 0; tick < ExperienceOrbManager.STALE_ORB_CHECK_INTERVAL_TICKS; tick++) {
      ExperienceOrbManager.handleServerTick();
    }
  }

  private static long getTotalExperience(List<ExperienceOrb> experienceOrbs) {
    return experienceOrbs.stream().mapToLong(ExperienceOrbMergeTests::getTotalExperience).sum();
  }

  private static long getTotalExperience(ExperienceOrb experienceOrb) {
    int count = ((ExperienceOrbAccessor) experienceOrb).getCount();
    return (long) experienceOrb.getValue() * count;
  }

  private static ExperienceOrb spawnUnmergedExperienceOrb(
      GameTestHelper helper, int value, int tickCount) {
    int originalCollectRadius = ExperienceOrbConfig.collectRadius;
    try {
      ExperienceOrbConfig.collectRadius = 0;
      ExperienceOrb experienceOrb = createExperienceOrb(helper, value);
      experienceOrb.tickCount = tickCount;
      helper.getLevel().addFreshEntity(experienceOrb);
      return experienceOrb;
    } finally {
      ExperienceOrbConfig.collectRadius = originalCollectRadius;
    }
  }

  private static Vec3 spawnExperienceOrbAt(GameTestHelper helper, int value, Vec3 position) {
    ExperienceOrb experienceOrb = createExperienceOrb(helper, value);
    Vec3 absolutePosition = helper.absoluteVec(position);
    experienceOrb.setPos(absolutePosition);
    helper.getLevel().addFreshEntity(experienceOrb);
    return absolutePosition;
  }

  private static void spawnExperienceOrb(GameTestHelper helper, int value) {
    helper.getLevel().addFreshEntity(createExperienceOrb(helper, value));
  }

  private static ExperienceOrb createExperienceOrb(GameTestHelper helper, int value) {
    ServerLevel serverLevel = helper.getLevel();
    Vec3 position = helper.absoluteVec(new Vec3(1.5, 2.0, 1.5));
    return new ExperienceOrb(serverLevel, position.x, position.y, position.z, value);
  }
}
