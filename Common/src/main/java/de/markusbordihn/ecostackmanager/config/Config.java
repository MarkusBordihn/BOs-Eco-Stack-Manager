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

import de.markusbordihn.ecostackmanager.Constants;
import java.io.File;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Properties;
import java.util.Set;
import java.util.function.Predicate;
import java.util.stream.Collectors;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

public class Config {
  protected static final Logger log = LogManager.getLogger(Constants.LOG_NAME);
  protected static final int MAX_COLLECT_RADIUS = 64;
  private static final String LOG_PREFIX = "[Config]";

  private static Path configPath =
      Paths.get("").toAbsolutePath().resolve("config").resolve(Constants.MOD_ID);

  public static void register() {
    if (Constants.GAME_DIR != null) {
      configPath = Constants.GAME_DIR.toPath().resolve("config").resolve(Constants.MOD_ID);
      log.info("{} Updated configuration path to {}", LOG_PREFIX, configPath);
    }

    if (!configPath.toFile().exists()) {
      log.info("{} Creating configuration folder {}", LOG_PREFIX, getConfigDirectory());
    }

    ExperienceOrbConfig.registerConfig();
    ItemEntityConfig.registerConfig();
    CommandConfig.registerConfig();
  }

  public static void reload() {
    ExperienceOrbConfig.parseConfigFile();
    ItemEntityConfig.parseConfigFile();
    CommandConfig.parseConfigFile();
  }

  public static void registerConfigFile(
      final String configFileName, final String configFileHeader) {
    File configFile = getConfigFile(configFileName.trim());
    if (configFile != null && !configFile.exists()) {
      createConfigFile(configFile, configFileHeader.trim());
    }
  }

  public static Properties readConfigFile(final File configFile) {
    Properties properties = new Properties();
    try (var reader = Files.newBufferedReader(configFile.toPath(), StandardCharsets.ISO_8859_1)) {
      properties.load(reader);
    } catch (Exception e) {
      log.error("{} Failed to read configuration file {}: {}", LOG_PREFIX, configFile, e);
    }
    return properties;
  }

  public static void createConfigFile(final File configFile, final String header) {
    Properties properties = new Properties();
    log.info("{} Creating configuration file {}", LOG_PREFIX, configFile);
    writeConfigFile(configFile, properties, header);
  }

  // Properties#store(OutputStream) writes ISO-8859-1 with unicode escapes, matching readConfigFile.
  private static void writeConfigFile(File configFile, Properties properties, String header) {
    try (OutputStream outputStream = Files.newOutputStream(configFile.toPath())) {
      properties.store(outputStream, header.trim());
    } catch (Exception e) {
      log.error("{} Failed to write configuration file {}", LOG_PREFIX, configFile, e);
    }
  }

  public static File getConfigFile(final String configFileName) {
    Path path = getConfigDirectory();
    if (path != null) {
      return path.resolve(configFileName).toFile();
    }
    return null;
  }

  private static Path getConfigDirectory() {
    Path resultPath = null;
    try {
      resultPath = Files.createDirectories(configPath);
    } catch (Exception e) {
      log.error("{} Failed to create configuration folder {}: {}", LOG_PREFIX, configPath, e);
    }
    return resultPath;
  }

  public static void updateConfigFileIfChanged(
      File configFile,
      String configFileHeader,
      Properties properties,
      Properties unmodifiedProperties) {
    if (!properties.equals(unmodifiedProperties)) {
      log.info(
          "{} Updating configuration file {} {}: {}",
          LOG_PREFIX,
          configFile,
          configFileHeader,
          properties);
      writeConfigFile(configFile, properties, configFileHeader);
    } else {
      log.info("{} {} is up to date: {}", LOG_PREFIX, configFileHeader, properties);
    }
  }

  protected static int parseConfigValue(
      final Properties properties, final String key, final int defaultValue) {
    if (!properties.containsKey(key)) {
      properties.setProperty(key, Integer.toString(defaultValue));
      return defaultValue;
    }

    String value = properties.getProperty(key).trim();
    try {
      return Integer.parseInt(value);
    } catch (NumberFormatException e) {
      log.error(
          "{} Invalid Integer value '{}' for key {}, using {}",
          LOG_PREFIX,
          value,
          key,
          defaultValue);
      return defaultValue;
    }
  }

  protected static boolean parseConfigValue(
      final Properties properties, final String key, final boolean defaultValue) {
    if (!properties.containsKey(key)) {
      properties.setProperty(key, Boolean.toString(defaultValue));
      return defaultValue;
    }

    String value = properties.getProperty(key).trim();
    if (value.equalsIgnoreCase("true") || value.equalsIgnoreCase("false")) {
      return Boolean.parseBoolean(value);
    }
    log.error(
        "{} Invalid Boolean value '{}' for key {}, using {}", LOG_PREFIX, value, key, defaultValue);
    return defaultValue;
  }

  protected static Set<String> parseConfigValue(
      final Properties properties, final String key, final Set<String> defaultValue) {
    if (!properties.containsKey(key)) {
      properties.setProperty(key, String.join(",", defaultValue));
      return defaultValue;
    }

    return Arrays.stream(properties.getProperty(key).split(","))
        .map(String::trim)
        .filter(Predicate.not(String::isEmpty))
        .collect(
            Collectors.collectingAndThen(
                Collectors.toCollection(LinkedHashSet::new), Collections::unmodifiableSet));
  }

  protected static List<ResourcePattern> parseConfigValue(
      final Properties properties, final String key, final List<ResourcePattern> defaultValue) {
    Set<String> defaultEntries =
        defaultValue.stream()
            .map(ResourcePattern::entry)
            .collect(Collectors.toCollection(LinkedHashSet::new));
    return ResourcePattern.parseAll(parseConfigValue(properties, key, defaultEntries));
  }

  protected static int validateAndParseRadius(
      final Properties properties, final String key, final int defaultValue) {
    return parseIntInRange(properties, key, defaultValue, 0, MAX_COLLECT_RADIUS);
  }

  protected static int parseIntInRange(
      Properties properties, String key, int defaultValue, int minValue, int maxValue) {
    int value = parseConfigValue(properties, key, defaultValue);
    if (value < minValue) {
      log.warn("{} Invalid {} value: {}. Using: {}", LOG_PREFIX, key, value, defaultValue);
      return defaultValue;
    }
    if (value > maxValue) {
      log.warn("{} {} value too large ({}), capping at {}", LOG_PREFIX, key, value, maxValue);
      return maxValue;
    }
    return value;
  }
}
