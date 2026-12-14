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
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.withSettings;

import de.markusbordihn.ecostackmanager.Constants;
import de.markusbordihn.ecostackmanager.accessor.ItemEntityAccessor;
import de.markusbordihn.ecostackmanager.accessor.OversizedStackAccessor;
import de.markusbordihn.ecostackmanager.config.ItemEntityConfig;
import de.markusbordihn.ecostackmanager.config.ResourcePattern;
import java.util.List;
import java.util.Map;
import java.util.OptionalInt;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.Stream;
import net.minecraft.SharedConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.component.DataComponentInitializers;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.data.registries.VanillaRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.Bootstrap;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.flag.FeatureFlags;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.level.storage.TagValueOutput;
import net.minecraft.world.level.storage.ValueInput;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.mockito.ArgumentCaptor;
import org.mockito.MockMakers;

class ItemEntityManagerTest {

  private static final AtomicInteger levelCounter = new AtomicInteger();

  @BeforeAll
  static void bootstrapMinecraft() {
    SharedConstants.tryDetectVersion();
    Bootstrap.bootStrap();
    Bootstrap.validate();
    BuiltInRegistries.DATA_COMPONENT_INITIALIZERS
        .build(VanillaRegistries.createWorldLookup())
        .forEach(DataComponentInitializers.PendingComponents::apply);
  }

  @AfterEach
  void clearOversizedStacks() {
    OversizedStackManager.handleServerStopping();
  }

  private static ServerLevel mockIsolatedLevel() {
    return mockIsolatedLevel(false);
  }

  private static ServerLevel mockIsolatedLevel(boolean canSeeSky) {
    ResourceKey<Level> dimension =
        ResourceKey.create(
            Registries.DIMENSION,
            Identifier.fromNamespaceAndPath(
                Constants.MOD_ID, "test_level_" + levelCounter.incrementAndGet()));
    ServerLevel level = mock(ServerLevel.class, withSettings().mockMaker(MockMakers.SUBCLASS));
    doReturn(dimension).when(level).dimension();
    doReturn(canSeeSky).when(level).canSeeSky(any(BlockPos.class));
    doReturn(FeatureFlags.VANILLA_SET).when(level).enabledFeatures();
    doReturn(RegistryAccess.fromRegistryOfRegistries(BuiltInRegistries.REGISTRY))
        .when(level)
        .registryAccess();
    return level;
  }

  private static boolean mergesWithFirstDrop(
      ServerLevel level, double firstX, double firstY, double secondX, double secondY) {
    ItemEntity first =
        new TestItemEntity(level, 1, firstX, firstY, 0.0d, new ItemStack(Items.COBBLESTONE, 1));
    ItemEntity second =
        new TestItemEntity(level, 2, secondX, secondY, 0.0d, new ItemStack(Items.COBBLESTONE, 1));
    ItemEntityManager.handleItemJoinWorldEvent(first, level, false);
    return ItemEntityManager.handleItemJoinWorldEvent(second, level, false);
  }

  @Test
  @DisplayName("A drop exactly at the collect radius merges")
  void dropAtRadiusBoundaryMerges() {
    int previousCollectRadius = ItemEntityConfig.collectRadius;
    ItemEntityConfig.collectRadius = 2;
    try {
      assertTrue(mergesWithFirstDrop(mockIsolatedLevel(), 0.0d, 64.0d, 2.0d, 64.0d));
      assertTrue(mergesWithFirstDrop(mockIsolatedLevel(), 0.0d, 64.0d, -2.0d, 64.0d));
    } finally {
      ItemEntityConfig.collectRadius = previousCollectRadius;
    }
  }

  @Test
  @DisplayName("A drop beyond the collect radius stays separate")
  void dropBeyondRadiusStaysSeparate() {
    int previousCollectRadius = ItemEntityConfig.collectRadius;
    ItemEntityConfig.collectRadius = 2;
    try {
      assertFalse(mergesWithFirstDrop(mockIsolatedLevel(), 0.0d, 64.0d, 2.1d, 64.0d));
    } finally {
      ItemEntityConfig.collectRadius = previousCollectRadius;
    }
  }

  @Test
  @DisplayName("Negative coordinates use the same radius as positive ones")
  void negativeCoordinatesUseSameRadius() {
    int previousCollectRadius = ItemEntityConfig.collectRadius;
    ItemEntityConfig.collectRadius = 2;
    try {
      assertTrue(mergesWithFirstDrop(mockIsolatedLevel(), -2.5d, 64.0d, -0.6d, 64.0d));
      assertTrue(mergesWithFirstDrop(mockIsolatedLevel(), 2.5d, 64.0d, 0.6d, 64.0d));
    } finally {
      ItemEntityConfig.collectRadius = previousCollectRadius;
    }
  }

  @Test
  @DisplayName("Under open sky drops merge a few blocks above the radius")
  void openSkyMergesAboveRadius() {
    assertTrue(mergesWithFirstDrop(mockIsolatedLevel(true), 0.0d, 64.0d, 0.0d, 74.0d));
  }

  @Test
  @DisplayName("Under open sky drops 100 blocks apart in height stay separate")
  void openSkyDoesNotMergeFarAboveRadius() {
    assertFalse(mergesWithFirstDrop(mockIsolatedLevel(true), 0.0d, 64.0d, 0.0d, 164.0d));
  }

  @Test
  @DisplayName("A second drop of the same item next to the first one merges into it")
  void sameItemNearbyMergesIntoExistingEntity() {
    ServerLevel level = mockIsolatedLevel();
    ItemEntity first =
        new TestItemEntity(level, 1, 0.0d, 64.0d, 0.0d, new ItemStack(Items.COBBLESTONE, 1));
    ItemEntity second =
        new TestItemEntity(level, 2, 1.0d, 64.0d, 1.0d, new ItemStack(Items.COBBLESTONE, 1));

    assertFalse(ItemEntityManager.handleItemJoinWorldEvent(first, level, false));
    assertTrue(ItemEntityManager.handleItemJoinWorldEvent(second, level, false));
    assertEquals(2, first.getItem().getCount());
    assertTrue(second.isRemoved());
  }

