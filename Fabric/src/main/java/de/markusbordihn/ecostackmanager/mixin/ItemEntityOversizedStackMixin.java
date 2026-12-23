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

import de.markusbordihn.ecostackmanager.accessor.OversizedStackAccessor;
import de.markusbordihn.ecostackmanager.entity.OversizedStackManager;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ItemEntity.class)
public abstract class ItemEntityOversizedStackMixin implements OversizedStackAccessor {

  @Shadow @Final private static int LIFETIME;

  @Unique private int ecostackmanager$reserveCount;
  @Unique private ItemStack ecostackmanager$reserveItem = ItemStack.EMPTY;

  @Inject(method = "addAdditionalSaveData", at = @At("TAIL"))
  private void ecostackmanager$saveReserve(ValueOutput valueOutput, CallbackInfo callbackInfo) {
    OversizedStackManager.writeReserve(valueOutput, this.ecostackmanager$reserveCount);
  }

  @Inject(method = "readAdditionalSaveData", at = @At("TAIL"))
  private void ecostackmanager$readReserve(ValueInput valueInput, CallbackInfo callbackInfo) {
    this.ecostackmanager$setReserve(
        ((ItemEntity) (Object) this).getItem(), OversizedStackManager.readReserve(valueInput));
  }

  @Override
  public int ecostackmanager$getReserveCount() {
    return this.ecostackmanager$reserveCount;
  }

  @Override
  public ItemStack ecostackmanager$getReserveItem() {
    return this.ecostackmanager$reserveItem;
  }

  @Override
  public void ecostackmanager$setReserve(ItemStack reserveItem, int reserveCount) {
    boolean hasReserve = reserveCount > 0 && !reserveItem.isEmpty();
    this.ecostackmanager$reserveCount = hasReserve ? reserveCount : 0;
    this.ecostackmanager$reserveItem = hasReserve ? reserveItem.copyWithCount(1) : ItemStack.EMPTY;
  }

  @Override
  public int ecostackmanager$getRemainingLifetimeTicks() {
    return LIFETIME - ((ItemEntity) (Object) this).getAge();
  }
}
