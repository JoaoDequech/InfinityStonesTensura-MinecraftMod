package com.infinitystones.tensura.mixin.compat;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.Block;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Create's weighted ejector only reacts when the block at the entity's feet position is the ejector. On a physics body
 * (Sable sub-level: Create Aeronautics ships and the Reality Stone's constructs) the body's blocks live elsewhere, so
 * that check always fails and the ejector never launches whoever stands on it. Sable already fixes the same check for
 * basins, saws and seats by asking for the block the entity stands on; this does the same for the ejector, and only
 * when the plain check misses (blocks in the world behave exactly as before). Does nothing without Create.
 */
@Pseudo
@Mixin(targets = "com.simibubi.create.content.logistics.depot.EjectorBlock", remap = false)
public abstract class EjectorOnBodyMixin {
    @WrapOperation(method = "updateEntityAfterFallOn", remap = false, require = 0,
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/Entity;blockPosition()Lnet/minecraft/core/BlockPos;", remap = false))
    private BlockPos infinity$standingOn(Entity entity, Operation<BlockPos> original) {
        BlockPos feet = original.call(entity);
        if (entity.level().getBlockState(feet).is((Block) (Object) this)) return feet;
        BlockPos on = entity.getOnPos();
        return entity.level().getBlockState(on).is((Block) (Object) this) ? on : feet;
    }
}