  @Test
  @DisplayName("Items on the deny list are never merged")
  void deniedItemIsNotMerged() {
    ServerLevel level = mockIsolatedLevel();
    ItemEntity first =
        new TestItemEntity(level, 1, 0.0d, 64.0d, 0.0d, new ItemStack(Items.DIAMOND, 1));
    ItemEntity second =
        new TestItemEntity(level, 2, 1.0d, 64.0d, 1.0d, new ItemStack(Items.DIAMOND, 1));

    assertFalse(ItemEntityManager.handleItemJoinWorldEvent(first, level, false));
    assertFalse(ItemEntityManager.handleItemJoinWorldEvent(second, level, false));
    assertEquals(1, first.getItem().getCount());
    assertFalse(second.isRemoved());
  }

  static Stream<Item> defaultDenyListItems() {
    return Stream.of(
        Items.ANCIENT_DEBRIS,
        Items.BEACON,
        Items.DIAMOND,
        Items.DIAMOND_BLOCK,
        Items.DRAGON_EGG,
        Items.ELYTRA,
        Items.ENCHANTED_GOLDEN_APPLE,
        Items.NETHER_STAR,
        Items.NETHERITE_BLOCK,
        Items.NETHERITE_INGOT,
        Items.NETHERITE_SCRAP,
        Items.TOTEM_OF_UNDYING);
  }

  @ParameterizedTest(name = "{0}")
  @MethodSource("defaultDenyListItems")
  @DisplayName("Valuable items on the default deny list are neither merged nor tracked")
  void defaultDenyListItemIsNeitherMergedNorTracked(Item item) {
    ServerLevel level = mockIsolatedLevel();
    ItemEntity first = new TestItemEntity(level, 1, 0.0d, 64.0d, 0.0d, new ItemStack(item, 1));
    ItemEntity second = new TestItemEntity(level, 2, 0.5d, 64.0d, 0.0d, new ItemStack(item, 1));

    assertFalse(ItemEntityManager.handleItemJoinWorldEvent(first, level, false));
    assertFalse(ItemEntityManager.handleItemJoinWorldEvent(second, level, false));
    assertEquals(1, first.getItem().getCount());
    assertFalse(second.isRemoved());
    assertEquals(0, ItemEntityManager.getTrackedItemEntityCount(level));
  }

  @Test
  @DisplayName("The deny list wins over the allow list, items off the allow list are left alone")
  void denyListWinsOverAllowList() {
    List<ResourcePattern> previousAllowList = ItemEntityConfig.allowList;
    List<ResourcePattern> previousDenyList = ItemEntityConfig.denyList;
    ItemEntityConfig.allowList =
        ResourcePattern.parseAll(List.of("minecraft:gravel", "minecraft:flint"));
    ItemEntityConfig.denyList = ResourcePattern.parseAll(List.of("minecraft:flint"));
    try {
      ServerLevel level = mockIsolatedLevel();
      ItemEntity firstGravel =
          new TestItemEntity(level, 1, 0.0d, 64.0d, 0.0d, new ItemStack(Items.GRAVEL, 1));
      ItemEntity secondGravel =
          new TestItemEntity(level, 2, 0.5d, 64.0d, 0.0d, new ItemStack(Items.GRAVEL, 1));
      ItemEntity firstFlint =
          new TestItemEntity(level, 3, 0.0d, 64.0d, 0.0d, new ItemStack(Items.FLINT, 1));
      ItemEntity secondFlint =
          new TestItemEntity(level, 4, 0.5d, 64.0d, 0.0d, new ItemStack(Items.FLINT, 1));
      ItemEntity firstSand =
          new TestItemEntity(level, 5, 0.0d, 64.0d, 0.0d, new ItemStack(Items.SAND, 1));
      ItemEntity secondSand =
          new TestItemEntity(level, 6, 0.5d, 64.0d, 0.0d, new ItemStack(Items.SAND, 1));

      assertFalse(ItemEntityManager.handleItemJoinWorldEvent(firstGravel, level, false));
      assertTrue(ItemEntityManager.handleItemJoinWorldEvent(secondGravel, level, false));
      assertFalse(ItemEntityManager.handleItemJoinWorldEvent(firstFlint, level, false));
      assertFalse(ItemEntityManager.handleItemJoinWorldEvent(secondFlint, level, false));
      assertFalse(ItemEntityManager.handleItemJoinWorldEvent(firstSand, level, false));
      assertFalse(ItemEntityManager.handleItemJoinWorldEvent(secondSand, level, false));
      assertEquals(2, firstGravel.getItem().getCount());
      assertEquals(1, firstFlint.getItem().getCount());
      assertEquals(1, firstSand.getItem().getCount());
      assertEquals(1, ItemEntityManager.getTrackedItemEntityCount(level));
    } finally {
      ItemEntityConfig.allowList = previousAllowList;
      ItemEntityConfig.denyList = previousDenyList;
    }
  }

