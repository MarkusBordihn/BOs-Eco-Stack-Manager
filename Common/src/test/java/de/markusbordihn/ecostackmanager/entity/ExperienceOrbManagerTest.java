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

package de.markusbordihn.ecostackmanager.entity;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.withSettings;

import de.markusbordihn.ecostackmanager.Constants;
import de.markusbordihn.ecostackmanager.accessor.ExperienceOrbAccessor;
import de.markusbordihn.ecostackmanager.config.ExperienceOrbConfig;
import de.markusbordihn.ecostackmanager.config.ResourcePattern;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Consumer;
import java.util.stream.Stream;
import net.minecraft.SharedConstants;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.Bootstrap;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.level.Level;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.mockito.MockMakers;

class ExperienceOrbManagerTest {

  private static final AtomicInteger levelCounter = new AtomicInteger();

  @BeforeAll
  static void bootstrapMinecraft() {
    SharedConstants.tryDetectVersion();
    Bootstrap.bootStrap();
    Bootstrap.validate();
  }

  private static ServerLevel mockIsolatedLevel() {
    ResourceKey<Level> dimension =
        ResourceKey.create(
            Registries.DIMENSION,
            new ResourceLocation(
                Constants.MOD_ID, "test_orb_level_" + levelCounter.incrementAndGet()));
    ServerLevel level = mock(ServerLevel.class, withSettings().mockMaker(MockMakers.SUBCLASS));
    doReturn(dimension).when(level).dimension();
    return level;
  }

  private static boolean mergesWithFirstOrb(double firstX, double secondX) {
    ServerLevel level = mockIsolatedLevel();
    ExperienceOrb first = new TestExperienceOrb(level, 1, firstX, 3);
    ExperienceOrb second = new TestExperienceOrb(level, 2, secondX, 5);
    ExperienceOrbManager.handleExperienceOrbJoinWorldEvent(first, level);
    return ExperienceOrbManager.handleExperienceOrbJoinWorldEvent(second, level);
  }

  @Test
  @DisplayName("A merged orb holds the experience of both orbs")
  void mergedOrbHoldsBothValues() {
    ServerLevel level = mockIsolatedLevel();
    ExperienceOrb first = new TestExperienceOrb(level, 1, 0.0d, 3);
    ExperienceOrb second = new TestExperienceOrb(level, 2, 1.0d, 5);

    assertFalse(ExperienceOrbManager.handleExperienceOrbJoinWorldEvent(first, level));
    assertTrue(ExperienceOrbManager.handleExperienceOrbJoinWorldEvent(second, level));
    assertEquals(8, first.getValue());
    assertTrue(second.isRemoved());
  }

  @Test
  @DisplayName("A merged orb keeps the experience of orbs that hold a count above one")
  void mergedOrbKeepsTotalExperienceOfCountedOrbs() {
    ServerLevel level = mockIsolatedLevel();
    TestExperienceOrb first = new TestExperienceOrb(level, 1, 0.0d, 3);
    TestExperienceOrb second = new TestExperienceOrb(level, 2, 1.0d, 5);
    first.setCount(4);
    second.setCount(2);

    assertFalse(ExperienceOrbManager.handleExperienceOrbJoinWorldEvent(first, level));
    assertTrue(ExperienceOrbManager.handleExperienceOrbJoinWorldEvent(second, level));
    assertEquals(22, first.getValue());
    assertEquals(1, first.getCount());
    assertTrue(second.isRemoved());
  }

  @Test
  @DisplayName("An orb exactly at the collect radius merges")
  void orbAtRadiusBoundaryMerges() {
    int previousCollectRadius = ExperienceOrbConfig.collectRadius;
    ExperienceOrbConfig.collectRadius = 2;
    try {
      assertTrue(mergesWithFirstOrb(0.0d, 2.0d));
      assertTrue(mergesWithFirstOrb(0.0d, -2.0d));
    } finally {
      ExperienceOrbConfig.collectRadius = previousCollectRadius;
    }
  }

  @Test
  @DisplayName("An orb beyond the collect radius stays separate")
  void orbBeyondRadiusStaysSeparate() {
    int previousCollectRadius = ExperienceOrbConfig.collectRadius;
    ExperienceOrbConfig.collectRadius = 2;
    try {
      assertFalse(mergesWithFirstOrb(0.0d, 2.1d));
    } finally {
      ExperienceOrbConfig.collectRadius = previousCollectRadius;
    }
  }

