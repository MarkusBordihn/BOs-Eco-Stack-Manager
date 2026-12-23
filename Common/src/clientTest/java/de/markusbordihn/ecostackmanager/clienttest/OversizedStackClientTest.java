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

package de.markusbordihn.ecostackmanager.clienttest;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import de.markusbordihn.clientruntimeinterfacetoolkit.testrunner.FileOverride;
import de.markusbordihn.clientruntimeinterfacetoolkit.testrunner.GameClientBuilder;
import de.markusbordihn.clientruntimeinterfacetoolkit.testrunner.GameClientExtension;
import de.markusbordihn.clientruntimeinterfacetoolkit.testrunner.GameLog;
import de.markusbordihn.clientruntimeinterfacetoolkit.testrunner.Until;
import de.markusbordihn.clientruntimeinterfacetoolkit.testrunner.data.EntitySpawn;
import de.markusbordihn.clientruntimeinterfacetoolkit.testrunner.data.Parameters;
import de.markusbordihn.clientruntimeinterfacetoolkit.testrunner.data.api.Entity;
import de.markusbordihn.clientruntimeinterfacetoolkit.testrunner.data.api.Position;
import de.markusbordihn.clientruntimeinterfacetoolkit.testrunner.transport.CommandFailedException;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

class OversizedStackClientTest {

  private static final String SUITE_NAME = "Eco Stack Manager";
  private static final Path ITEM_ENTITY_CONFIG = Path.of("eco_stack_manager", "item_entity.cfg");
  private static final String OVERSIZED_STACKS_KEY = "oversized_stacks=";
  private static final Pattern RELOAD_ADMIN_ECHO =
      Pattern.compile(Pattern.quote(": Reloaded the Eco Stack Manager configuration.]"));
  private static final Duration PICKUP_TIMEOUT = Duration.ofSeconds(60);
  private static final Duration CHUNK_UNLOAD_TIMEOUT = Duration.ofSeconds(60);
  private static final String DIORITE = "minecraft:diorite";
  private static final String CALCITE = "minecraft:calcite";
  // PickupDelay 32767 marks a display item, which Eco Stack Manager leaves alone.
  private static final String UNPICKABLE_ANDESITE_NBT =
      "{Item:{id:\"minecraft:andesite\",Count:64b},PickupDelay:32000}";
  private static final String UNPICKABLE_GRANITE_NBT =
      "{Item:{id:\"minecraft:granite\",Count:64b},PickupDelay:32000}";
  private static final String DELAYED_DIORITE_NBT =
      "{Item:{id:\"minecraft:diorite\",Count:64b},PickupDelay:100}";
  private static final String DELAYED_CALCITE_NBT =
      "{Item:{id:\"minecraft:calcite\",Count:64b},PickupDelay:200}";
  private static final String LOADED_ENTITY_FEEDBACK = "[CHAT] Nothing changed";
  private static final String MISSING_ENTITY_FEEDBACK = "[CHAT] No entity was found";
  private static final Pattern ENTITY_FEEDBACK =
      Pattern.compile(
          Pattern.quote(LOADED_ENTITY_FEEDBACK) + "|" + Pattern.quote(MISSING_ENTITY_FEEDBACK));
  private static final String AREA_NOT_LOADED = "The area is not loaded";
  private static final double TEST_AREA_SPACING = 48.0d;
  private static final double CHUNK_UNLOAD_DISTANCE = 1024.0d;
  private static final double PILE_DISTANCE = 4.0d;
  private static final long ITEM_SEARCH_RADIUS = 12L;
  private static final long SETTLE_TICKS = 20L;

  @RegisterExtension
  static final GameClientExtension client =
      GameClientExtension.shared(OversizedStackClientTest::configureLaunch);

  private FileOverride itemEntityConfig;

  private static GameClientBuilder configureLaunch(GameClientBuilder builder) {
    return builder
        .withSuiteName(SUITE_NAME)
        .withAllowedCommands("eco_stack_manager", "data", UntaggedDrops.SUMMON_COMMAND)
        .withWorld();
  }

