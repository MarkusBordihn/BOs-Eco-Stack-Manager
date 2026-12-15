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

package de.markusbordihn.ecostackmanager.mixin;

import de.markusbordihn.ecostackmanager.entity.DeathDropProtection;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(LivingEntity.class)
public abstract class PlayerDeathDropMixin {

  // Forge 66 Player#drop replaces the captured drop list, so LivingDropsEvent misses these drops.
  @Inject(
      method =
          "createItemStackToDrop(Lnet/minecraft/world/item/ItemStack;ZZ)"
              + "Lnet/minecraft/world/entity/item/ItemEntity;",
      at = @At("RETURN"))
  private void ecostackmanager$markDeathDrop(
      ItemStack itemStack,
      boolean dropAround,
      boolean includeThrowerName,
      CallbackInfoReturnable<ItemEntity> callbackInfo) {
    if (dropAround && (Object) this instanceof Player player && player.isDeadOrDying()) {
      DeathDropProtection.markDeathDrop(callbackInfo.getReturnValue());
    }
  }
}
