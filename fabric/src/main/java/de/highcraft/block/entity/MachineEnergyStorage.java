package de.highcraft.block.entity;

import team.reborn.energy.api.base.SimpleEnergyStorage;

/** Energy storage that only accepts energy and is consumed internally. */
public class MachineEnergyStorage extends SimpleEnergyStorage {
    private final Runnable onChange;

    public MachineEnergyStorage(int capacity, int maxReceive, Runnable onChange) {
        super(capacity, maxReceive, 0);
        this.onChange = onChange;
    }

    @Override
    protected void onFinalCommit() { onChange.run(); }

    /** Internal consumption (bypasses maxExtract). */
    public boolean consume(int n) {
        if (amount < n) return false;
        amount -= n;
        onChange.run();
        return true;
    }

    public void setStored(int value) { amount = Math.clamp(value, 0, capacity); }
}
