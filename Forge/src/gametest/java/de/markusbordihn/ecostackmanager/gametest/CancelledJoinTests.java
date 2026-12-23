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

import java.util.List;
import java.util.function.Consumer;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraftforge.eventbus.api.EventPriority;

public final class CancelledJoinTests {

  private CancelledJoinTests() {}

  public static void testDropCancelledByAnotherModTakesNoItems(GameTestHelper helper) {
    ItemEntity cancelledDrop =
        GameTestHelpers.createItemEntity(helper, new ItemStack(Items.BOWL));
    ExperienceOrb cancelledOrb = createExperienceOrb(helper);
    Consumer<EntityJoinLevelEvent> otherMod =
        event -> {
          if (event.getEntity() == cancelledDrop || event.getEntity() == cancelledOrb) {
            event.setCanceled(true);
          }
        };
    MinecraftForge.EVENT_BUS.addListener(
        EventPriority.NORMAL, false, EntityJoinLevelEvent.class, otherMod);
    helper.getLevel().addFreshEntity(cancelledDrop);
    helper.getLevel().addFreshEntity(cancelledOrb);
    MinecraftForge.EVENT_BUS.unregister(otherMod);

    ItemEntity nextDrop = GameTestHelpers.spawnItemStack(helper, new ItemStack(Items.BOWL));
    GameTestHelpers.assertTrue(
        helper,
        "A drop must not merge into a drop that never joined the level",
        nextDrop.isAlive());

    ExperienceOrb nextOrb = createExperienceOrb(helper);
    helper.getLevel().addFreshEntity(nextOrb);
    GameTestHelpers.assertTrue(
        helper,
        "An orb must not merge into an orb that never joined the level",
        nextOrb.isAlive());
    GameTestHelpers.killEntities(helper, List.of(nextDrop, nextOrb));
    helper.succeed();
  }

  private static ExperienceOrb createExperienceOrb(GameTestHelper helper) {
    Vec3 position = helper.absoluteVec(new Vec3(1.5, 2.0, 1.5));
    return new ExperienceOrb(helper.getLevel(), position.x, position.y, position.z, 3);
  }
}
