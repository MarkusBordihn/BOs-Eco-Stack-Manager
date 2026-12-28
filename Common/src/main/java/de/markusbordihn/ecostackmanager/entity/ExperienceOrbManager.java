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

package de.markusbordihn.ecostackmanager.entity;

import de.markusbordihn.ecostackmanager.Constants;
import de.markusbordihn.ecostackmanager.accessor.ExperienceOrbAccessor;
import de.markusbordihn.ecostackmanager.config.ExperienceOrbConfig;
import de.markusbordihn.ecostackmanager.config.ResourcePattern;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.ExperienceOrb;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

public class ExperienceOrbManager {

  private static final Logger log = LogManager.getLogger(Constants.LOG_NAME);

  // Vanilla ExperienceOrb#addAdditionalSaveData stores "Value" as a short, larger values wrap.
  private static final int MAX_SAVED_EXPERIENCE_VALUE = Short.MAX_VALUE;

  public static final int STALE_ORB_CHECK_INTERVAL_TICKS = 200;
  private static final int TICKS_PER_SECOND = 20;
  private static final int REMOVED_ORB_CLEANUP_INTERVAL = 50;

  private static final Map<String, Set<ExperienceOrb>> levelExperienceOrbMap =
      new ConcurrentHashMap<>();

  private static int ticksSinceStaleOrbCheck = 0;

  private ExperienceOrbManager() {}

  public static void handleServerStopping() {
    levelExperienceOrbMap.clear();
    ticksSinceStaleOrbCheck = 0;
  }

  public static void handleServerTick() {
    if (++ticksSinceStaleOrbCheck < STALE_ORB_CHECK_INTERVAL_TICKS) {
      return;
    }

    ticksSinceStaleOrbCheck = 0;
    if (ExperienceOrbConfig.removeStaleOrbs) {
      removeStaleExperienceOrbs();
    }
  }

  public static int removeStaleExperienceOrbs() {
    cleanupRemovedExperienceOrbs();
    List<ExperienceOrb> staleExperienceOrbs = new ArrayList<>();
    for (Set<ExperienceOrb> experienceOrbs : levelExperienceOrbMap.values()) {
      for (ExperienceOrb experienceOrb : experienceOrbs) {
        if (isStale(experienceOrb)) {
          staleExperienceOrbs.add(experienceOrb);
        }
      }
    }

    for (ExperienceOrb staleExperienceOrb : staleExperienceOrbs) {
      log.debug(
          "[Removed Stale Experience Orb] {} with {} xp after {} ticks.",
          staleExperienceOrb,
          staleExperienceOrb.getValue(),
          staleExperienceOrb.tickCount);
      staleExperienceOrb.discard();
    }
    return staleExperienceOrbs.size();
  }

  // Entity#tickCount is not saved, so the stale age restarts after a chunk reload.
  private static boolean isStale(ExperienceOrb experienceOrb) {
    return experienceOrb.tickCount >= ExperienceOrbConfig.staleOrbAgeSeconds * TICKS_PER_SECOND
        && !DropProtection.isDecoration(experienceOrb);
  }

  public static int getTrackedExperienceOrbCount(ServerLevel serverLevel) {
    Set<ExperienceOrb> experienceOrbs =
        levelExperienceOrbMap.get(serverLevel.dimension().location().toString());
    return experienceOrbs == null ? 0 : experienceOrbs.size();
  }

  public static boolean handleExperienceOrbJoinWorldEvent(
      ExperienceOrb experienceOrb, ServerLevel serverLevel) {
    if (experienceOrb.isRemoved() || DropProtection.isDecoration(experienceOrb)) {
      return false;
    }

    String levelName = serverLevel.dimension().location().toString();
    if (ResourcePattern.matchesAny(ExperienceOrbConfig.dimensionDenyList, levelName)) {
      return false;
    }

    if (experienceOrb.getValue() <= 0) {
      log.debug(
          "[Removed Ghost Experience Orb] {} with {} xp from {}.",
          experienceOrb,
          experienceOrb.getValue(),
          levelName);
      experienceOrb.discard();
      return true;
    }

    log.debug(
        "Experience Orb {} with {} xp joined {}.",
        experienceOrb,
        experienceOrb.getValue(),
        levelName);

    if (ExperienceOrbConfig.collectRadius > 0) {
      return handleExperienceOrbMerge(experienceOrb, levelName);
    }

    trackExperienceOrb(experienceOrb, levelName);
    return false;
  }

  public static void handleExperienceOrbLeaveWorldEvent(
      ExperienceOrb experienceOrb, ServerLevel serverLevel) {
    String levelName = serverLevel.dimension().location().toString();
    log.debug(
        "Experience Orb {} with {} xp left {}.",
        experienceOrb,
        experienceOrb.getValue(),
        levelName);

    Set<ExperienceOrb> experienceOrbWorldEntities = levelExperienceOrbMap.get(levelName);
    if (experienceOrbWorldEntities != null) {
      experienceOrbWorldEntities.remove(experienceOrb);
    }
  }

