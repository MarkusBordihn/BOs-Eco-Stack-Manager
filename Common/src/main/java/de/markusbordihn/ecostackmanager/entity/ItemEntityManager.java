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
import java.util.Iterator;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

public class ItemEntityManager {

  private static final Logger log = LogManager.getLogger(Constants.LOG_NAME);

  private static final double OPEN_SKY_MAX_HEIGHT_DIFFERENCE = 16.0d;
  private static final int PROTECTED_ITEM_REMOVAL_LIMIT_FACTOR = 2;
  static final int NEVER_PICK_UP_DELAY = 32767;

  private static final Map<String, Set<ItemEntity>> itemTypeEntityMap = new ConcurrentHashMap<>();
  private static final Map<String, Set<ItemEntity>> itemWorldEntityMap = new ConcurrentHashMap<>();

  private static int itemEntityVerificationCounter = 0;

  private ItemEntityManager() {}

  public static void handleServerStopping() {
    itemTypeEntityMap.clear();
    itemWorldEntityMap.clear();
    itemEntityVerificationCounter = 0;
  }

  public static int getTrackedItemEntityCount(ServerLevel serverLevel) {
    Set<ItemEntity> itemWorldEntities =
        itemWorldEntityMap.get(serverLevel.dimension().location().toString());
    return itemWorldEntities == null ? 0 : itemWorldEntities.size();
  }

