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
import java.util.List;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;

public class DropProtection {

  static final int NEVER_PICK_UP_DELAY = 32767;
  static final int UNLIMITED_AGE = Short.MIN_VALUE;

  // Entity#addTag is saved with the entity, so the marker survives chunk reloads without a mixin.
  static final String PROTECTED_DROP_TAG = "eco_stack_manager.protected_drop";
  static final String NEVER_DESPAWNS_TAG = "eco_stack_manager.never_despawns";

  // Adaptive Performance Tweaks tags player and container drops, these are no decoration.
  private static final List<String> DROP_TAG_PREFIXES = List.of(Constants.MOD_ID, "aptweaks");

  private DropProtection() {}

  public static Entity protectContainerDrop(Entity entity) {
    entity.addTag(PROTECTED_DROP_TAG);
    return entity;
  }

  public static void protectPlayerDrop(Player player, ItemEntity itemEntity) {
    if (itemEntity != null && !player.isDeadOrDying()) {
      itemEntity.addTag(PROTECTED_DROP_TAG);
    }
  }

  public static boolean isProtectedDrop(ItemEntity itemEntity) {
    return itemEntity.entityTags().contains(PROTECTED_DROP_TAG);
  }

  public static void transferProtection(
      ItemEntity sourceItemEntity, ItemEntity targetItemEntity) {
    if (isProtectedDrop(sourceItemEntity)) {
      targetItemEntity.addTag(PROTECTED_DROP_TAG);
    }
    if (DeathDropProtection.isDeathDrop(sourceItemEntity)) {
      targetItemEntity.addTag(DeathDropProtection.DEATH_DROP_TAG);
    }
    if (sourceItemEntity.entityTags().contains(NEVER_DESPAWNS_TAG)) {
      targetItemEntity.addTag(NEVER_DESPAWNS_TAG);
    }
  }

  static boolean isExemptFromLimits(ItemEntity itemEntity) {
    return isProtectedDrop(itemEntity) || !itemEntity.getItem().getComponentsPatch().isEmpty();
  }

  static boolean isDecoration(ItemEntity itemEntity) {
    return (itemEntity.hasCustomName() && !OversizedStackManager.hasReserve(itemEntity))
        || isFixedInPlace(itemEntity)
        || ((ItemEntityAccessor) itemEntity).getPickupDelay() == NEVER_PICK_UP_DELAY
        || hasForeignTag(itemEntity)
        || hasForeignUnlimitedLifetime(itemEntity);
  }

  private static boolean hasForeignUnlimitedLifetime(ItemEntity itemEntity) {
    return itemEntity.getAge() == UNLIMITED_AGE
        && !itemEntity.entityTags().contains(NEVER_DESPAWNS_TAG)
        && !DeathDropProtection.isDeathDrop(itemEntity)
        && !ItemDespawnManager.neverDespawns(itemEntity);
  }

  static boolean isDecoration(ExperienceOrb experienceOrb) {
    return experienceOrb.hasCustomName() || isFixedInPlace(experienceOrb);
  }

  private static boolean isFixedInPlace(Entity entity) {
    return entity.isPermanentlyInvulnerable() || entity.isNoGravity();
  }

  private static boolean hasForeignTag(ItemEntity itemEntity) {
    return itemEntity.entityTags().stream()
        .anyMatch(tag -> DROP_TAG_PREFIXES.stream().noneMatch(tag::startsWith));
  }
}
