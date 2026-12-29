package com.precisionsidearms.weapon;

import net.minecraft.world.item.Item;

public class AmmoItem extends Item {
    private final String caliber;

    public AmmoItem(String caliber, Properties properties) {
        super(properties);
        this.caliber = caliber;
    }

    public String getCaliber() {
        return caliber;
    }
}