  @Test
  @DisplayName("Ender pearls never form a visible stack above their limit of 16")
  void enderPearlsStayWithinTheirStackLimit() {
    ServerLevel level = mockIsolatedLevel();
    ItemEntity first =
        new TestItemEntity(level, 1, 0.0d, 64.0d, 0.0d, new ItemStack(Items.ENDER_PEARL, 10));
    ItemEntity second =
        new TestItemEntity(level, 2, 0.5d, 64.0d, 0.0d, new ItemStack(Items.ENDER_PEARL, 6));
    ItemEntity third =
        new TestItemEntity(level, 3, 0.5d, 64.0d, 0.0d, new ItemStack(Items.ENDER_PEARL, 1));

    assertFalse(ItemEntityManager.handleItemJoinWorldEvent(first, level, false));
    assertTrue(ItemEntityManager.handleItemJoinWorldEvent(second, level, false));
    assertFalse(ItemEntityManager.handleItemJoinWorldEvent(third, level, false));
    assertEquals(16, first.getItem().getCount());
    assertEquals(1, third.getItem().getCount());
  }

  @Test
  @DisplayName("With oversized stacks a pile of ender pearls shows at most 16 and keeps the rest")
  void oversizedEnderPearlPileKeepsVisibleStackLimit() {
    boolean previousOversizedStacks = ItemEntityConfig.oversizedStacks;
    ItemEntityConfig.oversizedStacks = true;
    try {
      ServerLevel level = mockIsolatedLevel();
      ItemEntity first =
          new TestItemEntity(level, 1, 0.0d, 64.0d, 0.0d, new ItemStack(Items.ENDER_PEARL, 16));
      ItemEntity second =
          new TestItemEntity(level, 2, 0.5d, 64.0d, 0.0d, new ItemStack(Items.ENDER_PEARL, 16));

      assertFalse(ItemEntityManager.handleItemJoinWorldEvent(first, level, false));
      assertTrue(ItemEntityManager.handleItemJoinWorldEvent(second, level, false));
      assertEquals(16, first.getItem().getCount());
      assertEquals(32, OversizedStackManager.getTotalCount(first));
    } finally {
      ItemEntityConfig.oversizedStacks = previousOversizedStacks;
    }
  }

  @Test
  @DisplayName("With oversized stacks non-stackable drops like saddles stay separate")
  void oversizedStacksKeepNonStackableDropsSeparate() {
    boolean previousOversizedStacks = ItemEntityConfig.oversizedStacks;
    ItemEntityConfig.oversizedStacks = true;
    try {
      ServerLevel level = mockIsolatedLevel();
      ItemEntity first =
          new TestItemEntity(level, 1, 0.0d, 64.0d, 0.0d, new ItemStack(Items.SADDLE));
      ItemEntity second =
          new TestItemEntity(level, 2, 0.5d, 64.0d, 0.0d, new ItemStack(Items.SADDLE));

      assertFalse(ItemEntityManager.handleItemJoinWorldEvent(first, level, false));
      assertFalse(ItemEntityManager.handleItemJoinWorldEvent(second, level, false));
      assertEquals(1, OversizedStackManager.getTotalCount(first));
      assertFalse(second.isRemoved());
    } finally {
      ItemEntityConfig.oversizedStacks = previousOversizedStacks;
    }
  }

  @Test
  @DisplayName("A display item that can never be picked up is neither merged nor limited")
  void displayItemIsNeitherMergedNorLimited() {
    int previousLimit = ItemEntityConfig.maxNumberOfItemsPerWorld;
    ItemEntityConfig.maxNumberOfItemsPerWorld = 1;
    try {
      ServerLevel level = mockIsolatedLevel();
      ItemEntity displayItem =
          new TestItemEntity(level, 1, 0.0d, 64.0d, 0.0d, new ItemStack(Items.COBBLESTONE, 1));
      displayItem.setNeverPickUp();
      ItemEntity drop =
          new TestItemEntity(level, 2, 0.5d, 64.0d, 0.0d, new ItemStack(Items.COBBLESTONE, 1));
      ItemEntity laterDrop =
          new TestItemEntity(level, 3, 100.0d, 64.0d, 0.0d, new ItemStack(Items.SAND, 1));

      assertFalse(ItemEntityManager.handleItemJoinWorldEvent(displayItem, level, false));
      assertFalse(ItemEntityManager.handleItemJoinWorldEvent(drop, level, false));
      ItemEntityManager.handleItemJoinWorldEvent(laterDrop, level, false);

      assertFalse(displayItem.isRemoved());
      assertEquals(1, displayItem.getItem().getCount());
      assertTrue(drop.isRemoved());
      assertEquals(1, ItemEntityManager.getTrackedItemEntityCount(level));
    } finally {
      ItemEntityConfig.maxNumberOfItemsPerWorld = previousLimit;
    }
  }

  @Test
  @DisplayName("Drops of different items stay separate")
  void differentItemsStaySeparate() {
    ServerLevel level = mockIsolatedLevel();
    ItemEntity cobblestone =
        new TestItemEntity(level, 1, 0.0d, 64.0d, 0.0d, new ItemStack(Items.COBBLESTONE, 1));
    ItemEntity dirt =
        new TestItemEntity(level, 2, 1.0d, 64.0d, 1.0d, new ItemStack(Items.DIRT, 1));

    assertFalse(ItemEntityManager.handleItemJoinWorldEvent(cobblestone, level, false));
    assertFalse(ItemEntityManager.handleItemJoinWorldEvent(dirt, level, false));
    assertFalse(cobblestone.isRemoved());
    assertFalse(dirt.isRemoved());
  }

  @Test
  @DisplayName("A partial merge keeps the remainder on the incoming entity")
  void partialMergeKeepsRemainder() {
    int previousMaxStackSize = ItemEntityConfig.maxStackSize;
    ItemEntityConfig.maxStackSize = 16;
    try {
      ServerLevel level = mockIsolatedLevel();
      ItemEntity first =
          new TestItemEntity(level, 1, 0.0d, 64.0d, 0.0d, new ItemStack(Items.COBBLESTONE, 10));
      ItemEntity second =
          new TestItemEntity(level, 2, 1.0d, 64.0d, 1.0d, new ItemStack(Items.COBBLESTONE, 10));

      assertFalse(ItemEntityManager.handleItemJoinWorldEvent(first, level, false));
      assertFalse(ItemEntityManager.handleItemJoinWorldEvent(second, level, false));
      assertEquals(16, first.getItem().getCount());
      assertEquals(4, second.getItem().getCount());
      assertFalse(second.isRemoved());
    } finally {
      ItemEntityConfig.maxStackSize = previousMaxStackSize;
    }
  }

