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

package de.markusbordihn.ecostackmanager.config;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

import java.io.IOException;
import java.lang.reflect.Field;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.Set;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ConfigTest {

  private static final String KEY = "test_key";

  @Test
  @DisplayName("List entries are trimmed and empty entries are skipped")
  void listEntriesAreTrimmed() {
    Properties properties = createProperties(" minecraft:dirt ,, minecraft:stone ");

    Set<String> result = Config.parseConfigValue(properties, KEY, Set.of("minecraft:diamond"));

    assertEquals(Set.of("minecraft:dirt", "minecraft:stone"), result);
  }

  @Test
  @DisplayName("Duplicate list entries keep the configured list")
  void duplicateListEntriesAreTolerated() {
    Properties properties = createProperties("minecraft:dirt,minecraft:dirt");

    Set<String> result = Config.parseConfigValue(properties, KEY, Set.of("minecraft:diamond"));

    assertEquals(Set.of("minecraft:dirt"), result);
    assertEquals("minecraft:dirt,minecraft:dirt", properties.getProperty(KEY));
  }

  @Test
  @DisplayName("Invalid integer falls back to the default but stays in the file")
  void invalidIntegerIsNotOverwritten() {
    Properties properties = createProperties("12a");

    assertEquals(7, Config.parseConfigValue(properties, KEY, 7));
    assertEquals("12a", properties.getProperty(KEY));
  }

  @Test
  @DisplayName("Invalid boolean falls back to the default but stays in the file")
  void invalidBooleanIsNotOverwritten() {
    Properties properties = createProperties("yes");

    assertEquals(true, Config.parseConfigValue(properties, KEY, true));
    assertEquals("yes", properties.getProperty(KEY));
  }

  @Test
  @DisplayName("Missing key writes the default")
  void missingKeyWritesDefault() {
    Properties properties = new Properties();

    assertFalse(Config.parseConfigValue(properties, KEY, false));
    assertEquals("false", properties.getProperty(KEY));
  }

  @Test
  @DisplayName("Negative radius falls back to the default")
  void negativeRadiusUsesDefault() {
    assertEquals(4, Config.validateAndParseRadius(createProperties("-1"), KEY, 4));
  }

  @Test
  @DisplayName("Oversized radius is capped")
  void oversizedRadiusIsCapped() {
    assertEquals(
        Config.MAX_COLLECT_RADIUS,
        Config.validateAndParseRadius(createProperties("1000"), KEY, 4));
  }

  @Test
  @DisplayName("Permission level outside 0 to 4 falls back to the default")
  void invalidPermissionLevelUsesDefault() {
    assertEquals(2, CommandConfig.validateAndParsePermissionLevel(createProperties("5"), KEY, 2));
    assertEquals(2, CommandConfig.validateAndParsePermissionLevel(createProperties("-1"), KEY, 2));
    assertEquals(0, CommandConfig.validateAndParsePermissionLevel(createProperties("0"), KEY, 2));
    assertEquals(4, CommandConfig.validateAndParsePermissionLevel(createProperties("4"), KEY, 2));
  }

  @Test
  @DisplayName("The last of two despawn entries for the same item wins")
  void lastDuplicateDespawnEntryWins() {
    Properties properties = createProperties("minecraft:dirt=60,minecraft:dirt=600");

    Map<ResourcePattern, Integer> result =
        ItemEntityConfig.parseDespawnSeconds(properties, KEY, Map.of());

    assertEquals(List.of(600), List.copyOf(result.values()));
  }

  @Test
  @DisplayName("A 2.0.0 item configuration keeps its limits and gets the new options added")
  void olderItemConfigKeepsItsLimits(@TempDir Path directory) throws Exception {
    Field configPath = Config.class.getDeclaredField("configPath");
    configPath.setAccessible(true);
    Object previousConfigPath = configPath.get(null);
    int previousWorldLimit = ItemEntityConfig.maxNumberOfItemsPerWorld;
    int previousTypeLimit = ItemEntityConfig.maxNumberOfItemsPerType;
    int previousMinimumRemovalAge = ItemEntityConfig.minimumRemovalAgeSeconds;
    int previousRestingMergeInterval = ItemEntityConfig.restingMergeIntervalSeconds;
    Path configFile = directory.resolve(ItemEntityConfig.CONFIG_FILE_NAME);
    Files.writeString(
        configFile, "max_number_of_items_per_world=128\nmax_number_of_items_per_type=32\n");
    try {
      configPath.set(null, directory);
      ItemEntityConfig.parseConfigFile();

      assertEquals(128, ItemEntityConfig.maxNumberOfItemsPerWorld);
      assertEquals(32, ItemEntityConfig.maxNumberOfItemsPerType);
      Properties updatedProperties = Config.readConfigFile(configFile.toFile());
      assertEquals("10", updatedProperties.getProperty("minimum_removal_age_seconds"));
      assertEquals("30", updatedProperties.getProperty("resting_merge_interval_seconds"));
      assertEquals("true", updatedProperties.getProperty("merge_particles"));

      Files.writeString(
          configFile, "minimum_removal_age_seconds=45\nresting_merge_interval_seconds=0\n");
      ItemEntityConfig.parseConfigFile();
      assertEquals(45, ItemEntityConfig.minimumRemovalAgeSeconds);
      assertEquals(0, ItemEntityConfig.restingMergeIntervalSeconds);
    } finally {
      configPath.set(null, previousConfigPath);
      ItemEntityConfig.maxNumberOfItemsPerWorld = previousWorldLimit;
      ItemEntityConfig.maxNumberOfItemsPerType = previousTypeLimit;
      ItemEntityConfig.minimumRemovalAgeSeconds = previousMinimumRemovalAge;
      ItemEntityConfig.restingMergeIntervalSeconds = previousRestingMergeInterval;
    }
  }

  @Test
  @DisplayName("A configuration file saved in a legacy encoding keeps its entries")
  void legacyEncodedConfigFileKeepsItsEntries(@TempDir Path directory) throws IOException {
    Path configFile = directory.resolve("item_entity.cfg");
    Files.write(
        configFile,
        "# K\u00e4se\ndeny_list=minecraft:dirt\n".getBytes(StandardCharsets.ISO_8859_1));

    Properties properties = Config.readConfigFile(configFile.toFile());

    assertEquals("minecraft:dirt", properties.getProperty("deny_list"));
  }

  @Test
  @DisplayName("Values outside ISO-8859-1 survive writing and reading the configuration file")
  void nonLatinValuesSurviveWriteAndRead(@TempDir Path directory) {
    Path configFile = directory.resolve("item_entity.cfg");

    Config.updateConfigFileIfChanged(
        configFile.toFile(), "Header", createProperties("Käse ☃"), new Properties());

    assertEquals(
        "Käse ☃", Config.readConfigFile(configFile.toFile()).getProperty(KEY));
  }

  private static Properties createProperties(String value) {
    Properties properties = new Properties();
    properties.setProperty(KEY, value);
    return properties;
  }
}
