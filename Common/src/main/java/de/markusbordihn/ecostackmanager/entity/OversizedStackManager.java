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

import de.markusbordihn.ecostackmanager.Constants;
import de.markusbordihn.ecostackmanager.accessor.ItemEntityAccessor;
import de.markusbordihn.ecostackmanager.accessor.OversizedStackAccessor;
import java.util.Locale;
import java.util.Queue;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentLinkedQueue;
import net.minecraft.ChatFormatting;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.TextColor;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.entity.Entity.RemovalReason;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.level.storage.TagValueOutput;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

public class OversizedStackManager {

  private static final Logger log = LogManager.getLogger(Constants.LOG_NAME);

  private static final String RESERVE_COUNT_TAG = "EcoStackManagerReserveCount";

  private static final TagKey<Item> VALUABLE_ITEMS =
      TagKey.create(
          Registries.ITEM, Identifier.fromNamespaceAndPath(Constants.MOD_ID, "valuable_items"));

  // Vanilla Entity#checkBelowWorld discards entities 64 blocks below the minimum build height.
  private static final int BELOW_WORLD_DEPTH = 64;

  private static final String LABEL_COUNT_PREFIX = " ×";
  private static final double LABEL_RAISE_IN_BLOCKS = 0.25;
  private static final int DESPAWN_WARNING_TICKS = 30 * 20;

  private static final Set<ItemEntity> oversizedItemEntities = ConcurrentHashMap.newKeySet();
  private static final Queue<PendingRespawn> pendingRespawns = new ConcurrentLinkedQueue<>();

  private OversizedStackManager() {}

  public static void writeReserve(ValueOutput valueOutput, int reserveCount) {
    if (reserveCount <= 0) {
      return;
    }

    valueOutput.putInt(RESERVE_COUNT_TAG, reserveCount);

    // Entity#saveWithoutId stores the derived count label, which must not outlive the mod.
    valueOutput.discard("CustomName");
    valueOutput.discard("CustomNameVisible");
  }

  public static int readReserve(ValueInput valueInput) {
    return Math.max(0, valueInput.getIntOr(RESERVE_COUNT_TAG, 0));
  }

  public static int getReserveCount(ItemEntity itemEntity) {
    return ((OversizedStackAccessor) itemEntity).ecostackmanager$getReserveCount();
  }

  public static boolean hasReserve(ItemEntity itemEntity) {
    return getReserveCount(itemEntity) > 0;
  }

  public static int getTotalCount(ItemEntity itemEntity) {
    return itemEntity.getItem().getCount() + getReserveCount(itemEntity);
  }

  public static void setTotalCount(ItemEntity itemEntity, ItemStack itemStack, int totalCount) {
    int visibleCount = Math.min(totalCount, ItemEntityManager.getMaxMergedStackSize(itemStack));
    int reserveCount = totalCount - visibleCount;
    itemEntity.setItem(itemStack.copyWithCount(visibleCount));
    ((OversizedStackAccessor) itemEntity).ecostackmanager$setReserve(itemStack, reserveCount);
    updateOversizedState(itemEntity, itemStack, reserveCount, totalCount);
  }

  // Limited to pile labels, other mods align named item entities as holograms.
  public static double getLabelRaiseInBlocks(Component customName) {
    boolean isPileLabel =
        customName != null
            && customName.getSiblings().stream()
                .anyMatch(sibling -> sibling.getString().startsWith(LABEL_COUNT_PREFIX));
    return isPileLabel ? LABEL_RAISE_IN_BLOCKS : 0;
  }

  public static void clearReserve(ItemEntity itemEntity) {
    ((OversizedStackAccessor) itemEntity).ecostackmanager$setReserve(ItemStack.EMPTY, 0);
    oversizedItemEntities.remove(itemEntity);
  }

  public static void handleItemJoinWorldEvent(ItemEntity itemEntity) {
    int reserveCount = getReserveCount(itemEntity);
    if (reserveCount <= 0 || itemEntity.isRemoved()) {
      return;
    }

    ItemStack itemStack = itemEntity.getItem();
    updateOversizedState(itemEntity, itemStack, reserveCount, itemStack.getCount() + reserveCount);
  }

  public static void handleItemLeaveWorldEvent(ItemEntity itemEntity, ServerLevel serverLevel) {
    oversizedItemEntities.remove(itemEntity);
    OversizedStackAccessor oversizedStackAccessor = (OversizedStackAccessor) itemEntity;
    int reserveCount = oversizedStackAccessor.ecostackmanager$getReserveCount();
    if (reserveCount <= 0
        || itemEntity.getRemovalReason() != RemovalReason.DISCARDED
        || isLostLikeVanilla(itemEntity, serverLevel)) {
      return;
    }

    ItemStack reserveItem = oversizedStackAccessor.ecostackmanager$getReserveItem();
    pendingRespawns.add(
        new PendingRespawn(serverLevel, createRespawnTag(itemEntity, reserveItem, reserveCount)));
    oversizedStackAccessor.ecostackmanager$setReserve(ItemStack.EMPTY, 0);
    log.debug("[Oversized Stack] Respawning {} reserved {}", reserveCount, reserveItem);
  }

  public static void handleServerTick() {
    respawnPendingItemEntities();
    refillOversizedItemEntities();
  }