  @Test
  @DisplayName("A full stack does not swallow a new drop")
  void fullStackDoesNotSwallowNewDrop() {
    int previousMaxStackSize = ItemEntityConfig.maxStackSize;
    ItemEntityConfig.maxStackSize = 16;
    try {
      ServerLevel level = mockIsolatedLevel();
      ItemEntity first =
          new TestItemEntity(level, 1, 0.0d, 64.0d, 0.0d, new ItemStack(Items.COBBLESTONE, 16));
      ItemEntity second =
          new TestItemEntity(level, 2, 1.0d, 64.0d, 1.0d, new ItemStack(Items.COBBLESTONE, 5));

      assertFalse(ItemEntityManager.handleItemJoinWorldEvent(first, level, false));
      assertFalse(ItemEntityManager.handleItemJoinWorldEvent(second, level, false));
      assertEquals(16, first.getItem().getCount());
      assertEquals(5, second.getItem().getCount());
      assertFalse(second.isRemoved());
    } finally {
      ItemEntityConfig.maxStackSize = previousMaxStackSize;
    }
  }

  @Test
  @DisplayName("A merged stack takes the age of the younger drop")
  void mergedStackTakesYoungerAge() {
    ServerLevel level = mockIsolatedLevel();
    TestItemEntity first =
        new TestItemEntity(level, 1, 0.0d, 64.0d, 0.0d, new ItemStack(Items.COBBLESTONE, 1));
    TestItemEntity second =
        new TestItemEntity(level, 2, 1.0d, 64.0d, 1.0d, new ItemStack(Items.COBBLESTONE, 1));
    first.setAge(5000);
    second.setAge(100);

    assertFalse(ItemEntityManager.handleItemJoinWorldEvent(first, level, false));
    assertTrue(ItemEntityManager.handleItemJoinWorldEvent(second, level, false));
    assertEquals(100, first.getAge());
  }

  @Test
  @DisplayName("The world limit removes a plain drop before an older named one")
  void worldLimitRemovesPlainDropFirst() {
    int previousLimit = ItemEntityConfig.maxNumberOfItemsPerWorld;
    ItemEntityConfig.maxNumberOfItemsPerWorld = 2;
    try {
      ServerLevel level = mockIsolatedLevel();
      ItemEntity namedDirt =
          new TestItemEntity(level, 1, 0.0d, 64.0d, 0.0d, createNamedItemStack(Items.DIRT));
      ItemEntity cobblestone =
          new TestItemEntity(level, 2, 100.0d, 64.0d, 0.0d, new ItemStack(Items.COBBLESTONE));
      ItemEntity sand =
          new TestItemEntity(level, 3, 200.0d, 64.0d, 0.0d, new ItemStack(Items.SAND));

      ItemEntityManager.handleItemJoinWorldEvent(namedDirt, level, false);
      ItemEntityManager.handleItemJoinWorldEvent(cobblestone, level, false);
      ItemEntityManager.handleItemJoinWorldEvent(sand, level, false);

      assertFalse(namedDirt.isRemoved());
      assertTrue(cobblestone.isRemoved());
      assertFalse(sand.isRemoved());
    } finally {
      ItemEntityConfig.maxNumberOfItemsPerWorld = previousLimit;
    }
  }

  @Test
  @DisplayName("The type limit removes a plain drop before an older named one")
  void typeLimitRemovesPlainDropFirst() {
    int previousLimit = ItemEntityConfig.maxNumberOfItemsPerType;
    ItemEntityConfig.maxNumberOfItemsPerType = 2;
    try {
      ServerLevel level = mockIsolatedLevel();
      ItemEntity namedCobblestone =
          new TestItemEntity(level, 1, 0.0d, 64.0d, 0.0d, createNamedItemStack(Items.COBBLESTONE));
      ItemEntity firstCobblestone =
          new TestItemEntity(level, 2, 100.0d, 64.0d, 0.0d, new ItemStack(Items.COBBLESTONE));
      ItemEntity secondCobblestone =
          new TestItemEntity(level, 3, 200.0d, 64.0d, 0.0d, new ItemStack(Items.COBBLESTONE));

      ItemEntityManager.handleItemJoinWorldEvent(namedCobblestone, level, false);
      ItemEntityManager.handleItemJoinWorldEvent(firstCobblestone, level, false);
      ItemEntityManager.handleItemJoinWorldEvent(secondCobblestone, level, false);

      assertFalse(namedCobblestone.isRemoved());
      assertTrue(firstCobblestone.isRemoved());
      assertFalse(secondCobblestone.isRemoved());
    } finally {
      ItemEntityConfig.maxNumberOfItemsPerType = previousLimit;
    }
  }