  private static void reloadConfiguration() {
    GameLog.Mark reloadStart = client.gameLog().mark();
    assertTrue(client.runCommand("eco_stack_manager reload").sent());
    client.awaitLogLine(reloadStart, RELOAD_ADMIN_ECHO);
  }

  private void setOversizedStacks(boolean enabled) {
    Path configFile = client.configDirectory().resolve(ITEM_ENTITY_CONFIG);
    String configWithoutOversizedStacks;
    try {
      configWithoutOversizedStacks =
          Files.readAllLines(configFile, StandardCharsets.ISO_8859_1).stream()
              .filter(line -> !line.startsWith(OVERSIZED_STACKS_KEY))
              .collect(Collectors.joining("\n", "", "\n"));
    } catch (IOException e) {
      throw new UncheckedIOException(e);
    }

    this.itemEntityConfig =
        client.overrideFile(
            configFile,
            (configWithoutOversizedStacks + OVERSIZED_STACKS_KEY + enabled + "\n")
                .getBytes(StandardCharsets.ISO_8859_1));
    reloadConfiguration();
  }

  private static Position moveToFreshTestArea() {
    return moveAlongX(TEST_AREA_SPACING);
  }

  private static Position moveAlongX(double distance) {
    Position playerPosition = client.playerPosition();
    client.teleport(playerPosition.x() + distance, playerPosition.y(), playerPosition.z(), 0f, 30f);
    client.await(Until.ticksElapsed(SETTLE_TICKS));
    return client.playerPosition();
  }

  private static void spawnStacksInFront(Position playerPosition, String itemNbt, int stacks) {
    EntitySpawn areaProbe =
        EntitySpawn.of(
            "minecraft:marker",
            playerPosition.x(),
            playerPosition.y() + 1.0d,
            playerPosition.z() + PILE_DISTANCE);
    client.awaitValue(
        "the spawn area to be loaded", () -> spawnIfAreaLoaded(areaProbe), Optional::isPresent);

    for (int i = 0; i < stacks; i++) {
      UntaggedDrops.summon(
          client,
          playerPosition.x() + i * 0.05d,
          playerPosition.y() + 1.0d,
          playerPosition.z() + PILE_DISTANCE,
          itemNbt);
    }
    client.await(Until.ticksElapsed(SETTLE_TICKS));
  }

  private static Optional<UUID> spawnIfAreaLoaded(EntitySpawn entitySpawn) {
    try {
      return Optional.of(client.spawnEntity(entitySpawn));
    } catch (CommandFailedException e) {
      if (!e.getMessage().contains(AREA_NOT_LOADED)) {
        throw e;
      }

      return Optional.empty();
    }
  }

  private static List<Entity> nearbyItemEntities() {
    return client
        .state()
        .entitiesGet(Parameters.of("type", "minecraft:item").with("radius", ITEM_SEARCH_RADIUS))
        .entities();
  }

  private static List<String> nearbyItemNames() {
    return nearbyItemEntities().stream()
        .map(Entity::customName)
        .flatMap(Optional::stream)
        .toList();
  }

  private static boolean isLoadedOnServer(String entityUuid) {
    GameLog.Mark commandStart = client.gameLog().mark();
    assertTrue(client.runCommand("data merge entity " + entityUuid + " {}").sent());
    return client.awaitLogLine(commandStart, ENTITY_FEEDBACK).contains(LOADED_ENTITY_FEEDBACK);
  }

  private static void awaitLoadedOnServer(String entityUuid, boolean loaded) {
    client.awaitValue(
        "the pile " + entityUuid + " to be " + (loaded ? "loaded" : "unloaded") + " on the server",
        () -> isLoadedOnServer(entityUuid),
        loadedOnServer -> loadedOnServer == loaded,
        CHUNK_UNLOAD_TIMEOUT);
  }