  private static boolean handleExperienceOrbMerge(ExperienceOrb experienceOrb, String levelName) {
    Set<ExperienceOrb> experienceOrbWorldEntities = levelExperienceOrbMap.get(levelName);
    if (experienceOrbWorldEntities != null) {
      for (ExperienceOrb existingExperienceOrb : experienceOrbWorldEntities) {
        if (shouldMerge(experienceOrb, existingExperienceOrb)
            && mergeExperienceOrbs(experienceOrb, existingExperienceOrb)) {
          return true;
        }
      }
    }

    trackExperienceOrb(experienceOrb, levelName);
    return false;
  }

  private static void trackExperienceOrb(ExperienceOrb experienceOrb, String levelName) {
    Set<ExperienceOrb> experienceOrbWorldEntities =
        levelExperienceOrbMap.computeIfAbsent(levelName, worldName -> new LinkedHashSet<>());
    experienceOrbWorldEntities.add(experienceOrb);

    if (experienceOrbWorldEntities.size() % REMOVED_ORB_CLEANUP_INTERVAL == 0) {
      cleanupRemovedExperienceOrbs();
    }
  }

  private static void cleanupRemovedExperienceOrbs() {
    for (Set<ExperienceOrb> experienceOrbs : levelExperienceOrbMap.values()) {
      experienceOrbs.removeIf(ExperienceOrb::isRemoved);
    }

    levelExperienceOrbMap.entrySet().removeIf(entry -> entry.getValue().isEmpty());
  }

  private static boolean shouldMerge(
      final ExperienceOrb experienceOrb, final ExperienceOrb existingExperienceOrb) {
    double collectRadius = ExperienceOrbConfig.collectRadius;
    return experienceOrb.getId() != existingExperienceOrb.getId()
        && !existingExperienceOrb.isRemoved()
        && Math.abs(existingExperienceOrb.getX() - experienceOrb.getX()) <= collectRadius
        && Math.abs(existingExperienceOrb.getY() - experienceOrb.getY()) <= collectRadius
        && Math.abs(existingExperienceOrb.getZ() - experienceOrb.getZ()) <= collectRadius
        && !DropProtection.isDecoration(existingExperienceOrb);
  }

  private static boolean mergeExperienceOrbs(
      ExperienceOrb experienceOrb, ExperienceOrb existingExperienceOrb) {
    long newExperienceValue =
        getTotalExperienceValue(existingExperienceOrb) + getTotalExperienceValue(experienceOrb);
    if (newExperienceValue > MAX_SAVED_EXPERIENCE_VALUE) {
      log.debug(
          "[Skip Experience Orb Merge] {} with {} would exceed {} xp.",
          experienceOrb,
          existingExperienceOrb,
          MAX_SAVED_EXPERIENCE_VALUE);
      return false;
    }

    log.debug(
        "[Merging Experience Orb] {} with {} and {} xp.",
        experienceOrb,
        existingExperienceOrb,
        newExperienceValue);
    int previousIcon = existingExperienceOrb.getIcon();
    ExperienceOrbAccessor existingExperienceOrbAccessor =
        (ExperienceOrbAccessor) existingExperienceOrb;
    existingExperienceOrbAccessor.setValue((int) newExperienceValue);
    existingExperienceOrbAccessor.setCount(1);
    existingExperienceOrbAccessor.setAge(
        Math.min(
            existingExperienceOrbAccessor.getAge(),
            ((ExperienceOrbAccessor) experienceOrb).getAge()));
    experienceOrb.getTags().forEach(existingExperienceOrb::addTag);
    experienceOrb.discard();

    if (ExperienceOrbConfig.movePositionToLastDrop) {
      existingExperienceOrb.moveTo(
          experienceOrb.getX(),
          existingExperienceOrb.getY() + ((experienceOrb.getY() - existingExperienceOrb.getY()) / 4),
          experienceOrb.getZ());
    }

    if (existingExperienceOrb.getIcon() != previousIcon) {
      resendSpawnPacketWithNewValue(existingExperienceOrb);
    }

    return true;
  }

  private static void resendSpawnPacketWithNewValue(ExperienceOrb experienceOrb) {
    // ChunkMap#addEntity throws if an orb whose chunk is not active yet gets tracked a second time.
    if (experienceOrb.level() instanceof ServerLevel serverLevel
        && serverLevel.getEntity(experienceOrb.getId()) == experienceOrb) {
      serverLevel.getChunkSource().removeEntity(experienceOrb);
      serverLevel.getChunkSource().addEntity(experienceOrb);
    }
  }

  // Vanilla ExperienceOrb#playerTouch grants the value once per count, so merge value * count.
  private static long getTotalExperienceValue(ExperienceOrb experienceOrb) {
    return (long) experienceOrb.getValue() * ((ExperienceOrbAccessor) experienceOrb).getCount();
  }
}