  @Test
  @DisplayName("Named drops are only removed once the limit is exceeded twice over")
  void namedDropsAreRemovedOnlyAtDoubleLimit() {
    int previousLimit = ItemEntityConfig.maxNumberOfItemsPerWorld;
    ItemEntityConfig.maxNumberOfItemsPerWorld = 1;
    try {
      ServerLevel level = mockIsolatedLevel();
      ItemEntity namedDirt =
          new TestItemEntity(level, 1, 0.0d, 64.0d, 0.0d, createNamedItemStack(Items.DIRT));
      ItemEntity namedSand =
          new TestItemEntity(level, 2, 100.0d, 64.0d, 0.0d, createNamedItemStack(Items.SAND));
      ItemEntity namedGravel =
          new TestItemEntity(level, 3, 200.0d, 64.0d, 0.0d, createNamedItemStack(Items.GRAVEL));

      ItemEntityManager.handleItemJoinWorldEvent(namedDirt, level, false);
      ItemEntityManager.handleItemJoinWorldEvent(namedSand, level, false);
      assertFalse(namedDirt.isRemoved());

      ItemEntityManager.handleItemJoinWorldEvent(namedGravel, level, false);
      assertTrue(namedDirt.isRemoved());
      assertFalse(namedSand.isRemoved());
      assertFalse(namedGravel.isRemoved());
    } finally {
      ItemEntityConfig.maxNumberOfItemsPerWorld = previousLimit;
    }
  }

  @Test
  @DisplayName("The limits never remove a pile, not even above twice the limit")
  void limitsNeverRemovePiles() {
    int previousLimit = ItemEntityConfig.maxNumberOfItemsPerWorld;
    ItemEntityConfig.maxNumberOfItemsPerWorld = 1;
    try {
      ServerLevel level = mockIsolatedLevel();
      TestItemEntity pile = createCobblestone(level, 1, 64);
      OversizedStackManager.setTotalCount(pile, pile.getItem(), 1000);
      ItemEntity namedSand =
          new TestItemEntity(level, 2, 100.0d, 64.0d, 0.0d, createNamedItemStack(Items.SAND));
      ItemEntity namedGravel =
          new TestItemEntity(level, 3, 200.0d, 64.0d, 0.0d, createNamedItemStack(Items.GRAVEL));

      ItemEntityManager.handleItemJoinWorldEvent(pile, level, false);
      ItemEntityManager.handleItemJoinWorldEvent(namedSand, level, false);
      ItemEntityManager.handleItemJoinWorldEvent(namedGravel, level, false);

      assertFalse(pile.isRemoved());
      assertEquals(1000, OversizedStackManager.getTotalCount(pile));
      assertTrue(namedSand.isRemoved());
      assertFalse(namedGravel.isRemoved());
    } finally {
      ItemEntityConfig.maxNumberOfItemsPerWorld = previousLimit;
    }
  }

  @Test
  @DisplayName("Drops loaded with a chunk do not trigger the limits but count towards them")
  void loadedDropsDoNotTriggerLimits() {
    int previousLimit = ItemEntityConfig.maxNumberOfItemsPerWorld;
    ItemEntityConfig.maxNumberOfItemsPerWorld = 1;
    try {
      ServerLevel level = mockIsolatedLevel();
      ItemEntity cobblestone =
          new TestItemEntity(level, 1, 0.0d, 64.0d, 0.0d, new ItemStack(Items.COBBLESTONE));
      ItemEntity sand =
          new TestItemEntity(level, 2, 100.0d, 64.0d, 0.0d, new ItemStack(Items.SAND));
      ItemEntity dirt =
          new TestItemEntity(level, 3, 200.0d, 64.0d, 0.0d, new ItemStack(Items.DIRT));

      ItemEntityManager.handleItemJoinWorldEvent(cobblestone, level, true);
      ItemEntityManager.handleItemJoinWorldEvent(sand, level, true);
      assertFalse(cobblestone.isRemoved());
      assertFalse(sand.isRemoved());
      assertEquals(2, ItemEntityManager.getTrackedItemEntityCount(level));

      ItemEntityManager.handleItemJoinWorldEvent(dirt, level, false);
      assertTrue(cobblestone.isRemoved());
      assertFalse(sand.isRemoved());
      assertFalse(dirt.isRemoved());
    } finally {
      ItemEntityConfig.maxNumberOfItemsPerWorld = previousLimit;
    }
  }

  @Test
  @DisplayName("A picked up drop is no longer tracked after it left the level")
  void removedDropIsUntrackedOnLeave() {
    ServerLevel level = mockIsolatedLevel();
    ItemEntity cobblestone =
        new TestItemEntity(level, 1, 0.0d, 64.0d, 0.0d, new ItemStack(Items.COBBLESTONE));

    ItemEntityManager.handleItemJoinWorldEvent(cobblestone, level, false);
    cobblestone.discard();
    ItemEntityManager.handleItemLeaveWorldEvent(cobblestone, level);

    assertEquals(0, ItemEntityManager.getTrackedItemEntityCount(level));
  }

  @Test
  @DisplayName("Stopping the server clears all tracked drops")
  void serverStoppingClearsTracking() {
    ServerLevel level = mockIsolatedLevel();
    ItemEntity cobblestone =
        new TestItemEntity(level, 1, 0.0d, 64.0d, 0.0d, new ItemStack(Items.COBBLESTONE));

    ItemEntityManager.handleItemJoinWorldEvent(cobblestone, level, false);
    ItemEntityManager.handleServerStopping();

    assertEquals(0, ItemEntityManager.getTrackedItemEntityCount(level));
  }

