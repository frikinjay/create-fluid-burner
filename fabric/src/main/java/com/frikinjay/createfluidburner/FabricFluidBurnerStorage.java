package com.frikinjay.createfluidburner;

import com.zurrtum.create.AllBlockEntityTypes;
import com.zurrtum.create.foundation.blockEntity.behaviour.fluid.SmartFluidTankBehaviour;
import com.zurrtum.create.infrastructure.fluids.FluidStack;
import net.fabricmc.fabric.api.transfer.v1.fluid.FluidStorage;
import net.fabricmc.fabric.api.transfer.v1.fluid.FluidVariant;
import net.fabricmc.fabric.api.transfer.v1.storage.base.SingleSlotStorage;
import net.fabricmc.fabric.api.transfer.v1.transaction.TransactionContext;
import org.jspecify.annotations.NonNull;

public class FabricFluidBurnerStorage {

    public static void register() {
        FluidStorage.SIDED.registerForBlockEntity((blockEntity, direction) -> {
            if (blockEntity instanceof IFluidBurner burner) {
                SmartFluidTankBehaviour behaviour = burner.createfluidburner$getTankBehaviour();
                if (behaviour != null) {
                    return new CreateFabricFluidAdapter(behaviour.getPrimaryHandler());
                }
            }
            return null;
        }, AllBlockEntityTypes.HEATER);
    }

    private record CreateFabricFluidAdapter(
            SmartFluidTankBehaviour.TankSegment internalTank) implements SingleSlotStorage<FluidVariant> {

        @Override
        public long insert(FluidVariant resource, long maxAmount, @NonNull TransactionContext transaction) {
            if (resource.isBlank()) return 0;

            FluidStack current = internalTank.getFluid();
            if (!current.isEmpty() && !current.getFluid().isSame(resource.getFluid())) {
                return 0;
            }

            long space = internalTank.getMaxAmountPerStack() - current.getAmount();
            long toInsert = Math.min(maxAmount, space);

            if (toInsert > 0) {
                transaction.addCloseCallback((ctx, result) -> {
                    if (result.wasCommitted()) {
                        long newTotal = current.isEmpty() ? toInsert : current.getAmount() + toInsert;
                        internalTank.setFluid(new FluidStack(resource.getFluid(), (int) newTotal));
                    }
                });
            }
            return toInsert;
        }

        @Override
        public long extract(@NonNull FluidVariant resource, long maxAmount, @NonNull TransactionContext transaction) {
            FluidStack current = internalTank.getFluid();
            if (current.isEmpty() || !current.getFluid().isSame(resource.getFluid())) {
                return 0;
            }

            long toExtract = Math.min(maxAmount, current.getAmount());
            if (toExtract > 0) {
                transaction.addCloseCallback((ctx, result) -> {
                    if (result.wasCommitted()) {
                        internalTank.getFluid().decrement((int) toExtract);
                        internalTank.setFluid(internalTank.getFluid().isEmpty() ? FluidStack.EMPTY : internalTank.getFluid());
                    }
                });
            }
            return toExtract;
        }

        @Override
        public boolean isResourceBlank() {
            return internalTank.getFluid().isEmpty();
        }

        @Override
        public @NonNull FluidVariant getResource() {
            return internalTank.getFluid().isEmpty() ? FluidVariant.blank() : FluidVariant.of(internalTank.getFluid().getFluid());
        }

        @Override
        public long getAmount() {
            return internalTank.getFluid().getAmount();
        }

        @Override
        public long getCapacity() {
            return internalTank.getMaxAmountPerStack();
        }
    }
}