  public static boolean handleItemJoinWorldEvent(
      ItemEntity itemEntity, ServerLevel serverLevel, boolean loadedFromDisk) {
    if (itemEntity == null || itemEntity.isRemoved()) {
      return false;
    }

    String levelName = serverLevel.dimension().location().toString();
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

    addItemToTrackingAndEnforceLimits(itemEntity, levelName, itemTypeEntities, !loadedFromDisk);

    if (++itemEntityVerificationCounter >= ItemEntityConfig.verificationCycle) {
      verifyItemEntities();
      itemEntityVerificationCounter = 0;
    }

    return itemEntity.isRemoved();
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

  private static boolean isItemEntityMergeable(ItemEntity itemEntity) {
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
        if (ItemEntityConfig.oversizedStacks) {
          mergeIntoOversizedStack(itemEntity, itemStack, existingItemEntity, existingItemStack);
        } else {
          mergeItemStacks(itemEntity, itemStack, existingItemEntity, existingItemStack);
        }
        moveToLastDrop(existingItemEntity, x, y, z);
        if (itemEntity.isRemoved()) {
          return true;
        }
      }
    }
    return false;
  }

  private static void addItemToTrackingAndEnforceLimits(
      ItemEntity itemEntity,
      String levelName,
      Set<ItemEntity> itemTypeEntities,
      boolean enforceLimits) {
    Set<ItemEntity> itemWorldEntities =
        itemWorldEntityMap.computeIfAbsent(levelName, worldName -> new LinkedHashSet<>());
    itemWorldEntities.add(itemEntity);
    if (enforceLimits) {
      enforceWorldItemLimit(itemWorldEntities, levelName);
    }

    itemTypeEntities.add(itemEntity);
    if (enforceLimits) {
      enforceTypeItemLimit(itemTypeEntities, itemWorldEntities);
    }
  }

  private static void enforceWorldItemLimit(Set<ItemEntity> itemWorldEntities, String levelName) {
    int limit = ItemEntityConfig.maxNumberOfItemsPerWorld;
    if (limit <= 0 || itemWorldEntities.size() <= limit) {
      return;
    }

    ItemEntity removalCandidate = findRemovalCandidate(itemWorldEntities, limit);
    if (removalCandidate == null) {
      return;
    }

    log.debug(
        "[Item Entity World Limit {}] Removing item {}", itemWorldEntities.size(), removalCandidate);
    removalCandidate.discard();
    itemWorldEntities.remove(removalCandidate);
    Set<ItemEntity> itemTypeEntities =
        itemTypeEntityMap.get(getItemTypeKey(levelName, getItemName(removalCandidate)));
    if (itemTypeEntities != null) {
      itemTypeEntities.remove(removalCandidate);
    }
  }

  private static void enforceTypeItemLimit(
      Set<ItemEntity> itemTypeEntities, Set<ItemEntity> itemWorldEntities) {
    int limit = ItemEntityConfig.maxNumberOfItemsPerType;
    if (limit <= 0 || itemTypeEntities.size() <= limit) {
      return;
    }

    ItemEntity removalCandidate = findRemovalCandidate(itemTypeEntities, limit);
    if (removalCandidate == null) {
      return;
    }

    log.debug(
        "[Item Entity Type Limit {}] Removing item {}", itemTypeEntities.size(), removalCandidate);
    removalCandidate.discard();
    itemTypeEntities.remove(removalCandidate);
    itemWorldEntities.remove(removalCandidate);
  }

  private static ItemEntity findRemovalCandidate(Set<ItemEntity> itemEntities, int limit) {
    ItemEntity oldestProtectedItemEntity = null;
    for (ItemEntity itemEntity : itemEntities) {
      if (OversizedStackManager.hasReserve(itemEntity)) {
        continue;
      }
      if (!isProtected(itemEntity.getItem())) {
        return itemEntity;
      }
      if (oldestProtectedItemEntity == null) {
        oldestProtectedItemEntity = itemEntity;
      }
    }

    if (itemEntities.size() <= limit * PROTECTED_ITEM_REMOVAL_LIMIT_FACTOR) {
      return null;
    }

    return oldestProtectedItemEntity;
  }

  private static boolean isProtected(ItemStack itemStack) {
    return !itemStack.getComponentsPatch().isEmpty();
  }

  public static void handleItemLeaveWorldEvent(ItemEntity itemEntity, ServerLevel serverLevel) {
    if (itemEntity == null) {
      return;
    }

    String levelName = serverLevel.dimension().location().toString();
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

  static String getItemName(ItemEntity itemEntity) {
    return BuiltInRegistries.ITEM.getKey(itemEntity.getItem().getItem()).toString();
  }

  private static String getItemTypeKey(String levelName, String itemName) {
    return '[' + levelName + ']' + itemName;
  }

  private static boolean isRelevantItemEntity(ItemEntity itemEntity, String itemName) {
    if (itemEntity.getItem().isEmpty()
        || (itemEntity.hasCustomName() && !OversizedStackManager.hasReserve(itemEntity))
        || isDisplayItem(itemEntity)) {
      return false;
    }

    // Create uses its own item entity handling and pseudo entities for interactive blocks.
    return !Constants.MOD_CREATE_LOADED || !itemName.startsWith(Constants.MOD_CREATE_ID + ':');
  }

  private static boolean isDisplayItem(ItemEntity itemEntity) {
    return ((ItemEntityAccessor) itemEntity).getPickupDelay() == NEVER_PICK_UP_DELAY;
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
        || !hasMergeCapacity(itemEntity, itemStack, existingItemEntity, existingItemStack)) {
      return false;
    }

    double heightDifference = Math.abs(existingItemEntity.getY() - itemEntity.getY());
    return heightDifference <= collectRadius
        || (itemCanSeeSky
            && heightDifference <= OPEN_SKY_MAX_HEIGHT_DIFFERENCE
            && serverLevel.canSeeSky(existingItemEntity.blockPosition()));
  }

  private static boolean hasMergeCapacity(
      ItemEntity itemEntity,
      ItemStack itemStack,
      ItemEntity existingItemEntity,
      ItemStack existingItemStack) {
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

  private static int getMaxOversizedCount(ItemStack itemStack) {
    return Math.max(getMaxMergedStackSize(itemStack), ItemEntityConfig.maxOversizedCount);
  }
}
