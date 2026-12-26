package com.aetherworks.config;

import net.neoforged.neoforge.common.ModConfigSpec;

/** Every tunable multiplier, with its value for each preset. Only CUSTOM reads the config value itself. */
public enum Knob {
    // Per-world (server config)
    MACHINE_SPEED("machines", 1.5, 1.0, 0.75, "How fast machines work."),
    ENERGY_USE("machines", 0.6, 1.0, 1.4, "How much aether machines use."),
    GENERATOR_OUTPUT("machines", 1.5, 1.0, 0.8, "How much aether generators and node taps produce."),
    ESSENCE_DURATION("machines", 1.5, 1.0, 0.75, "How long an essence shard lasts in a machine."),
    EVERWELL_POWER("machines", 1.25, 1.0, 0.5, "How much aether an Everwell gives."),
    SLURRY_YIELD("fluids", 1.25, 1.0, 0.85, "How much clean slurry washing produces."),
    SLUDGE_AMOUNT("fluids", 0.5, 1.0, 1.5, "How much Aether Sludge washing produces."),
    PIPE_RATE("fluids", 2.0, 1.0, 1.0, "How much items and fluid pipes move at a time."),
    PUMP_RATE("fluids", 2.0, 1.0, 0.75, "How fast pumps work."),
    OIL_FLOW("fluids", 1.5, 1.0, 0.75, "How fast wells give oil."),
    OIL_RESERVE("fluids", 2.0, 1.0, 0.7, "How much oil a field holds."),
    NODE_REGEN("nodes", 1.5, 1.0, 0.7, "How fast nodes regain aether."),
    NODE_DEGRADATION("nodes", 0.4, 1.0, 2.0, "How likely an over-drained node is to degrade."),
    CHAMBER_RISK("nodes", 0.5, 1.0, 1.5, "How often work on a node goes wrong in the Node Engineering Chamber."),
    NODE_HARM("nodes", 0.5, 1.0, 1.5, "How strongly troubled nodes hinder players nearby."),
    CORRUPTION_GAIN("corruption", 0.5, 1.0, 1.6, "How much corruption is produced."),
    CORRUPTION_SPREAD("corruption", 0.5, 1.0, 1.5, "How fast corruption spreads to nearby chunks."),
    CORRUPTION_DECAY("corruption", 1.5, 1.0, 0.6, "How fast corruption fades naturally."),
    CORRUPTION_DAMAGE("corruption", 0.5, 1.0, 1.5, "How much severe corruption hurts players."),
    MOB_HEALTH("combat", 0.8, 1.0, 1.4, "Health of Aetherworks mobs."),
    MOB_DAMAGE("combat", 0.7, 1.0, 1.4, "Damage of Aetherworks mobs."),
    BOSS_HEALTH("combat", 0.7, 1.0, 1.6, "Health of bosses."),
    BOSS_DAMAGE("combat", 0.7, 1.0, 1.5, "Damage of bosses."),
    ARCHIVE_POWER("archive", 0.5, 1.0, 1.5, "How much aether an archive uses."),
    CRAFT_SPEED("archive", 2.0, 1.0, 0.75, "How fast Assemblers craft."),
    TARNISH_HAZARDS("tarnish", 0.5, 1.0, 1.5, "How often the storms and other dangers of the Tarnish strike, and how much they hurt."),
    REACTOR_OUTPUT("reactor", 1.5, 1.0, 0.8, "How much aether the Aether Reactor makes."),
    REACTOR_HEAT("reactor", 0.75, 1.0, 1.2, "How fast the Aether Reactor heats up."),
    MELTDOWN_POWER("reactor", 0.6, 1.0, 1.4, "How strong the blasts of a meltdown are."),
    FLIGHT_COST("equipment", 0.5, 1.0, 2.0, "How much aether flying with ascendant armour uses."),
    // Shared by all worlds (common config), because world generation loads before per-world settings
    ORE_FREQUENCY("worldgen", 1.4, 1.0, 0.75, "How often ore veins generate. New chunks only."),
    VEIN_SIZE("worldgen", 1.2, 1.0, 0.85, "Size of ore veins. New chunks only."),
    NODE_FREQUENCY("worldgen", 1.5, 1.0, 0.7, "How often aether nodes generate. New chunks only."),
    OIL_FREQUENCY("worldgen", 1.4, 1.0, 0.75, "How often oil fields exist. Fields that were surveyed or drilled stay.");

    public final String section;
    private final double relaxed, challenging, hardcore;
    public final String description;
    ModConfigSpec.DoubleValue value;

    Knob(String section, double relaxed, double challenging, double hardcore, String description) {
        this.section = section;
        this.relaxed = relaxed;
        this.challenging = challenging;
        this.hardcore = hardcore;
        this.description = description;
    }

    public boolean isCommon() {
        return section.equals("worldgen");
    }

    public double forPreset(Preset preset) {
        return switch (preset) {
            case RELAXED -> relaxed;
            case CHALLENGING -> challenging;
            case HARDCORE -> hardcore;
            case CUSTOM -> value.get();
        };
    }

    public double get() {
        ModConfigSpec spec = isCommon() ? AetherConfig.COMMON_SPEC : AetherConfig.SERVER_SPEC;
        if (!spec.isLoaded()) return challenging;
        return forPreset(isCommon() ? AetherConfig.GLOBAL_PRESET.get() : AetherConfig.PRESET.get());
    }

    /** Highest value the config accepts. Minecraft caps any creature at 1024 health, and the Hollow Engineer starts from 300. */
    double max() {
        return this == BOSS_HEALTH ? 3.4 : 10;
    }

    public int scale(int base) {
        return base <= 0 ? 0 : Math.max(1, (int) Math.round(base * get()));
    }

    /** Camel-case key used in the config file, e.g. machineSpeed. */
    public String key() {
        StringBuilder sb = new StringBuilder();
        for (String part : name().toLowerCase(java.util.Locale.ROOT).split("_"))
            sb.append(sb.isEmpty() ? part : Character.toUpperCase(part.charAt(0)) + part.substring(1));
        return sb.toString();
    }
}
