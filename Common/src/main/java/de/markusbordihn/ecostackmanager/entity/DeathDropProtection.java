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

import de.markusbordihn.ecostackmanager.config.ItemEntityConfig;
import net.minecraft.world.entity.item.ItemEntity;

public class DeathDropProtection {

  // Entity#addTag is saved with the entity, so the marker survives chunk reloads without a mixin.
  static final String DEATH_DROP_TAG = "eco_stack_manager.death_drop";

  private DeathDropProtection() {}

  public static void markDeathDrop(ItemEntity itemEntity) {
    if (ItemEntityConfig.protectDeathDrops && itemEntity != null) {
      itemEntity.addTag(DEATH_DROP_TAG);
    }
  }

  public static boolean isDeathDrop(ItemEntity itemEntity) {
    return itemEntity.entityTags().contains(DEATH_DROP_TAG);
  }
}
