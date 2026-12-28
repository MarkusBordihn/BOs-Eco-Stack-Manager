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

package de.markusbordihn.ecostackmanager.config;

import java.io.File;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.Set;
import java.util.stream.Collectors;

public class ItemEntityConfig extends Config {

  public static final String CONFIG_FILE_NAME = "item_entity.cfg";
  public static final String CONFIG_FILE_HEADER = "Item Entity Configuration";
  public static final int NEVER_DESPAWN_SECONDS = -1;
  public static final int VANILLA_DESPAWN_SECONDS = 300;

  private static final int TICKS_PER_SECOND = 20;

  // ItemEntity stores "Age" as a short and treats Short.MIN_VALUE as an unlimited lifetime.
  public static final int MAX_DESPAWN_SECONDS =
      (VANILLA_DESPAWN_SECONDS * TICKS_PER_SECOND - (Short.MIN_VALUE + 1)) / TICKS_PER_SECOND;

  public static List<ResourcePattern> allowList = List.of();
  public static List<ResourcePattern> denyList =
      ResourcePattern.parseAll(
          List.of(
              "minecraft:ancient_debris",
              "minecraft:beacon",
              "minecraft:diamond",
              "minecraft:diamond_block",
              "minecraft:dragon_egg",
              "minecraft:elytra",
              "minecraft:enchanted_golden_apple",
              "minecraft:nether_star",
              "minecraft:netherite_block",
              "minecraft:netherite_ingot",
              "minecraft:netherite_scrap",
              "minecraft:totem_of_undying"));
  public static List<ResourcePattern> dimensionDenyList = List.of();
  public static Map<ResourcePattern, Integer> despawnSeconds = Map.of();
  public static boolean protectDeathDrops = true;
  public static int deathDropDespawnSeconds = VANILLA_DESPAWN_SECONDS;

  public static int collectRadius = 3;
  public static int maxNumberOfItemsPerWorld = 256;
  public static int maxNumberOfItemsPerType = 128;
  public static int minimumRemovalAgeSeconds = 10;
  public static int restingMergeIntervalSeconds = 30;
  public static int maxStackSize = 64;
  public static boolean movePositionToLastDrop = false;
  public static boolean mergeParticles = true;
  public static boolean oversizedStacks = false;
  public static int maxOversizedCount = 4096;
  public static int verificationCycle = 64;

  private static final int VANILLA_MAX_STACK_SIZE = 64;
  private static final int MIN_OVERSIZED_COUNT = 64;
  private static final int MAX_OVERSIZED_COUNT = 100000;
  private static final int MAX_VERIFICATION_CYCLE = 1000;
  private static final int MAX_RESTING_MERGE_INTERVAL_SECONDS = 3600;

  public static void registerConfig() {
    registerConfigFile(CONFIG_FILE_NAME, CONFIG_FILE_HEADER);
    parseConfigFile();
  }