  @Test
  @DisplayName("With oversized stacks full drops merge into one pile up to the cap")
  void oversizedStacksMergeFullDropsUpToCap() {
    boolean previousOversizedStacks = ItemEntityConfig.oversizedStacks;
    int previousMaxOversizedCount = ItemEntityConfig.maxOversizedCount;
    ItemEntityConfig.oversizedStacks = true;
    ItemEntityConfig.maxOversizedCount = 1000;
    try {
      ServerLevel level = mockIsolatedLevel();
      TestItemEntity pile = createCobblestone(level, 1, 64);
      ItemEntityManager.handleItemJoinWorldEvent(pile, level, false);
      TestItemEntity overflowPile = null;
      for (int identifier = 2; identifier <= 21; identifier++) {
        TestItemEntity drop = createCobblestone(level, identifier, 64);
        if (!ItemEntityManager.handleItemJoinWorldEvent(drop, level, false)) {
          overflowPile = drop;
        }
      }

      assertEquals(64, pile.getItem().getCount());
      assertEquals(1000, OversizedStackManager.getTotalCount(pile));
      assertEquals(344, OversizedStackManager.getTotalCount(overflowPile));
      assertEquals(2, ItemEntityManager.getTrackedItemEntityCount(level));
    } finally {
      ItemEntityConfig.oversizedStacks = previousOversizedStacks;
      ItemEntityConfig.maxOversizedCount = previousMaxOversizedCount;
    }
  }

  @Test
  @DisplayName("A pile shows its total amount above the ground")
  void pileShowsTotalAmount() {
    TestItemEntity pile = createCobblestone(mockIsolatedLevel(), 1, 64);
    OversizedStackManager.setTotalCount(pile, pile.getItem(), 1000);

    assertTrue(pile.isCustomNameVisible());
    assertTrue(pile.getCustomName().getString().endsWith(" ×1,000"));
  }

  @Test
  @DisplayName("A pile drops its label once the reserve is used up")
  void pileDropsLabelWithoutReserve() {
    TestItemEntity pile = createCobblestone(mockIsolatedLevel(), 1, 64);
    OversizedStackManager.setTotalCount(pile, pile.getItem(), 100);
    OversizedStackManager.setTotalCount(pile, pile.getItem(), 64);

    assertFalse(pile.hasCustomName());
    assertFalse(pile.isCustomNameVisible());
  }

  @Test
  @DisplayName("Without oversized stacks an existing pile takes no new drops")
  void pileTakesNoDropsWhenDisabled() {
    ServerLevel level = mockIsolatedLevel();
    TestItemEntity pile = createCobblestone(level, 1, 64);
    OversizedStackManager.setTotalCount(pile, pile.getItem(), 200);
    ItemEntityManager.handleItemJoinWorldEvent(pile, level, false);

    assertFalse(
        ItemEntityManager.handleItemJoinWorldEvent(createCobblestone(level, 2, 1), level, false));
    assertEquals(200, OversizedStackManager.getTotalCount(pile));
  }

  @Test
  @DisplayName("A pile refills its visible stack after a pickup")
  void pileRefillsAfterPickup() {
    TestItemEntity pile = createCobblestone(mockIsolatedLevel(), 1, 64);
    OversizedStackManager.setTotalCount(pile, pile.getItem(), 164);
    pile.getItem().shrink(54);

    OversizedStackManager.handleServerTick();

    assertEquals(64, pile.getItem().getCount());
    assertEquals(110, OversizedStackManager.getTotalCount(pile));
    assertTrue(pile.getCustomName().getString().endsWith(" ×110"));
  }

  @Test
  @DisplayName("A discarded pile respawns its reserve")
  void discardedPileRespawnsReserve() {
    ServerLevel level = mockIsolatedLevel();
    TestItemEntity pile = createCobblestone(level, 1, 64);
    OversizedStackManager.setTotalCount(pile, pile.getItem(), 114);

    pile.discard();
    OversizedStackManager.handleItemLeaveWorldEvent(pile, level);
    OversizedStackManager.handleServerTick();

    ArgumentCaptor<Entity> respawnedEntity = ArgumentCaptor.forClass(Entity.class);
    verify(level).addFreshEntity(respawnedEntity.capture());
    ItemStack respawnedItemStack = ((ItemEntity) respawnedEntity.getValue()).getItem();
    assertTrue(respawnedItemStack.is(Items.COBBLESTONE));
    assertEquals(50, respawnedItemStack.getCount());
    assertEquals(0, OversizedStackManager.getReserveCount(pile));
  }

  @Test
  @DisplayName("An expired pile takes its reserve with it")
  void expiredPileDoesNotRespawn() {
    ServerLevel level = mockIsolatedLevel();
    TestItemEntity pile = createCobblestone(level, 1, 64);
    OversizedStackManager.setTotalCount(pile, pile.getItem(), 114);
    pile.setAge(6000);

    pile.discard();
    OversizedStackManager.handleItemLeaveWorldEvent(pile, level);
    OversizedStackManager.handleServerTick();

    verify(level, never()).addFreshEntity(any(Entity.class));
  }

  @Test
  @DisplayName("A destroyed pile takes its reserve with it")
  void destroyedPileDoesNotRespawn() {
    ServerLevel level = mockIsolatedLevel();
    TestItemEntity pile = createCobblestone(level, 1, 64);
    OversizedStackManager.setTotalCount(pile, pile.getItem(), 114);
    pile.health = 0;

    pile.discard();
    OversizedStackManager.handleItemLeaveWorldEvent(pile, level);
    OversizedStackManager.handleServerTick();

    verify(level, never()).addFreshEntity(any(Entity.class));
  }

  @Test
  @DisplayName("A pile unloaded with its chunk keeps its reserve and does not respawn")
  void unloadedPileDoesNotRespawn() {
    ServerLevel level = mockIsolatedLevel();
    TestItemEntity pile = createCobblestone(level, 1, 64);
    OversizedStackManager.setTotalCount(pile, pile.getItem(), 114);

    pile.setRemoved(Entity.RemovalReason.UNLOADED_TO_CHUNK);
    OversizedStackManager.handleItemLeaveWorldEvent(pile, level);
    OversizedStackManager.handleServerTick();

    verify(level, never()).addFreshEntity(any(Entity.class));
    assertEquals(50, OversizedStackManager.getReserveCount(pile));
  }

