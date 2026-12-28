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

package de.markusbordihn.ecostackmanager.gametest;

import de.markusbordihn.ecostackmanager.entity.DeathDropProtection;
import de.markusbordihn.ecostackmanager.entity.DropCollector;
import de.markusbordihn.ecostackmanager.entity.OversizedStackManager;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;

public final class DropCollectTests {

  private static final int COLLECT_RADIUS = 4;
  private static final int UNPICKABLE_PICKUP_DELAY = 32767;

  private DropCollectTests() {}

  private static ItemEntity spawnItem(GameTestHelper helper, Item item, Vec3 position) {
    ServerLevel serverLevel = helper.getLevel();
    ItemEntity itemEntity =
        new ItemEntity(serverLevel, position.x, position.y, position.z, item.getDefaultInstance());
    serverLevel.addFreshEntity(itemEntity);
    return itemEntity;
  }

  private static ExperienceOrb spawnExperienceOrb(
      GameTestHelper helper, Vec3 position, boolean floating) {
    ServerLevel serverLevel = helper.getLevel();
    ExperienceOrb experienceOrb =
        new ExperienceOrb(serverLevel, position.x, position.y, position.z, 3);
    experienceOrb.setNoGravity(floating);
    serverLevel.addFreshEntity(experienceOrb);
    return experienceOrb;
  }

  public static void testOnlyPickableDropsWithinRadiusAreCollected(GameTestHelper helper) {
    Vec3 targetPosition = helper.absoluteVec(new Vec3(1.5, 2.0, 1.5));
    ItemEntity nearItem = spawnItem(helper, Items.DIRT, targetPosition.add(1.0, 0.0, 0.0));
    OversizedStackManager.setTotalCount(nearItem, nearItem.getItem(), 100);
    ItemEntity farItem = spawnItem(helper, Items.STONE, targetPosition.add(10.0, 0.0, 0.0));
    ItemEntity displayItem = spawnItem(helper, Items.SAND, targetPosition.add(0.0, 0.0, 1.0));
    displayItem.setPickUpDelay(UNPICKABLE_PICKUP_DELAY);
    ItemEntity floatingItem = spawnItem(helper, Items.GRAVEL, targetPosition.add(0.0, 0.0, -1.0));
    floatingItem.setNoGravity(true);
    Vec3 floatingItemPosition = floatingItem.position();
    ItemEntity namedItem = spawnItem(helper, Items.INK_SAC, targetPosition.add(-1.0, 0.0, 0.0));
    namedItem.setCustomName(Component.literal("Named"));
    Vec3 namedItemPosition = namedItem.position();
    ItemEntity deathDrop = spawnItem(helper, Items.CHARCOAL, targetPosition.add(1.0, 0.0, 1.0));
    DeathDropProtection.markDeathDrop(deathDrop);
    deathDrop.setUnlimitedLifetime();
    ExperienceOrb experienceOrb =
        spawnExperienceOrb(helper, targetPosition.add(1.0, 0.0, -1.0), false);
    ExperienceOrb floatingOrb =
        spawnExperienceOrb(helper, targetPosition.add(-1.0, 0.0, -1.0), true);
    Vec3 floatingOrbPosition = floatingOrb.position();
    Vec3 farItemPosition = farItem.position();
    Vec3 displayItemPosition = displayItem.position();

    DropCollector.CollectedDrops collectedDrops =
        DropCollector.collect(helper.getLevel(), targetPosition, COLLECT_RADIUS);

    GameTestHelpers.assertEquals(
        helper,
        "A pile of 100 items, a single item and one orb should be collected",
        new DropCollector.CollectedDrops(2, 101, 1),
        collectedDrops);
    GameTestHelpers.assertEquals(
        helper,
        "A death drop that never despawns should be at the target",
        targetPosition,
        deathDrop.position());
    GameTestHelpers.assertEquals(
        helper, "Near orb should be at the target", targetPosition, experienceOrb.position());
    GameTestHelpers.assertEquals(
        helper, "Floating orb should stay in place", floatingOrbPosition, floatingOrb.position());
    GameTestHelpers.assertEquals(
        helper, "Named item should stay in place", namedItemPosition, namedItem.position());
    GameTestHelpers.assertEquals(
        helper, "Near drop should be at the target", targetPosition, nearItem.position());
    GameTestHelpers.assertEquals(
        helper, "Far drop should stay in place", farItemPosition, farItem.position());
    GameTestHelpers.assertEquals(
        helper, "Unpickable drop should stay in place", displayItemPosition, displayItem.position());
    GameTestHelpers.assertEquals(
        helper,
        "Floating decoration should stay in place",
        floatingItemPosition,
        floatingItem.position());
    namedItem.discard();
    deathDrop.discard();
    experienceOrb.discard();
    floatingOrb.discard();
    floatingItem.discard();
    OversizedStackManager.clearReserve(nearItem);
    nearItem.discard();
    farItem.discard();
    displayItem.discard();
    helper.succeed();
  }
}