  private static void awaitNearbyItemNames(List<String> expectedNames) {
    client.awaitValue(
        "the nearby item names to be " + expectedNames,
        OversizedStackClientTest::nearbyItemNames,
        expectedNames::equals);
  }

  @BeforeEach
  void prepareEmptyInventory() {
    client.await(Until.playerAvailable(true));
    client.clearInventory();
  }

  @AfterEach
  void restoreItemEntityConfig() {
    if (this.itemEntityConfig == null) {
      return;
    }

    this.itemEntityConfig.close();
    reloadConfiguration();
  }

  @Test
  @DisplayName("Sixteen full stacks become one pile labeled with its total of 1,024")
  void pileShowsTotalAsNameTag() {
    Position playerPosition = moveToFreshTestArea();
    this.setOversizedStacks(true);
    spawnStacksInFront(playerPosition, UNPICKABLE_ANDESITE_NBT, 16);

    assertEquals(1, nearbyItemEntities().size());
    assertEquals(List.of("Andesite ×1,024"), nearbyItemNames());
    client.saveScreenshot("oversized-pile-name-tag");
  }

  @Test
  @DisplayName("Picking up a pile of 640 diorite yields exactly 640 items")
  void pickupFromPileIsExact() {
    Position playerPosition = moveToFreshTestArea();
    this.setOversizedStacks(true);
    spawnStacksInFront(playerPosition, DELAYED_DIORITE_NBT, 10);
    assertEquals(List.of("Diorite ×640"), nearbyItemNames());

    client.teleport(playerPosition.x(), playerPosition.y(), playerPosition.z() + PILE_DISTANCE);
    client.await(PICKUP_TIMEOUT, Until.itemCount(DIORITE, 640));
    client.await(Until.ticksElapsed(SETTLE_TICKS));

    assertEquals(640L, client.itemCount(DIORITE));
    assertTrue(nearbyItemEntities().isEmpty());
  }

  @Test
  @DisplayName("A pile of 1,024 calcite keeps its total after its chunk unloads and loads again")
  void pileSurvivesChunkReload() {
    Position pilePlayerPosition = moveAlongX(CHUNK_UNLOAD_DISTANCE);
    this.setOversizedStacks(true);
    spawnStacksInFront(pilePlayerPosition, DELAYED_CALCITE_NBT, 16);
    awaitNearbyItemNames(List.of("Calcite ×1,024"));
    String pileUuid = nearbyItemEntities().get(0).uuid();

    moveAlongX(CHUNK_UNLOAD_DISTANCE);
    awaitLoadedOnServer(pileUuid, false);

    client.teleport(pilePlayerPosition, 0f, 30f);
    awaitLoadedOnServer(pileUuid, true);
    awaitNearbyItemNames(List.of("Calcite ×1,024"));
    // After the chunk reload the camera ended up level in most runs instead of looking down.
    client.teleport(pilePlayerPosition, 0f, 30f);
    client.await(Until.ticksElapsed(SETTLE_TICKS));
    client.saveScreenshot("reloaded-pile-name-tag");

    client.teleport(
        pilePlayerPosition.x(), pilePlayerPosition.y(), pilePlayerPosition.z() + PILE_DISTANCE);
    client.await(PICKUP_TIMEOUT, Until.itemCount(CALCITE, 1024));
    client.await(Until.ticksElapsed(SETTLE_TICKS));

    assertEquals(1024L, client.itemCount(CALCITE));
    assertTrue(nearbyItemEntities().isEmpty());
  }

  @Test
  @DisplayName("Without the opt-in full stacks stay separate and unlabeled")
  void defaultsKeepVanillaStacks() {
    Position playerPosition = moveToFreshTestArea();
    this.setOversizedStacks(false);
    spawnStacksInFront(playerPosition, UNPICKABLE_GRANITE_NBT, 2);

    assertEquals(2, nearbyItemEntities().size());
    assertTrue(nearbyItemNames().isEmpty());
    client.saveScreenshot("default-full-stacks");
  }
}