  @Test
  @DisplayName("A saved pile keeps its reserve but not its label")
  void savedPileKeepsReserveWithoutLabel() {
    TagValueOutput pileOutput = TagValueOutput.createWithoutContext(ProblemReporter.DISCARDING);
    pileOutput.putString("CustomName", "label");
    pileOutput.putBoolean("CustomNameVisible", true);
    OversizedStackManager.writeReserve(pileOutput, 936);
    CompoundTag pileTag = pileOutput.buildResult();

    assertEquals(936, OversizedStackManager.readReserve(readTag(pileTag)));
    assertFalse(pileTag.contains("CustomName"));
    assertFalse(pileTag.contains("CustomNameVisible"));
  }

  @Test
  @DisplayName("A saved drop without reserve keeps its custom name")
  void savedDropWithoutReserveKeepsName() {
    TagValueOutput dropOutput = TagValueOutput.createWithoutContext(ProblemReporter.DISCARDING);
    dropOutput.putString("CustomName", "label");
    OversizedStackManager.writeReserve(dropOutput, 0);
    CompoundTag dropTag = dropOutput.buildResult();

    assertEquals(0, OversizedStackManager.readReserve(readTag(dropTag)));
    assertTrue(dropTag.contains("CustomName"));
  }

  @Test
  @DisplayName("The world limit removes a plain drop before a pile")
  void worldLimitRemovesPlainDropBeforePile() {
    int previousLimit = ItemEntityConfig.maxNumberOfItemsPerWorld;
    ItemEntityConfig.maxNumberOfItemsPerWorld = 2;
    try {
      ServerLevel level = mockIsolatedLevel();
      TestItemEntity pile = createCobblestone(level, 1, 64);
      OversizedStackManager.setTotalCount(pile, pile.getItem(), 500);
      ItemEntity sand =
          new TestItemEntity(level, 2, 100.0d, 64.0d, 0.0d, new ItemStack(Items.SAND));
      ItemEntity dirt =
          new TestItemEntity(level, 3, 200.0d, 64.0d, 0.0d, new ItemStack(Items.DIRT));

      ItemEntityManager.handleItemJoinWorldEvent(pile, level, false);
      ItemEntityManager.handleItemJoinWorldEvent(sand, level, false);
      ItemEntityManager.handleItemJoinWorldEvent(dirt, level, false);

      assertFalse(pile.isRemoved());
      assertTrue(sand.isRemoved());
      assertEquals(500, OversizedStackManager.getTotalCount(pile));
    } finally {
      ItemEntityConfig.maxNumberOfItemsPerWorld = previousLimit;
    }
  }

  private static ValueInput readTag(CompoundTag compoundTag) {
    return TagValueInput.create(
        ProblemReporter.DISCARDING,
        RegistryAccess.fromRegistryOfRegistries(BuiltInRegistries.REGISTRY),
        compoundTag);
  }

  @Test
  @DisplayName("A namespace wildcard on the deny list keeps matching drops separate")
  void namespaceDenyListKeepsDropsSeparate() {
    List<ResourcePattern> previousDenyList = ItemEntityConfig.denyList;
    ItemEntityConfig.denyList = ResourcePattern.parseAll(List.of("minecraft:*"));
    try {
      assertFalse(mergesWithFirstDrop(mockIsolatedLevel(), 0.0d, 64.0d, 1.0d, 64.0d));
    } finally {
      ItemEntityConfig.denyList = previousDenyList;
    }
  }

  @Test
  @DisplayName("Drops in a denied dimension are neither merged nor tracked")
  void deniedDimensionIsIgnored() {
    List<ResourcePattern> previousDimensionDenyList = ItemEntityConfig.dimensionDenyList;
    ItemEntityConfig.dimensionDenyList = ResourcePattern.parseAll(List.of(Constants.MOD_ID + ":*"));
    try {
      ServerLevel level = mockIsolatedLevel();
      assertFalse(mergesWithFirstDrop(level, 0.0d, 64.0d, 1.0d, 64.0d));
      assertEquals(0, ItemEntityManager.getTrackedItemEntityCount(level));
    } finally {
      ItemEntityConfig.dimensionDenyList = previousDimensionDenyList;
    }
  }

  @Test
  @DisplayName("A death drop is neither merged nor tracked")
  void deathDropIsProtected() {
    ServerLevel level = mockIsolatedLevel();
    TestItemEntity first = createCobblestone(level, 1, 1);
    TestItemEntity deathDrop = createCobblestone(level, 2, 1);
    DeathDropProtection.markDeathDrop(deathDrop);

    ItemEntityManager.handleItemJoinWorldEvent(first, level, false);

    assertFalse(ItemEntityManager.handleItemJoinWorldEvent(deathDrop, level, false));
    assertFalse(deathDrop.isRemoved());
    assertEquals(1, first.getItem().getCount());
    assertEquals(1, ItemEntityManager.getTrackedItemEntityCount(level));
  }

  @Test
  @DisplayName("A death drop gets the configured death drop despawn time")
  void deathDropGetsDeathDropDespawnTime() {
    int previousDeathDropDespawnSeconds = ItemEntityConfig.deathDropDespawnSeconds;
    ItemEntityConfig.deathDropDespawnSeconds = 900;
    try {
      ServerLevel level = mockIsolatedLevel();
      TestItemEntity deathDrop = createCobblestone(level, 1, 1);
      DeathDropProtection.markDeathDrop(deathDrop);

      ItemEntityManager.handleItemJoinWorldEvent(deathDrop, level, false);

      assertEquals(6000 - 900 * 20, deathDrop.getAge());
    } finally {
      ItemEntityConfig.deathDropDespawnSeconds = previousDeathDropDespawnSeconds;
    }
  }

