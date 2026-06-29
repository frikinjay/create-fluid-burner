package com.frikinjay.createfluidburner.config;

public class FluidFuelSettings {
    public int burntime;
    public int superheattime;
    public int amountRequired;

    public FluidFuelSettings(int burntime, int superheattime, int amountRequired) {
        this.burntime = burntime;
        this.superheattime = superheattime;
        this.amountRequired = amountRequired;
    }
}