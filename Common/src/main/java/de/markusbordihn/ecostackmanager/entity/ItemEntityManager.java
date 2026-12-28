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
import de.markusbordihn.ecostackmanager.accessor.ItemEntityAccessor;
import de.markusbordihn.ecostackmanager.config.ItemEntityConfig;
import de.markusbordihn.ecostackmanager.config.ResourcePattern;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;
import net.minecraft.core.SectionPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

public class ItemEntityManager {

  private static final Logger log = LogManager.getLogger(Constants.LOG_NAME);

  private static final double OPEN_SKY_MAX_HEIGHT_DIFFERENCE = 16.0d;
  private static final int LIMIT_CHECK_INTERVAL_TICKS = 100;
  private static final int TICKS_PER_SECOND = 20;

  private static final Map<String, Set<ItemEntity>> itemTypeEntityMap = new ConcurrentHashMap<>();
  private static final Map<String, Set<ItemEntity>> itemWorldEntityMap = new ConcurrentHashMap<>();

  private static final Map<String, Integer> pendingTypeRemovals = new HashMap<>();
  private static final Map<String, Integer> pendingWorldRemovals = new HashMap<>();

  private static int itemEntityVerificationCounter = 0;
  private static int ticksSinceLimitCheck = 0;
  private static int ticksSinceRestingMerge = 0;

  private ItemEntityManager() {}

  public static void handleServerStopping() {
    itemTypeEntityMap.clear();
    itemWorldEntityMap.clear();
    pendingTypeRemovals.clear();
    pendingWorldRemovals.clear();
    MergeParticles.handleServerStopping();
    itemEntityVerificationCounter = 0;
    ticksSinceLimitCheck = 0;
    ticksSinceRestingMerge = 0;
  }

  public static void handleServerTick() {
    if (ItemEntityConfig.restingMergeIntervalSeconds > 0
        && ++ticksSinceRestingMerge
            >= ItemEntityConfig.restingMergeIntervalSeconds * TICKS_PER_SECOND) {
      ticksSinceRestingMerge = 0;
      mergeRestingItems();
    }

    if (++ticksSinceLimitCheck >= LIMIT_CHECK_INTERVAL_TICKS) {
      ticksSinceLimitCheck = 0;
      enforceItemLimits();
    }

    MergeParticles.handleServerTick();
  }

  public static void mergeRestingItems() {
    itemTypeEntityMap.values().forEach(ItemEntityManager::mergeRestingItems);
  }

  private static void mergeRestingItems(Set<ItemEntity> itemTypeEntities) {
    if (itemTypeEntities.size() > 1) {
      RestingItemMerger.mergeNearbyItems(findManagedItems(itemTypeEntities));
    }
  }

  public static void enforceItemLimits() {
    for (String itemTypeKey : List.copyOf(pendingTypeRemovals.keySet())) {
      Set<ItemEntity> itemTypeEntities = itemTypeEntityMap.getOrDefault(itemTypeKey, Set.of());
      enforceItemLimit(
          itemTypeEntities,
          List.of(itemTypeEntities),
          ItemEntityConfig.maxNumberOfItemsPerType,
          pendingTypeRemovals,
          itemTypeKey);
    }

    for (String levelName : List.copyOf(pendingWorldRemovals.keySet())) {
      List<Set<ItemEntity>> itemTypesInLevel =
          itemTypeEntityMap.entrySet().stream()
              .filter(entry -> entry.getKey().startsWith(getItemTypeKey(levelName, "")))
              .map(Map.Entry::getValue)
              .toList();
      enforceItemLimit(
          itemWorldEntityMap.getOrDefault(levelName, Set.of()),
          itemTypesInLevel,
          ItemEntityConfig.maxNumberOfItemsPerWorld,
          pendingWorldRemovals,
          levelName);
    }
  }

  private static void enforceItemLimit(
      Set<ItemEntity> itemEntities,
      List<Set<ItemEntity>> itemEntitiesByType,
      int limit,
      Map<String, Integer> pendingRemovals,
      String limitKey) {
    if (limit <= 0 || itemEntities.size() <= limit) {
      pendingRemovals.remove(limitKey);
      return;
    }

    itemEntitiesByType.forEach(ItemEntityManager::mergeRestingItems);

    List<ItemEntity> limitedItems = findManagedItems(itemEntities);
    limitedItems.removeIf(DropProtection::isExemptFromLimits);
    int maxRemovals = Math.min(limitedItems.size() - limit, pendingRemovals.get(limitKey));
    if (maxRemovals <= 0) {
      pendingRemovals.remove(limitKey);
      return;
    }

    List<ItemEntity> removedItems =
        ItemLimitEnforcer.removeItems(limitedItems, limit, maxRemovals, limitKey);
    removedItems.forEach(ItemEntityManager::untrackItem);
    if (removedItems.size() >= maxRemovals) {
      pendingRemovals.remove(limitKey);
    } else {
      pendingRemovals.put(limitKey, maxRemovals - removedItems.size());
    }
  }

