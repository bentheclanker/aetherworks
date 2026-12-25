package com.aetherworks.material;

/** What a material is made of, which decides its forms and how it is handled. */
public enum MaterialKind {
    METAL, ALLOY, CRYSTAL, MINERAL, POLYMER, LIQUID, GAS, ESSENCE;

    public boolean isMetal() {
        return this == METAL || this == ALLOY;
    }

    /** Fluids have no items besides their bucket. */
    public boolean isFluid() {
        return this == LIQUID || this == GAS;
    }
}
