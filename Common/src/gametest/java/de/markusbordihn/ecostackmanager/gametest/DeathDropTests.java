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

import com.mojang.authlib.GameProfile;
import de.markusbordihn.ecostackmanager.config.ItemEntityConfig;
import de.markusbordihn.ecostackmanager.entity.DeathDropProtection;
import java.util.List;
import java.util.UUID;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

public final class DeathDropTests {

  private static final double DROP_SEARCH_RADIUS = 4.0;
  private static final int TICKS_PER_SECOND = 20;

  private DeathDropTests() {}

  public static void testPlayerDeathDropsKeepEveryItemAndItsData(GameTestHelper helper) {
    ServerPlayer player = createPlayerInTestArea(helper);
    player.getInventory().setItem(0, new ItemStack(Items.MOSSY_COBBLESTONE, 10));
    player.getInventory().setItem(1, new ItemStack(Items.MOSSY_COBBLESTONE, 10));
    player
        .getInventory()
        .setItem(2, GameTestHelpers.withTestData(new ItemStack(Items.STRING, 5), 7));
    player.getInventory().setItem(3, new ItemStack(Items.STRING, 3));

    List<ItemEntity> deathDrops =
        killAndCollectDrops(helper, player, List.of(Items.MOSSY_COBBLESTONE, Items.STRING));

    GameTestHelpers.assertEquals(
        helper, "Every inventory slot should drop as its own item", 4, deathDrops.size());
    GameTestHelpers.assertTrue(
        helper,
        "Every drop should be marked as death drop",
        deathDrops.stream().allMatch(DeathDropProtection::isDeathDrop));
    GameTestHelpers.assertEquals(
        helper,
        "Death drops of the same type should not merge",
        List.of(10, 10),
        deathDrops.stream()
            .filter(itemEntity -> itemEntity.getItem().is(Items.MOSSY_COBBLESTONE))
            .map(itemEntity -> itemEntity.getItem().getCount())
            .toList());
    GameTestHelpers.assertTrue(
        helper,
        "The death drop with data should keep its data and amount",
        deathDrops.stream()
            .map(ItemEntity::getItem)
            .anyMatch(
                itemStack ->
                    itemStack.is(Items.STRING)
                        && itemStack.getCount() == 5
                        && GameTestHelpers.hasTestData(itemStack, 7)));
    GameTestHelpers.assertTrue(
        helper,
        "The plain death drop should keep its amount without data",
        deathDrops.stream()
            .map(ItemEntity::getItem)
            .anyMatch(
                itemStack ->
                    itemStack.is(Items.STRING)
                        && itemStack.getCount() == 3
                        && !GameTestHelpers.hasTestData(itemStack, 7)));
    GameTestHelpers.killEntities(helper, deathDrops);
    helper.succeed();
  }

  public static void testDeathDropsUseDeathDropDespawnSeconds(GameTestHelper helper) {
    ServerPlayer player = createPlayerInTestArea(helper);
    player.getInventory().setItem(0, new ItemStack(Items.MOSSY_STONE_BRICKS, 10));

    int originalDeathDropDespawnSeconds = ItemEntityConfig.deathDropDespawnSeconds;
    List<ItemEntity> deathDrops;
    try {
      ItemEntityConfig.deathDropDespawnSeconds = 60;
      deathDrops = killAndCollectDrops(helper, player, List.of(Items.MOSSY_STONE_BRICKS));
    } finally {
      ItemEntityConfig.deathDropDespawnSeconds = originalDeathDropDespawnSeconds;
    }

    GameTestHelpers.assertEquals(helper, "The death drop should exist", 1, deathDrops.size());
    GameTestHelpers.assertEquals(
        helper,
        "A death drop with 60 seconds despawn time should start with the matching age",
        (ItemEntityConfig.VANILLA_DESPAWN_SECONDS - 60) * TICKS_PER_SECOND,
        deathDrops.get(0).getAge());
    GameTestHelpers.killEntities(helper, deathDrops);
    helper.succeed();
  }

  // Forge 1.20.1 GameTestHelper#makeMockServerPlayerInLevel fails in
  // NetworkHooks#sendMCRegistryPackets because the mock connection has no channel, so the player
  // joins the level directly without the player list.
  private static ServerPlayer createPlayerInTestArea(GameTestHelper helper) {
    ServerLevel serverLevel = helper.getLevel();
    ServerPlayer player =
        new ServerPlayer(
            serverLevel.getServer(),
            serverLevel,
            new GameProfile(UUID.randomUUID(), "test-death-drop-player"));
    new ServerGamePacketListenerImpl(
        serverLevel.getServer(), new Connection(PacketFlow.SERVERBOUND), player);
    Vec3 position = helper.absoluteVec(new Vec3(1.5, 1.0, 1.5));
    player.moveTo(position.x, position.y, position.z);
    serverLevel.addNewPlayer(player);
    return player;
  }

  private static List<ItemEntity> killAndCollectDrops(
      GameTestHelper helper, ServerPlayer player, List<Item> droppedItems) {
    AABB dropArea = player.getBoundingBox().inflate(DROP_SEARCH_RADIUS);
    player.kill();
    helper.getLevel().removePlayerImmediately(player, Entity.RemovalReason.DISCARDED);
    return helper
        .getLevel()
        .getEntitiesOfClass(
            ItemEntity.class,
            dropArea,
            itemEntity -> droppedItems.contains(itemEntity.getItem().getItem()));
  }
}