  private static List<ItemEntity> findManagedItems(Set<ItemEntity> itemEntities) {
    return itemEntities.stream()
        .filter(ItemEntityManager::isManagedItem)
        .collect(Collectors.toCollection(ArrayList::new));
  }

  private static boolean isManagedItem(ItemEntity itemEntity) {
    if (itemEntity.isRemoved()
        || DeathDropProtection.isDeathDrop(itemEntity)
        || ResourcePattern.matchesAny(
            ItemEntityConfig.dimensionDenyList, getLevelName(itemEntity.level()))) {
      return false;
    }

    String itemName = getItemName(itemEntity);
    return isRelevantItemEntity(itemEntity, itemName)
        && isItemAllowedForOptimization(itemName, itemEntity.getItem());
  }

  public static int getTrackedItemEntityCount(ServerLevel serverLevel) {
    Set<ItemEntity> itemWorldEntities = itemWorldEntityMap.get(getLevelName(serverLevel));
    return itemWorldEntities == null ? 0 : itemWorldEntities.size();
  }

  public static boolean handleItemJoinWorldEvent(
      ItemEntity itemEntity, ServerLevel serverLevel, boolean loadedFromDisk) {
    if (itemEntity == null || itemEntity.isRemoved()) {
      return false;
    }

    String levelName = getLevelName(serverLevel);
    if (ResourcePattern.matchesAny(ItemEntityConfig.dimensionDenyList, levelName)) {
      return false;
    }

    String itemName = getItemName(itemEntity);
    if (!loadedFromDisk) {
      ItemDespawnManager.applyDespawnTime(itemEntity, itemName);
    }

    if (DeathDropProtection.isDeathDrop(itemEntity)) {
      log.debug("[Death Drop {}] {} is protected", levelName, itemEntity);
      return false;
    }

    if (!isRelevantItemEntity(itemEntity, itemName)
        || !isItemAllowedForOptimization(itemName, itemEntity.getItem())) {
      return false;
    }

    log.debug("[Item Entity joined {}] {} {}", levelName, itemName, itemEntity);

    Set<ItemEntity> itemTypeEntities =
        itemTypeEntityMap.computeIfAbsent(
            getItemTypeKey(levelName, itemName), itemTypeKey -> new LinkedHashSet<>());
    if (isItemEntityMergeable(itemEntity)
        && findAndMergeWithSuitableItem(itemEntity, itemTypeEntities, serverLevel)) {
      return true;
    }

    trackItem(itemEntity, levelName, itemName, itemTypeEntities, !loadedFromDisk);

    if (++itemEntityVerificationCounter >= ItemEntityConfig.verificationCycle) {
      verifyItemEntities();
      itemEntityVerificationCounter = 0;
    }

    return false;
  }

  private static boolean isItemAllowedForOptimization(String itemName, ItemStack itemStack) {
    if (!ItemEntityConfig.allowList.isEmpty()
        && !ResourcePattern.matchesAny(ItemEntityConfig.allowList, itemName, itemStack)) {
      log.debug("[Item Allow List] {} is not on the allow list", itemName);
      return false;
    }

    if (ResourcePattern.matchesAny(ItemEntityConfig.denyList, itemName, itemStack)) {
      log.debug("[Item Deny List] {} will not be optimized", itemName);
      return false;
    }

    return true;
  }

  static boolean isItemEntityMergeable(ItemEntity itemEntity) {
    ItemStack itemStack = itemEntity.getItem();
    if (!itemStack.isStackable() || itemStack.getMaxStackSize() <= 1) {
      return false;
    }

    if (ItemEntityConfig.oversizedStacks) {
      return true;
    }

    return itemStack.getCount() < itemStack.getMaxStackSize()
        && !OversizedStackManager.hasReserve(itemEntity);
  }