  @Test
  @DisplayName("Negative coordinates use the same radius as positive ones")
  void negativeCoordinatesUseSameRadius() {
    int previousCollectRadius = ExperienceOrbConfig.collectRadius;
    ExperienceOrbConfig.collectRadius = 2;
    try {
      assertTrue(mergesWithFirstOrb(-2.5d, -0.6d));
      assertTrue(mergesWithFirstOrb(2.5d, 0.6d));
    } finally {
      ExperienceOrbConfig.collectRadius = previousCollectRadius;
    }
  }

  @Test
  @DisplayName("A merge up to the saved maximum of 32767 xp merges")
  void mergeUpToSavedMaximumMerges() {
    ServerLevel level = mockIsolatedLevel();
    ExperienceOrb first = new TestExperienceOrb(level, 1, 0.0d, Short.MAX_VALUE - 5);
    ExperienceOrb second = new TestExperienceOrb(level, 2, 1.0d, 5);

    assertFalse(ExperienceOrbManager.handleExperienceOrbJoinWorldEvent(first, level));
    assertTrue(ExperienceOrbManager.handleExperienceOrbJoinWorldEvent(second, level));
    assertEquals(Short.MAX_VALUE, first.getValue());
  }

  @Test
  @DisplayName("A merge above the saved maximum of 32767 xp keeps both orbs")
  void mergeAboveSavedMaximumKeepsBothOrbs() {
    ServerLevel level = mockIsolatedLevel();
    TestExperienceOrb first = new TestExperienceOrb(level, 1, 0.0d, Short.MAX_VALUE - 4);
    TestExperienceOrb second = new TestExperienceOrb(level, 2, 1.0d, 5);

    assertFalse(ExperienceOrbManager.handleExperienceOrbJoinWorldEvent(first, level));
    assertFalse(ExperienceOrbManager.handleExperienceOrbJoinWorldEvent(second, level));
    assertEquals(Short.MAX_VALUE - 4, first.getValue());
    assertFalse(second.isRemoved());
  }

  @Test
  @DisplayName("A merge above the saved maximum through the count keeps both orbs")
  void countedMergeAboveSavedMaximumKeepsBothOrbs() {
    ServerLevel level = mockIsolatedLevel();
    TestExperienceOrb first = new TestExperienceOrb(level, 1, 0.0d, 20000);
    TestExperienceOrb second = new TestExperienceOrb(level, 2, 1.0d, 10000);
    second.setCount(2);

    assertFalse(ExperienceOrbManager.handleExperienceOrbJoinWorldEvent(first, level));
    assertFalse(ExperienceOrbManager.handleExperienceOrbJoinWorldEvent(second, level));
    assertEquals(2, second.getCount());
    assertFalse(second.isRemoved());
  }

  @Test
  @DisplayName("A merged orb keeps the younger age so fresh experience does not despawn early")
  void mergedOrbKeepsYoungerAge() {
    ServerLevel level = mockIsolatedLevel();
    TestExperienceOrb first = new TestExperienceOrb(level, 1, 0.0d, 3);
    TestExperienceOrb second = new TestExperienceOrb(level, 2, 1.0d, 5);
    first.setAge(5000);
    second.setAge(20);

    ExperienceOrbManager.handleExperienceOrbJoinWorldEvent(first, level);
    assertTrue(ExperienceOrbManager.handleExperienceOrbJoinWorldEvent(second, level));
    assertEquals(20, first.getAge());
  }

  @Test
  @DisplayName("Orbs in a denied dimension are neither merged nor tracked")
  void deniedDimensionIsIgnored() {
    ServerLevel level = mockIsolatedLevel();
    List<ResourcePattern> previousDimensionDenyList = ExperienceOrbConfig.dimensionDenyList;
    ExperienceOrbConfig.dimensionDenyList =
        ResourcePattern.parseAll(List.of(Constants.MOD_ID + ":*"));
    try {
      ExperienceOrb first = new TestExperienceOrb(level, 1, 0.0d, 3);
      ExperienceOrb second = new TestExperienceOrb(level, 2, 1.0d, 5);

      assertFalse(ExperienceOrbManager.handleExperienceOrbJoinWorldEvent(first, level));
      assertFalse(ExperienceOrbManager.handleExperienceOrbJoinWorldEvent(second, level));
      assertEquals(0, ExperienceOrbManager.getTrackedExperienceOrbCount(level));
    } finally {
      ExperienceOrbConfig.dimensionDenyList = previousDimensionDenyList;
    }
  }

