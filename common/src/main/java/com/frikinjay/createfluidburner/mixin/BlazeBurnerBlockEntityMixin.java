package com.frikinjay.createfluidburner.mixin;

import com.frikinjay.createfluidburner.Constants;
import com.frikinjay.createfluidburner.IFluidBurner;
import com.frikinjay.createfluidburner.config.FluidBurnerConfig;
import com.frikinjay.createfluidburner.config.FluidFuelSettings;
import com.zurrtum.create.api.behaviour.BlockEntityBehaviour;
import com.zurrtum.create.content.processing.burner.BlazeBurnerBlock;
import com.zurrtum.create.content.processing.burner.BlazeBurnerBlockEntity;
import com.zurrtum.create.foundation.blockEntity.SmartBlockEntity;
import com.zurrtum.create.foundation.blockEntity.behaviour.fluid.SmartFluidTankBehaviour;
import com.zurrtum.create.infrastructure.fluids.FluidStack;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyConstant;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.List;

@Mixin(BlazeBurnerBlockEntity.class)
public abstract class BlazeBurnerBlockEntityMixin extends SmartBlockEntity implements IFluidBurner {

    @Shadow(remap = false)
    protected BlazeBurnerBlockEntity.FuelType activeFuel;

    @Shadow(remap = false)
    protected int remainingBurnTime;

    @Unique
    private int createfluidburner$cachedFallbackBurntime = 0;

    @Unique
    private SmartFluidTankBehaviour createfluidburner$tankBehaviour;

    public BlazeBurnerBlockEntityMixin(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    @Shadow(remap = false)
    public abstract void updateBlockState();

    @Shadow(remap = false)
    protected abstract void playSound();

    @Shadow(remap = false)
    public abstract BlazeBurnerBlock.HeatLevel getHeatLevelFromBlock();

    @Shadow(remap = false)
    public abstract void spawnParticleBurst(boolean b);

    @Inject(method = "addBehaviours", at = @At("TAIL"), remap = false)
    public void createfluidburner$addFluidTank(List<BlockEntityBehaviour<?>> behaviours, CallbackInfo ci) {
        this.createfluidburner$tankBehaviour = SmartFluidTankBehaviour.single((BlazeBurnerBlockEntity)(Object)this, 81000)
                .allowInsertion()
                .allowExtraction();
        behaviours.add(this.createfluidburner$tankBehaviour);
    }

    @Override
    public SmartFluidTankBehaviour createfluidburner$getTankBehaviour() {
        return this.createfluidburner$tankBehaviour;
    }

    @Unique
    private boolean createfluidburner$tryConsumeFluid() {
        if (this.createfluidburner$tankBehaviour == null || this.createfluidburner$tankBehaviour.isEmpty() || this.level == null) {
            return false;
        }

        FluidStack currentFluid = this.createfluidburner$tankBehaviour.getPrimaryHandler().getFluid();
        Identifier fluidId = BuiltInRegistries.FLUID.getKey(currentFluid.getFluid());
        FluidFuelSettings settings = FluidBurnerConfig.getSettings(fluidId);

        if (settings == null) {
            return false;
        }

        int requiredAmount = settings.amountRequired > 0 ? settings.amountRequired : 81000;

        if (currentFluid.getAmount() < requiredAmount) {
            return false;
        }

        BlazeBurnerBlockEntity.FuelType newFuel;
        int newBurnTime;

        if (settings.superheattime > 0) {
            newBurnTime = settings.superheattime;
            newFuel = BlazeBurnerBlockEntity.FuelType.SPECIAL;
        } else {
            newBurnTime = settings.burntime;
            newFuel = BlazeBurnerBlockEntity.FuelType.NORMAL;
            this.createfluidburner$cachedFallbackBurntime = settings.burntime;
        }

        if (newFuel.ordinal() < this.activeFuel.ordinal()) {
            return true;
        } else if (this.activeFuel == BlazeBurnerBlockEntity.FuelType.SPECIAL && this.remainingBurnTime > 20) {
            return true;
        } else {
            if (newFuel == this.activeFuel) {
                if (this.remainingBurnTime + newBurnTime > BlazeBurnerBlockEntity.MAX_HEAT_CAPACITY) {
                    return false;
                }
                newBurnTime = Mth.clamp(this.remainingBurnTime + newBurnTime, 0, BlazeBurnerBlockEntity.MAX_HEAT_CAPACITY);
            }

            this.activeFuel = newFuel;
            this.remainingBurnTime = newBurnTime;

            if (this.level.isClientSide()) {
                this.spawnParticleBurst(this.activeFuel == BlazeBurnerBlockEntity.FuelType.SPECIAL);
            } else {
                BlazeBurnerBlock.HeatLevel prev = this.getHeatLevelFromBlock();
                this.playSound();
                this.updateBlockState();

                if (prev != this.getHeatLevelFromBlock()) {
                    this.level.playSound((Player)null, this.getBlockPos(), SoundEvents.BLAZE_AMBIENT, SoundSource.BLOCKS, 0.125F + this.level.getRandom().nextFloat() * 0.125F, 1.15F - this.level.getRandom().nextFloat() * 0.25F);
                }
            }

            this.createfluidburner$tankBehaviour.getPrimaryHandler().setFluid(FluidStack.EMPTY);
            return true;
        }
    }

    @Inject(at = @At(value = "INVOKE", target = "Lcom/zurrtum/create/content/processing/burner/BlazeBurnerBlockEntity;updateBlockState()V", shift = At.Shift.BEFORE, ordinal = 1), method = "tick", remap = false)
    public void createfluidburner$appendTick(CallbackInfo ci) {
        if (this.remainingBurnTime <= 0) {
            try {
                this.createfluidburner$tryConsumeFluid();
            } catch (Exception e) {
                Constants.LOG.error("Error consuming fluid in Blaze Burner", e);
            }
        }
    }

    @ModifyConstant(method = "tick", constant = @Constant(intValue = 5000), remap = false)
    public int createfluidburner$modifyDowngradeBurntime(int constant) {
        if (this.createfluidburner$cachedFallbackBurntime > 0) {
            int temp = this.createfluidburner$cachedFallbackBurntime;
            this.createfluidburner$cachedFallbackBurntime = 0;
            return temp;
        }
        return constant;
    }
}