  private static boolean findAndMergeWithSuitableItem(
      ItemEntity itemEntity, Set<ItemEntity> itemTypeEntities, ServerLevel serverLevel) {
    double x = itemEntity.getX();
    double y = itemEntity.getY();
    double z = itemEntity.getZ();
    boolean itemCanSeeSky = serverLevel.canSeeSky(itemEntity.blockPosition());

    for (ItemEntity existingItemEntity : itemTypeEntities.toArray(new ItemEntity[0])) {
      if (existingItemEntity.isRemoved()) {
        continue;
      }

      ItemStack itemStack = itemEntity.getItem();
      ItemStack existingItemStack = existingItemEntity.getItem();
      if (shouldMergeItems(
          itemEntity, itemStack, itemCanSeeSky, existingItemEntity, existingItemStack, serverLevel)) {
        mergeItemEntities(itemEntity, existingItemEntity);
        moveToLastDrop(existingItemEntity, x, y, z);
        if (itemEntity.isRemoved()) {
          return true;
        }
      }
    }
    return false;
  }

  private static void trackItem(
      ItemEntity itemEntity,
      String levelName,
      String itemName,
      Set<ItemEntity> itemTypeEntities,
      boolean countsTowardsRemovals) {
    Set<ItemEntity> itemWorldEntities =
        itemWorldEntityMap.computeIfAbsent(levelName, worldName -> new LinkedHashSet<>());
    itemWorldEntities.add(itemEntity);
    itemTypeEntities.add(itemEntity);
    if (!countsTowardsRemovals) {
      return;
    }

    if (isAboveLimit(itemWorldEntities, ItemEntityConfig.maxNumberOfItemsPerWorld)) {
      pendingWorldRemovals.merge(levelName, 1, Integer::sum);
    }
    if (isAboveLimit(itemTypeEntities, ItemEntityConfig.maxNumberOfItemsPerType)) {
      pendingTypeRemovals.merge(getItemTypeKey(levelName, itemName), 1, Integer::sum);
    }
  }

  private static boolean isAboveLimit(Set<ItemEntity> itemEntities, int limit) {
    return limit > 0 && itemEntities.size() > limit;
  }

  public static void handleItemLeaveWorldEvent(ItemEntity itemEntity, ServerLevel serverLevel) {
    if (itemEntity != null) {
      untrackItem(itemEntity, getLevelName(serverLevel));
    }
  }

  private static void untrackItem(ItemEntity itemEntity) {
    untrackItem(itemEntity, getLevelName(itemEntity.level()));
  }

  private static void untrackItem(ItemEntity itemEntity, String levelName) {
    Set<ItemEntity> itemWorldEntities = itemWorldEntityMap.get(levelName);
    if (itemWorldEntities != null) {
      itemWorldEntities.remove(itemEntity);
    }

    String levelPrefix = '[' + levelName + ']';
    if (itemEntity.getItem().isEmpty()) {
      itemTypeEntityMap.forEach(
          (itemTypeEntityMapKey, itemTypeEntities) -> {
            if (itemTypeEntityMapKey.startsWith(levelPrefix)) {
              itemTypeEntities.remove(itemEntity);
            }
          });
      return;
    }

    Set<ItemEntity> itemTypeEntities = itemTypeEntityMap.get(levelPrefix + getItemName(itemEntity));
    if (itemTypeEntities != null) {
      itemTypeEntities.remove(itemEntity);
    }
  }

  private static String getLevelName(Level level) {
    return level.dimension().identifier().toString();
  }

  static String getItemName(ItemEntity itemEntity) {
    return BuiltInRegistries.ITEM.getKey(itemEntity.getItem().getItem()).toString();
  }

  private static String getItemTypeKey(String levelName, String itemName) {
    return '[' + levelName + ']' + itemName;
  }

  private static boolean isRelevantItemEntity(ItemEntity itemEntity, String itemName) {
    if (itemEntity.getType() != EntityTypes.ITEM
        || itemEntity.getItem().isEmpty()
        || DropProtection.isDecoration(itemEntity)) {
      return false;
    }

    // Create uses its own item entity handling and pseudo entities for interactive blocks.
    return !Constants.MOD_CREATE_LOADED || !itemName.startsWith(Constants.MOD_CREATE_ID + ':');
  }

