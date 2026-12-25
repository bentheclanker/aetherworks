package com.aetherworks.vault;

import com.aetherworks.structure.StructureBlock;

/** Stands inside a giant battery, which holds as much as all of its cells together. The aether itself is in the controller. */
public class CellBlock extends StructureBlock {
    public final int capacity;

    public CellBlock(int capacity, Properties properties) {
        super(properties);
        this.capacity = capacity;
    }
}
