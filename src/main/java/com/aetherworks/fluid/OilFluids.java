package com.aetherworks.fluid;

import com.aetherworks.fluid.ModFluids.Entry;
import com.aetherworks.fluid.ModFluids.Look;

import java.util.List;

/** What comes out of a well, and what a refinery makes of it. */
public final class OilFluids {
    public static final Entry CRUDE_OIL = oil("crude_oil", "Crude Oil", 0x1C1714);
    public static final Entry PETROLEUM_GAS = ModFluids.register("petroleum_gas", "Petroleum Gas", 0xC9C2A0, Look.GAS, 300, 0);
    public static final Entry NAPHTHA = oil("naphtha", "Naphtha", 0xD9B45A);
    public static final Entry DIESEL = oil("diesel", "Diesel", 0xC98E2B);
    public static final Entry LUBRICANT = oil("lubricant", "Lubricant", 0xE0C860);
    public static final Entry RESIDUE = oil("residue", "Residue", 0x2A2018);
    public static final Entry BRINE = ModFluids.register("brine", "Brine", 0xBFD8D2, Look.LIQUID, 300, 0);
    public static final Entry BLIGHT_OIL = oil("blight_oil", "Blight Oil", 0x3D1B4F);

    static {
        Hazards.add(CRUDE_OIL, 5, true);
        Hazards.add(RESIDUE, 10, true);
        Hazards.add(BLIGHT_OIL, 40, true);
    }

    private static Entry oil(String id, String name, int color) {
        return ModFluids.register(id, name, color, Look.OIL, 300, 0);
    }

    public static List<Entry> all() {
        return List.of(CRUDE_OIL, PETROLEUM_GAS, NAPHTHA, DIESEL, LUBRICANT, RESIDUE, BRINE, BLIGHT_OIL);
    }

    public static void init() {}

    private OilFluids() {}
}