  private static void verifyItemEntities() {
    log.debug("[Verification] Start verification of tracked item entities ...");

    int removedItemsType = getRemovedItemEntities(itemTypeEntityMap);

    int removedItemsWorld = getRemovedItemEntities(itemWorldEntityMap);

    cleanupEmptySets();

    if (removedItemsType > 0 || removedItemsWorld > 0) {
      log.debug(
          "[Verification] Removed {} items ({} items per type / {} items per world)",
          removedItemsType + removedItemsWorld,
          removedItemsType,
          removedItemsWorld);
    }
  }

  private static void cleanupEmptySets() {
    itemTypeEntityMap.entrySet().removeIf(entry -> entry.getValue().isEmpty());

    itemWorldEntityMap.entrySet().removeIf(entry -> entry.getValue().isEmpty());
  }

  private static int getRemovedItemEntities(Map<String, Set<ItemEntity>> trackedItemEntities) {
    int removedItemEntities = 0;
    for (Set<ItemEntity> itemEntities : trackedItemEntities.values()) {
      Iterator<ItemEntity> itemEntityIterator = itemEntities.iterator();
      while (itemEntityIterator.hasNext()) {
        if (itemEntityIterator.next().isRemoved()) {
          itemEntityIterator.remove();
          removedItemEntities++;
        }
      }
    }
    return removedItemEntities;
  }

  private static boolean shouldMergeItems(
      final ItemEntity itemEntity,
      final ItemStack itemStack,
      final boolean itemCanSeeSky,
      final ItemEntity existingItemEntity,
      final ItemStack existingItemStack,
      final ServerLevel serverLevel) {
    double collectRadius = ItemEntityConfig.collectRadius;
    if (itemEntity.getId() == existingItemEntity.getId()
        || Math.abs(existingItemEntity.getX() - itemEntity.getX()) > collectRadius
        || Math.abs(existingItemEntity.getZ() - itemEntity.getZ()) > collectRadius
        || !hasMergeCapacity(itemEntity, itemStack, existingItemEntity, existingItemStack)
        || DeathDropProtection.isDeathDrop(existingItemEntity)
        || DropProtection.isDecoration(existingItemEntity)) {
      return false;
    }

    double heightDifference = Math.abs(existingItemEntity.getY() - itemEntity.getY());
    boolean isInRange =
        heightDifference <= collectRadius
            || (itemCanSeeSky
                && heightDifference <= OPEN_SKY_MAX_HEIGHT_DIFFERENCE
                && serverLevel.canSeeSky(existingItemEntity.blockPosition()));
    return isInRange && !isSeparatedByBlocks(itemEntity, existingItemEntity, serverLevel);
  }

  private static boolean isSeparatedByBlocks(
      ItemEntity itemEntity, ItemEntity existingItemEntity, ServerLevel serverLevel) {
    Vec3 start = itemEntity.getBoundingBox().getCenter();
    Vec3 end = existingItemEntity.getBoundingBox().getCenter();
    if (!areChunksReady(start, end, serverLevel)) {
      return true;
    }

    BlockHitResult blockHit = findBlockBetween(start, end, itemEntity, serverLevel);
    if (blockHit.getType() == HitResult.Type.MISS) {
      return false;
    }

    // Pistons, leaf decay and Level#destroyBlock spawn the drop before they remove its block.
    return !blockHit.isInside()
        || !blockHit
            .getBlockPos()
            .equals(findBlockBetween(end, start, itemEntity, serverLevel).getBlockPos());
  }

  private static BlockHitResult findBlockBetween(
      Vec3 start, Vec3 end, ItemEntity itemEntity, ServerLevel serverLevel) {
    return serverLevel.clip(
        new ClipContext(
            start, end, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, itemEntity));
  }

  // Join events also fire while a chunk is loading, reading its blocks then would deadlock.
  private static boolean areChunksReady(Vec3 start, Vec3 end, ServerLevel serverLevel) {
    int minChunkX = SectionPos.blockToSectionCoord(Math.min(start.x, end.x));
    int maxChunkX = SectionPos.blockToSectionCoord(Math.max(start.x, end.x));
    int minChunkZ = SectionPos.blockToSectionCoord(Math.min(start.z, end.z));
    int maxChunkZ = SectionPos.blockToSectionCoord(Math.max(start.z, end.z));
    for (int chunkX = minChunkX; chunkX <= maxChunkX; chunkX++) {
      for (int chunkZ = minChunkZ; chunkZ <= maxChunkZ; chunkZ++) {
        if (serverLevel.getChunkSource().getChunkNow(chunkX, chunkZ) == null) {
          return false;
        }
      }
    }
    return true;
  }