  @Test
  @DisplayName("A new drop gets its configured despawn time, a loaded drop keeps its age")
  void despawnTimeAppliesOnlyToNewDrops() {
    Map<ResourcePattern, Integer> previousDespawnSeconds = ItemEntityConfig.despawnSeconds;
    ItemEntityConfig.despawnSeconds = parseDespawnSeconds("minecraft:cobblestone", 60);
    try {
      ServerLevel level = mockIsolatedLevel();
      TestItemEntity newDrop = createCobblestone(level, 1, 64);
      TestItemEntity loadedDrop =
          new TestItemEntity(
              level, 2, 100.0d, 64.0d, 0.0d, new ItemStack(Items.COBBLESTONE, 64));

      ItemEntityManager.handleItemJoinWorldEvent(newDrop, level, false);
      ItemEntityManager.handleItemJoinWorldEvent(loadedDrop, level, true);

      assertEquals(6000 - 60 * 20, newDrop.getAge());
      assertEquals(0, loadedDrop.getAge());
    } finally {
      ItemEntityConfig.despawnSeconds = previousDespawnSeconds;
    }
  }

  @Test
  @DisplayName("A despawn time of -1 keeps the drop forever")
  void neverDespawnSetsUnlimitedLifetime() {
    Map<ResourcePattern, Integer> previousDespawnSeconds = ItemEntityConfig.despawnSeconds;
    ItemEntityConfig.despawnSeconds =
        parseDespawnSeconds("minecraft:cobblestone", ItemEntityConfig.NEVER_DESPAWN_SECONDS);
    try {
      ServerLevel level = mockIsolatedLevel();
      TestItemEntity drop = createCobblestone(level, 1, 64);

      ItemEntityManager.handleItemJoinWorldEvent(drop, level, false);

      assertEquals(Short.MIN_VALUE, drop.getAge());
    } finally {
      ItemEntityConfig.despawnSeconds = previousDespawnSeconds;
    }
  }

  @Test
  @DisplayName("An exact item name wins over a namespace wildcard with a longer time")
  void despawnLookupPrefersExactName() {
    Map<ResourcePattern, Integer> previousDespawnSeconds = ItemEntityConfig.despawnSeconds;
    ItemEntityConfig.despawnSeconds =
        Map.of(
            ResourcePattern.parse("minecraft:*").orElseThrow(),
            ItemEntityConfig.NEVER_DESPAWN_SECONDS,
            ResourcePattern.parse("minecraft:sand").orElseThrow(),
            600);
    try {
      ItemStack sand = new ItemStack(Items.SAND);
      ItemStack dirt = new ItemStack(Items.DIRT);

      assertEquals(
          OptionalInt.of(600), ItemDespawnManager.findDespawnSeconds("minecraft:sand", sand));
      assertEquals(
          OptionalInt.of(ItemEntityConfig.NEVER_DESPAWN_SECONDS),
          ItemDespawnManager.findDespawnSeconds("minecraft:dirt", dirt));
      assertEquals(
          OptionalInt.empty(), ItemDespawnManager.findDespawnSeconds("other:dirt", dirt));
    } finally {
      ItemEntityConfig.despawnSeconds = previousDespawnSeconds;
    }
  }

  private static Map<ResourcePattern, Integer> parseDespawnSeconds(String entry, int seconds) {
    return Map.of(ResourcePattern.parse(entry).orElseThrow(), seconds);
  }

  private static TestItemEntity createCobblestone(ServerLevel level, int identifier, int count) {
    return new TestItemEntity(
        level, identifier, 0.0d, 64.0d, 0.0d, new ItemStack(Items.COBBLESTONE, count));
  }

  private static ItemStack createNamedItemStack(Item item) {
    ItemStack itemStack = new ItemStack(item);
    itemStack.set(DataComponents.CUSTOM_NAME, Component.literal("Named"));
    return itemStack;
  }

  private static final class TestItemEntity extends ItemEntity
      implements ItemEntityAccessor, OversizedStackAccessor {

    private ItemStack itemStack;
    private int age;
    private int health = 5;
    private int pickupDelay;
    private int reserveCount;
    private ItemStack reserveItem = ItemStack.EMPTY;

    private TestItemEntity(
        ServerLevel level, int identifier, double x, double y, double z, ItemStack itemStack) {
      super(EntityTypes.ITEM, level);
      this.itemStack = itemStack;
      this.setId(identifier);
      this.setPos(x, y, z);
    }

    @Override
    public ItemStack getItem() {
      return this.itemStack;
    }

    @Override
    public void setItem(ItemStack itemStack) {
      this.itemStack = itemStack;
    }

    @Override
    public int getAge() {
      return this.age;
    }

    @Override
    public void setAge(int age) {
      this.age = age;
    }

    @Override
    public void setUnlimitedLifetime() {
      this.age = Short.MIN_VALUE;
    }

    @Override
    public int getHealth() {
      return this.health;
    }

    @Override
    public void setNeverPickUp() {
      this.pickupDelay = ItemEntityManager.NEVER_PICK_UP_DELAY;
    }

    @Override
    public int getPickupDelay() {
      return this.pickupDelay;
    }

    @Override
    public int ecostackmanager$getReserveCount() {
      return this.reserveCount;
    }

    @Override
    public ItemStack ecostackmanager$getReserveItem() {
      return this.reserveItem;
    }

    @Override
    public void ecostackmanager$setReserve(ItemStack reserveItem, int reserveCount) {
      boolean hasReserve = reserveCount > 0 && !reserveItem.isEmpty();
      this.reserveCount = hasReserve ? reserveCount : 0;
      this.reserveItem = hasReserve ? reserveItem.copyWithCount(1) : ItemStack.EMPTY;
    }

    @Override
    public boolean ecostackmanager$hasExpired() {
      return this.age >= 6000;
    }
  }
}
