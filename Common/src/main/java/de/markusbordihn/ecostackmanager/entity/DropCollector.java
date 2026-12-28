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

import java.util.ArrayList;
import java.util.List;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

public final class DropCollector {

  private DropCollector() {}

  public static CollectedDrops collect(ServerLevel serverLevel, Vec3 targetPosition, int radius) {
    AABB searchArea = AABB.ofSize(targetPosition, radius * 2.0d, radius * 2.0d, radius * 2.0d);
    List<ItemEntity> itemEntities =
        serverLevel.getEntitiesOfClass(
            ItemEntity.class,
            searchArea,
            itemEntity ->
                itemEntity.getType() == EntityTypes.ITEM
                    && itemEntity.isAlive()
                    && !itemEntity.hasPickUpDelay()
                    && !DropProtection.isDecoration(itemEntity));
    List<ExperienceOrb> experienceOrbs =
        serverLevel.getEntitiesOfClass(
            ExperienceOrb.class,
            searchArea,
            experienceOrb ->
                experienceOrb.isAlive() && !DropProtection.isDecoration(experienceOrb));

    List<Entity> collectableEntities = new ArrayList<>(itemEntities);
    collectableEntities.addAll(experienceOrbs);
    for (Entity collectableEntity : collectableEntities) {
      collectableEntity.teleportTo(targetPosition.x, targetPosition.y, targetPosition.z);
      collectableEntity.setDeltaMovement(Vec3.ZERO);
    }
    return new CollectedDrops(
        itemEntities.size(),
        itemEntities.stream().mapToLong(OversizedStackManager::getTotalCount).sum(),
        experienceOrbs.size());
  }

  public record CollectedDrops(int dropCount, long itemCount, int experienceOrbCount) {}
}