  public static void parseConfigFile() {
    File configFile = getConfigFile(CONFIG_FILE_NAME);
    Properties properties = readConfigFile(configFile);
    Properties unmodifiedProperties = (Properties) properties.clone();

    allowList = parseConfigValue(properties, "allow_list", allowList);
    denyList = parseConfigValue(properties, "deny_list", denyList);
    dimensionDenyList = parseConfigValue(properties, "dimension_deny_list", dimensionDenyList);
    despawnSeconds = parseDespawnSeconds(properties, "despawn_seconds", despawnSeconds);
    protectDeathDrops = parseConfigValue(properties, "protect_death_drops", protectDeathDrops);
    deathDropDespawnSeconds =
        validateDespawnSeconds(
            "death_drop_despawn_seconds",
            parseConfigValue(properties, "death_drop_despawn_seconds", deathDropDespawnSeconds),
            deathDropDespawnSeconds);

    collectRadius = validateAndParseRadius(properties, "collect_radius", collectRadius);
    maxNumberOfItemsPerWorld =
        parseIntInRange(
            properties,
            "max_number_of_items_per_world",
            maxNumberOfItemsPerWorld,
            0,
            Integer.MAX_VALUE);
    maxNumberOfItemsPerType =
        parseIntInRange(
            properties,
            "max_number_of_items_per_type",
            maxNumberOfItemsPerType,
            0,
            Integer.MAX_VALUE);
    minimumRemovalAgeSeconds =
        parseIntInRange(
            properties,
            "minimum_removal_age_seconds",
            minimumRemovalAgeSeconds,
            0,
            VANILLA_DESPAWN_SECONDS);
    restingMergeIntervalSeconds =
        parseIntInRange(
            properties,
            "resting_merge_interval_seconds",
            restingMergeIntervalSeconds,
            0,
            MAX_RESTING_MERGE_INTERVAL_SECONDS);
    maxStackSize =
        parseIntInRange(properties, "max_stack_size", maxStackSize, 1, VANILLA_MAX_STACK_SIZE);
    movePositionToLastDrop =
        parseConfigValue(properties, "move_position_to_last_drop", movePositionToLastDrop);
    mergeParticles = parseConfigValue(properties, "merge_particles", mergeParticles);
    oversizedStacks = parseConfigValue(properties, "oversized_stacks", oversizedStacks);
    maxOversizedCount =
        parseIntInRange(
            properties,
            "max_oversized_count",
            maxOversizedCount,
            MIN_OVERSIZED_COUNT,
            MAX_OVERSIZED_COUNT);
    verificationCycle =
        parseIntInRange(
            properties, "verification_cycle", verificationCycle, 1, MAX_VERIFICATION_CYCLE);

    updateConfigFileIfChanged(configFile, CONFIG_FILE_HEADER, properties, unmodifiedProperties);
  }

  static Map<ResourcePattern, Integer> parseDespawnSeconds(
      Properties properties, String key, Map<ResourcePattern, Integer> defaultValue) {
    Set<String> defaultEntries =
        defaultValue.entrySet().stream()
            .map(entry -> entry.getKey().entry() + '=' + entry.getValue())
            .collect(Collectors.toCollection(LinkedHashSet::new));
    Map<ResourcePattern, Integer> result = new LinkedHashMap<>();
    for (String entry : parseConfigValue(properties, key, defaultEntries)) {
      int separatorIndex = entry.lastIndexOf('=');
      if (separatorIndex <= 0) {
        log.warn("Ignoring {} entry '{}' without '=<seconds>'", key, entry);
        continue;
      }

      String secondsValue = entry.substring(separatorIndex + 1).trim();
      int seconds;
      try {
        seconds = Integer.parseInt(secondsValue);
      } catch (NumberFormatException e) {
        log.warn("Ignoring {} entry '{}' with invalid seconds '{}'", key, entry, secondsValue);
        continue;
      }
      if (seconds < NEVER_DESPAWN_SECONDS) {
        log.warn("Ignoring {} entry '{}' with negative seconds", key, entry);
        continue;
      }

      int validatedSeconds = validateDespawnSeconds(key, seconds, NEVER_DESPAWN_SECONDS);
      ResourcePattern.parse(entry.substring(0, separatorIndex).trim())
          .ifPresent(resourcePattern -> result.put(resourcePattern, validatedSeconds));
    }
    return Collections.unmodifiableMap(result);
  }

  private static int validateDespawnSeconds(String key, int seconds, int defaultValue) {
    if (seconds < NEVER_DESPAWN_SECONDS) {
      log.warn("Invalid {} value: {}. Using: {}", key, seconds, defaultValue);
      return defaultValue;
    }
    if (seconds > MAX_DESPAWN_SECONDS) {
      log.warn(
          "{} value too large ({}), capping at {} or use {} for never",
          key,
          seconds,
          MAX_DESPAWN_SECONDS,
          NEVER_DESPAWN_SECONDS);
      return MAX_DESPAWN_SECONDS;
    }
    return seconds;
  }
}