  static boolean hasMergeCapacity(
      ItemEntity itemEntity,
      ItemStack itemStack,
      ItemEntity existingItemEntity,
      ItemStack existingItemStack) {
    if (!Objects.equals(
        ((ItemEntityAccessor) itemEntity).getTarget(),
        ((ItemEntityAccessor) existingItemEntity).getTarget())) {
      return false;
    }

    if (!ItemEntityConfig.oversizedStacks) {
      return !OversizedStackManager.hasReserve(existingItemEntity)
          && ItemEntity.areMergable(itemStack, existingItemStack)
          && existingItemStack.getCount() < getMaxMergedStackSize(existingItemStack);
    }

    return !itemStack.isEmpty()
        && !existingItemStack.isEmpty()
        && ItemStack.isSameItemSameComponents(itemStack, existingItemStack)
        && OversizedStackManager.getTotalCount(existingItemEntity)
            < getMaxOversizedCount(existingItemStack);
  }

  static void mergeItemEntities(ItemEntity itemEntity, ItemEntity existingItemEntity) {
    DropProtection.transferProtection(itemEntity, existingItemEntity);
    if (ItemEntityConfig.oversizedStacks) {
      mergeIntoOversizedStack(
          itemEntity, itemEntity.getItem(), existingItemEntity, existingItemEntity.getItem());
    } else {
      mergeItemStacks(
          itemEntity, itemEntity.getItem(), existingItemEntity, existingItemEntity.getItem());
    }
    MergeParticles.queue(existingItemEntity);
  }

  private static void mergeItemStacks(
      ItemEntity itemEntity,
      ItemStack itemStack,
      ItemEntity existingItemEntity,
      ItemStack existingItemStack) {
    ItemStack combinedItemStack =
        ItemEntity.merge(existingItemStack, itemStack, getMaxMergedStackSize(existingItemStack));
    log.debug(
        "[Merging Item Entity] {} with {} and {} items",
        itemEntity,
        existingItemEntity,
        combinedItemStack);

    existingItemEntity.setItem(combinedItemStack);
    ((ItemEntityAccessor) existingItemEntity)
        .setAge(Math.min(existingItemEntity.getAge(), itemEntity.getAge()));

    if (itemStack.isEmpty()) {
      itemEntity.discard();
    } else {
      itemEntity.setItem(itemStack.copy());
    }
  }

  private static void mergeIntoOversizedStack(
      ItemEntity itemEntity,
      ItemStack itemStack,
      ItemEntity existingItemEntity,
      ItemStack existingItemStack) {
    int existingTotalCount = OversizedStackManager.getTotalCount(existingItemEntity);
    int incomingTotalCount = OversizedStackManager.getTotalCount(itemEntity);
    int transferCount =
        Math.min(incomingTotalCount, getMaxOversizedCount(existingItemStack) - existingTotalCount);
    log.debug(
        "[Merging Oversized Item Entity] {} into {} with {} items",
        itemEntity,
        existingItemEntity,
        transferCount);

    OversizedStackManager.setTotalCount(
        existingItemEntity, existingItemStack, existingTotalCount + transferCount);
    ((ItemEntityAccessor) existingItemEntity)
        .setAge(Math.min(existingItemEntity.getAge(), itemEntity.getAge()));

    int remainingCount = incomingTotalCount - transferCount;
    if (remainingCount <= 0) {
      OversizedStackManager.clearReserve(itemEntity);
      itemEntity.discard();
    } else {
      OversizedStackManager.setTotalCount(itemEntity, itemStack, remainingCount);
    }
  }

  private static void moveToLastDrop(
      ItemEntity existingItemEntity, final double x, final double y, final double z) {
    if (ItemEntityConfig.movePositionToLastDrop) {
      existingItemEntity.setPos(
          x, existingItemEntity.getY() + ((y - existingItemEntity.getY()) / 4), z);
    }
  }

  static int getMaxMergedStackSize(ItemStack itemStack) {
    return Math.min(itemStack.getMaxStackSize(), ItemEntityConfig.maxStackSize);
  }

  static int getMaxTotalCount(ItemStack itemStack) {
    return ItemEntityConfig.oversizedStacks
        ? getMaxOversizedCount(itemStack)
        : getMaxMergedStackSize(itemStack);
  }

  private static int getMaxOversizedCount(ItemStack itemStack) {
    return Math.max(getMaxMergedStackSize(itemStack), ItemEntityConfig.maxOversizedCount);
  }
}