  @Test
  @DisplayName("Orbs are tracked for stale removal even with a collect radius of zero")
  void orbsAreTrackedWithoutMerging() {
    int previousCollectRadius = ExperienceOrbConfig.collectRadius;
    ExperienceOrbConfig.collectRadius = 0;
    try {
      ServerLevel level = mockIsolatedLevel();
      ExperienceOrbManager.handleExperienceOrbJoinWorldEvent(
          new TestExperienceOrb(level, 1, 0.0d, 3), level);

      assertEquals(1, ExperienceOrbManager.getTrackedExperienceOrbCount(level));
    } finally {
      ExperienceOrbConfig.collectRadius = previousCollectRadius;
    }
  }

  @Test
  @DisplayName("Only orbs older than the stale age are removed")
  void staleOrbsAreRemoved() {
    ServerLevel level = mockIsolatedLevel();
    ExperienceOrb staleOrb = new TestExperienceOrb(level, 1, 0.0d, 3);
    ExperienceOrb freshOrb = new TestExperienceOrb(level, 2, 100.0d, 5);
    staleOrb.tickCount = ExperienceOrbConfig.staleOrbAgeSeconds * 20;
    freshOrb.tickCount = ExperienceOrbConfig.staleOrbAgeSeconds * 20 - 1;
    ExperienceOrbManager.handleExperienceOrbJoinWorldEvent(staleOrb, level);
    ExperienceOrbManager.handleExperienceOrbJoinWorldEvent(freshOrb, level);

    assertEquals(1, ExperienceOrbManager.removeStaleExperienceOrbs());
    assertTrue(staleOrb.isRemoved());
    assertFalse(freshOrb.isRemoved());
  }

  @Test
  @DisplayName("Stopping the server clears all tracked orbs")
  void serverStoppingClearsTracking() {
    ServerLevel level = mockIsolatedLevel();
    ExperienceOrbManager.handleExperienceOrbJoinWorldEvent(
        new TestExperienceOrb(level, 1, 0.0d, 3), level);

    ExperienceOrbManager.handleServerStopping();

    assertEquals(0, ExperienceOrbManager.getTrackedExperienceOrbCount(level));
  }

  static Stream<Consumer<ExperienceOrb>> decorations() {
    return Stream.of(
        experienceOrb -> experienceOrb.setCustomName(Component.literal("Named")),
        experienceOrb -> experienceOrb.setInvulnerable(true),
        experienceOrb -> experienceOrb.setNoGravity(true));
  }

  @ParameterizedTest
  @MethodSource("decorations")
  @DisplayName("Decorative orbs are neither merged nor removed as stale")
  void decorativeOrbIsLeftAlone(Consumer<ExperienceOrb> decoration) {
    ServerLevel level = mockIsolatedLevel();
    ExperienceOrb laterDecoration = new TestExperienceOrb(level, 1, 0.0d, 3);
    ExperienceOrbManager.handleExperienceOrbJoinWorldEvent(laterDecoration, level);
    decoration.accept(laterDecoration);
    laterDecoration.tickCount = ExperienceOrbConfig.staleOrbAgeSeconds * 20;
    ExperienceOrb decorativeOrb = new TestExperienceOrb(level, 2, 1.0d, 0);
    decoration.accept(decorativeOrb);
    ExperienceOrb newOrb = new TestExperienceOrb(level, 3, 1.0d, 5);

    assertFalse(ExperienceOrbManager.handleExperienceOrbJoinWorldEvent(decorativeOrb, level));
    assertFalse(ExperienceOrbManager.handleExperienceOrbJoinWorldEvent(newOrb, level));
    ExperienceOrbManager.removeStaleExperienceOrbs();
    assertFalse(decorativeOrb.isRemoved());
    assertFalse(laterDecoration.isRemoved());
    assertEquals(3, laterDecoration.getValue());
  }

  private static final class TestExperienceOrb extends ExperienceOrb
      implements ExperienceOrbAccessor {

    private int value;
    private int count = 1;
    private int age;

    private TestExperienceOrb(ServerLevel level, int identifier, double x, int value) {
      super(level, x, 64.0d, 0.0d, value);
      this.value = value;
      this.setId(identifier);
    }

    @Override
    public int getValue() {
      return this.value;
    }

    @Override
    public void setValue(int value) {
      this.value = value;
    }

    @Override
    public int getCount() {
      return this.count;
    }

    @Override
    public void setCount(int count) {
      this.count = count;
    }

    @Override
    public int getAge() {
      return this.age;
    }

    @Override
    public void setAge(int age) {
      this.age = age;
    }
  }
}
