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
import java.util.List;
import java.util.Properties;

public class ExperienceOrbConfig extends Config {
  public static final String CONFIG_FILE_NAME = "experience_orb.cfg";
  public static final String CONFIG_FILE_HEADER = "Experience Orb Configuration";

  private static final int TICKS_PER_SECOND = 20;
  private static final int MAX_STALE_ORB_AGE_SECONDS = Integer.MAX_VALUE / TICKS_PER_SECOND;

  public static int collectRadius = 4;
  public static boolean movePositionToLastDrop = false;
  public static List<ResourcePattern> dimensionDenyList = List.of();
  public static boolean removeStaleOrbs = true;
  public static int staleOrbAgeSeconds = 6000;

  public static void registerConfig() {
    registerConfigFile(CONFIG_FILE_NAME, CONFIG_FILE_HEADER);
    parseConfigFile();
  }

  public static void parseConfigFile() {
    File configFile = getConfigFile(CONFIG_FILE_NAME);
    Properties properties = readConfigFile(configFile);
    Properties unmodifiedProperties = (Properties) properties.clone();

    collectRadius = validateAndParseRadius(properties, "collect_radius", collectRadius);
    movePositionToLastDrop =
        parseConfigValue(properties, "move_position_to_last_drop", movePositionToLastDrop);
    dimensionDenyList = parseConfigValue(properties, "dimension_deny_list", dimensionDenyList);
    removeStaleOrbs = parseConfigValue(properties, "remove_stale_orbs", removeStaleOrbs);
    staleOrbAgeSeconds =
        validateAndParseStaleOrbAge(properties, "stale_orb_age_seconds", staleOrbAgeSeconds);

    updateConfigFileIfChanged(configFile, CONFIG_FILE_HEADER, properties, unmodifiedProperties);
  }

  private static int validateAndParseStaleOrbAge(
      Properties properties, String key, int defaultValue) {
    int value = parseConfigValue(properties, key, defaultValue);
    if (value < ItemEntityConfig.VANILLA_DESPAWN_SECONDS) {
      log.warn(
          "Invalid {} value: {}. Using vanilla despawn time: {}",
          key,
          value,
          ItemEntityConfig.VANILLA_DESPAWN_SECONDS);
      return ItemEntityConfig.VANILLA_DESPAWN_SECONDS;
    }
    return Math.min(value, MAX_STALE_ORB_AGE_SECONDS);
  }
}