  public static void handleServerStopping() {
    oversizedItemEntities.clear();
    pendingRespawns.clear();
  }

  public static int getOversizedStackCount(ServerLevel serverLevel) {
    return (int)
        oversizedItemEntities.stream()
            .filter(itemEntity -> itemEntity.level() == serverLevel)
            .count();
  }

  public static long getReservedItemCount(ServerLevel serverLevel) {
    return oversizedItemEntities.stream()
        .filter(itemEntity -> itemEntity.level() == serverLevel)
        .mapToLong(OversizedStackManager::getReserveCount)
        .sum();
  }

  private static boolean isLostLikeVanilla(ItemEntity itemEntity, ServerLevel serverLevel) {
    return ((OversizedStackAccessor) itemEntity).ecostackmanager$getRemainingLifetimeTicks() <= 0
        || isDestroyedByDamage(itemEntity)
        || itemEntity.getY() < serverLevel.getMinY() - BELOW_WORLD_DEPTH;
  }

  // Vanilla /summon without Health creates drops with 0 health, but only a pickup empties the stack.
  private static boolean isDestroyedByDamage(ItemEntity itemEntity) {
    return ((ItemEntityAccessor) itemEntity).getHealth() <= 0 && !itemEntity.getItem().isEmpty();
  }

  private static CompoundTag createRespawnTag(
      ItemEntity itemEntity, ItemStack reserveItem, int reserveCount) {
    TagValueOutput entityOutput =
        TagValueOutput.createWithContext(ProblemReporter.DISCARDING, itemEntity.registryAccess());
    itemEntity.saveWithoutId(entityOutput);
    entityOutput.discard("UUID");
    entityOutput.discard(RESERVE_COUNT_TAG);

    int visibleCount = Math.min(reserveCount, ItemEntityManager.getMaxMergedStackSize(reserveItem));
    entityOutput.store("Item", ItemStack.CODEC, reserveItem.copyWithCount(visibleCount));
    writeReserve(entityOutput, reserveCount - visibleCount);
    return entityOutput.buildResult();
  }

  private static void respawnPendingItemEntities() {
    PendingRespawn pendingRespawn;
    while ((pendingRespawn = pendingRespawns.poll()) != null) {
      ServerLevel serverLevel = pendingRespawn.serverLevel();
      ItemEntity itemEntity = EntityTypes.ITEM.create(serverLevel, EntitySpawnReason.LOAD);
      if (itemEntity == null) {
        log.error("Unable to respawn reserved items from {}", pendingRespawn.entityTag());
        continue;
      }

      itemEntity.load(
          TagValueInput.create(
              ProblemReporter.DISCARDING,
              serverLevel.registryAccess(),
              pendingRespawn.entityTag()));
      itemEntity.setDeltaMovement(Vec3.ZERO);
      serverLevel.addFreshEntity(itemEntity);
    }
  }

  private static void refillOversizedItemEntities() {
    for (ItemEntity itemEntity : oversizedItemEntities) {
      if (itemEntity.isRemoved()) {
        oversizedItemEntities.remove(itemEntity);
        continue;
      }

      ItemStack itemStack = itemEntity.getItem();
      int reserveCount = getReserveCount(itemEntity);
      if (!itemStack.isEmpty()
          && (reserveCount <= 0
              || itemStack.getCount() < ItemEntityManager.getMaxMergedStackSize(itemStack))) {
        setTotalCount(itemEntity, itemStack, itemStack.getCount() + reserveCount);
      } else if (hasOutdatedLabelColor(itemEntity, itemStack)) {
        updateOversizedState(
            itemEntity, itemStack, reserveCount, itemStack.getCount() + reserveCount);
      }
    }
  }

  private static void updateOversizedState(
      ItemEntity itemEntity, ItemStack itemStack, int reserveCount, int totalCount) {
    if (reserveCount > 0) {
      oversizedItemEntities.add(itemEntity);
      itemEntity.setCustomName(
          itemStack
              .getHoverName()
              .copy()
              .append(LABEL_COUNT_PREFIX + String.format(Locale.ROOT, "%,d", totalCount))
              .withStyle(getLabelColor(itemEntity, itemStack)));
      itemEntity.setCustomNameVisible(true);
    } else if (oversizedItemEntities.remove(itemEntity)) {
      itemEntity.setCustomName(null);
      itemEntity.setCustomNameVisible(false);
    }
  }

  private static boolean hasOutdatedLabelColor(ItemEntity itemEntity, ItemStack itemStack) {
    Component label = itemEntity.getCustomName();
    return label != null
        && !TextColor.fromLegacyFormat(getLabelColor(itemEntity, itemStack))
            .equals(label.getStyle().getColor());
  }

  private static ChatFormatting getLabelColor(ItemEntity itemEntity, ItemStack itemStack) {
    if (((OversizedStackAccessor) itemEntity).ecostackmanager$getRemainingLifetimeTicks()
        <= DESPAWN_WARNING_TICKS) {
      return ChatFormatting.RED;
    }

    if (itemStack.is(VALUABLE_ITEMS)) {
      return ChatFormatting.GOLD;
    }

    return itemStack.getRarity().color();
  }

  private record PendingRespawn(ServerLevel serverLevel, CompoundTag entityTag) {}
}
