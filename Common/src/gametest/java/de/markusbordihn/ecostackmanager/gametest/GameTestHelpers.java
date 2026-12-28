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

package de.markusbordihn.ecostackmanager.gametest;

import de.markusbordihn.ecostackmanager.entity.OversizedStackManager;
import it.unimi.dsi.fastutil.ints.Int2ObjectMap;
import java.lang.reflect.Field;
import java.util.List;
import java.util.Objects;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ChunkMap;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.entity.EntityTickList;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

public final class GameTestHelpers {

  private static final BlockPos TEST_STRUCTURE_SIZE = new BlockPos(3, 3, 3);
  private static final String TEST_DATA_KEY = "eco_stack_manager_test_data";
  private static final double POSITION_TOLERANCE = 1.0E-6;

  private GameTestHelpers() {}

  public static void assertTrue(GameTestHelper helper, String message, boolean condition) {
    if (!condition) {
      helper.fail(message);
    }
  }

  public static void assertFalse(GameTestHelper helper, String message, boolean condition) {
    if (condition) {
      helper.fail(message);
    }
  }

  public static void assertNotNull(GameTestHelper helper, String message, Object object) {
    if (object == null) {
      helper.fail(message);
    }
  }

  public static void assertEquals(
      GameTestHelper helper, String message, Object expected, Object actual) {
    if (!Objects.equals(expected, actual)) {
      helper.fail(message + " (expected=" + expected + ", actual=" + actual + ")");
    }
  }

  public static <T extends Entity> List<T> getLivingEntities(
      GameTestHelper helper, Class<T> entityClass) {
    AABB testBounds =
        new AABB(
            Vec3.atLowerCornerOf(helper.absolutePos(BlockPos.ZERO)),
            Vec3.atLowerCornerOf(helper.absolutePos(TEST_STRUCTURE_SIZE)));
    return helper.getLevel().getEntitiesOfClass(entityClass, testBounds, Entity::isAlive);
  }

  public static boolean isNear(Vec3 expected, Vec3 actual) {
    return expected.distanceToSqr(actual) < POSITION_TOLERANCE * POSITION_TOLERANCE;
  }

  public static ItemEntity spawnItemStack(GameTestHelper helper, ItemStack itemStack) {
    ItemEntity itemEntity = createItemEntity(helper, itemStack);
    helper.getLevel().addFreshEntity(itemEntity);
    return itemEntity;
  }

  public static ItemEntity spawnRestoredItemStack(GameTestHelper helper, ItemStack itemStack) {
    ItemEntity restoredItemEntity = createItemEntity(helper, ItemStack.EMPTY);
    restoredItemEntity.restoreFrom(createItemEntity(helper, itemStack));
    helper.getLevel().addFreshEntity(restoredItemEntity);
    return restoredItemEntity;
  }

  public static ItemEntity createItemEntity(GameTestHelper helper, ItemStack itemStack) {
    Vec3 position = helper.absoluteVec(new Vec3(1.5, 2.0, 1.5));
    ItemEntity itemEntity =
        new ItemEntity(helper.getLevel(), position.x, position.y, position.z, itemStack);
    itemEntity.setDeltaMovement(Vec3.ZERO);
    return itemEntity;
  }

  public static int countItems(List<ItemEntity> itemEntities) {
    return itemEntities.stream().mapToInt(OversizedStackManager::getTotalCount).sum();
  }

  public static ItemStack withTestData(ItemStack itemStack, int testData) {
    CompoundTag compoundTag = new CompoundTag();
    compoundTag.putInt(TEST_DATA_KEY, testData);
    itemStack.set(DataComponents.CUSTOM_DATA, CustomData.of(compoundTag));
    return itemStack;
  }

  public static boolean hasTestData(ItemStack itemStack, int testData) {
    CustomData customData = itemStack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY);
    return customData.contains(TEST_DATA_KEY)
        && customData.copyTag().getInt(TEST_DATA_KEY) == testData;
  }

  public static void killEntities(GameTestHelper helper, List<? extends Entity> entities) {
    entities.forEach(Entity::kill);
  }

  public static boolean isInEntityTickList(GameTestHelper helper, Entity entity) {
    Field entityTickListField = findFieldByType(ServerLevel.class, EntityTickList.class);
    try {
      entityTickListField.setAccessible(true);
      return ((EntityTickList) entityTickListField.get(helper.getLevel())).contains(entity);
    } catch (IllegalAccessException e) {
      throw new IllegalStateException("Unable to read the entity tick list", e);
    }
  }

  public static Object getClientTracker(GameTestHelper helper, Entity entity) {
    Field trackedEntitiesField = findFieldByType(ChunkMap.class, Int2ObjectMap.class);
    try {
      trackedEntitiesField.setAccessible(true);
      ChunkMap chunkMap = helper.getLevel().getChunkSource().chunkMap;
      return ((Int2ObjectMap<?>) trackedEntitiesField.get(chunkMap)).get(entity.getId());
    } catch (IllegalAccessException e) {
      throw new IllegalStateException("Unable to read the tracked entities", e);
    }
  }

  private static Field findFieldByType(Class<?> ownerType, Class<?> fieldType) {
    for (Field field : ownerType.getDeclaredFields()) {
      if (field.getType() == fieldType) {
        return field;
      }
    }
    throw new IllegalStateException(
        ownerType.getName() + " has no field of type " + fieldType.getName());
  }
}
