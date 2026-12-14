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
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Map;
import java.util.Properties;
import net.minecraft.SharedConstants;
import net.minecraft.server.Bootstrap;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class ResourcePatternTest {

  @BeforeAll
  static void bootstrapMinecraft() {
    SharedConstants.tryDetectVersion();
    Bootstrap.bootStrap();
    Bootstrap.validate();
  }

  @Test
  @DisplayName("Names without namespace are normalized to minecraft")
  void nameWithoutNamespaceIsNormalized() {
    ResourcePattern resourcePattern = ResourcePattern.parse("dirt").orElseThrow();

    assertEquals(ResourcePattern.Kind.NAME, resourcePattern.kind());
    assertEquals("minecraft:dirt", resourcePattern.entry());
    assertTrue(ResourcePattern.matchesAny(List.of(resourcePattern), "minecraft:dirt"));
  }

  @Test
  @DisplayName("A namespace wildcard matches only names of that namespace")
  void namespaceWildcardMatchesNamespace() {
    List<ResourcePattern> resourcePatterns = ResourcePattern.parseAll(List.of("create:*"));

    assertTrue(ResourcePattern.matchesAny(resourcePatterns, "create:brass_ingot"));
    assertFalse(ResourcePattern.matchesAny(resourcePatterns, "createaddition:wire"));
    assertFalse(ResourcePattern.matchesAny(resourcePatterns, "minecraft:create"));
  }

  @Test
  @DisplayName("An item tag keeps its entry and does not match by name")
  void itemTagKeepsEntry() {
    ResourcePattern resourcePattern = ResourcePattern.parse("#minecraft:logs").orElseThrow();

    assertEquals(ResourcePattern.Kind.ITEM_TAG, resourcePattern.kind());
    assertEquals("#minecraft:logs", resourcePattern.entry());
    assertFalse(ResourcePattern.matchesAny(List.of(resourcePattern), "minecraft:logs"));
  }

  @Test
  @DisplayName("Invalid entries are skipped")
  void invalidEntriesAreSkipped() {
    List<ResourcePattern> resourcePatterns =
        ResourcePattern.parseAll(List.of("Not Valid", ":*", "#Bad Tag", "minecraft:stone"));

    assertEquals(1, resourcePatterns.size());
    assertEquals("minecraft:stone", resourcePatterns.get(0).entry());
  }

  @Test
  @DisplayName("Despawn entries parse name, tag and wildcard with their seconds")
  void despawnEntriesAreParsed() {
    Properties properties = new Properties();
    properties.setProperty(
        "despawn_seconds", "minecraft:cobblestone=60, #minecraft:logs=-1, create:*=900");

    Map<ResourcePattern, Integer> despawnSeconds =
        ItemEntityConfig.parseDespawnSeconds(properties, "despawn_seconds", Map.of());

    assertEquals(60, despawnSeconds.get(ResourcePattern.parse("minecraft:cobblestone").get()));
    assertEquals(-1, despawnSeconds.get(ResourcePattern.parse("#minecraft:logs").get()));
    assertEquals(900, despawnSeconds.get(ResourcePattern.parse("create:*").get()));
  }

  @Test
  @DisplayName("Invalid despawn entries are skipped and too long times are capped")
  void invalidDespawnEntriesAreSkipped() {
    Properties properties = new Properties();
    properties.setProperty(
        "despawn_seconds",
        "minecraft:dirt, minecraft:sand=abc, minecraft:stone=-5, minecraft:gravel=99999");

    Map<ResourcePattern, Integer> despawnSeconds =
        ItemEntityConfig.parseDespawnSeconds(properties, "despawn_seconds", Map.of());

    assertEquals(1, despawnSeconds.size());
    assertEquals(
        ItemEntityConfig.MAX_DESPAWN_SECONDS,
        despawnSeconds.get(ResourcePattern.parse("minecraft:gravel").get()));
  }
}
