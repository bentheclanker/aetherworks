package com.aetherworks.reactor;

import java.util.Arrays;
import java.util.function.IntUnaryOperator;

/**
 * The physics of the Aether Reactor: control rods, power, heat, coolant and the countdown to a meltdown. It uses no Minecraft
 * types and no chance, so tests can run hours of it at once. The controller calls {@link #tick} once per tick and does the rest.
 */
public final class ReactorModel {
    public static final int CELLS = 9;
    /** Aether in each tick from nine cells at 100%. */
    public static final double POWER = 24_000;
    /** Heat gained in each tick from nine cells at 100%. It grows with the square of the rod setting. */
    public static final double HEATING = 10;
    public static final double MAX_HEAT = 10_000;
    /** Heat at which each stage begins. */
    public static final double WARM = 5000, ALARM = 7000, CRITICAL = 8500;
    /** A countdown stops when the heat falls below this. */
    public static final double SAVED = 9000;
    /** Ticks from the highest heat to the meltdown. They do not run while the shell is whole and the rods are all the way in. */
    public static final int COUNTDOWN = 600;

    /** Highest rod setting in percent, and how far the rods move in a tick. Above {@link #SAFE_ROD} needs the automatic shutdown to be off. */
    public static final int MAX_ROD = 150, SAFE_ROD = 100, ROD_SPEED = 2;
    /** Percent of rod setting for each tick, added up over the life of a cell. */
    public static final int CELL_LIFE = 72_000 * 100;
    /** Aether from one cell, whatever the setting. */
    public static final double CELL_ENERGY = POWER / CELLS * CELL_LIFE / 100;

    /** Most coolant used in a tick, in mB, and the heat that each mB removes. */
    public static final double WATER_FLOW = 100, WATER_COOLING = 0.05, WINTERBREATH_FLOW = 0.2, WINTERBREATH_COOLING = 100;
    /** Heat lost in each tick without coolant, at the highest heat. */
    public static final double PASSIVE_LOSS = 2;
    public static final int DEFAULT_TARGET = 3000;
    /** Coolant cannot be told to hold a heat near the critical one. */
    public static final int MAX_TARGET = 8000;
    /** mB of plasma in each tick from nine cells at 100%, and the lowest setting that makes any. */
    public static final double PLASMA = 1;
    public static final int PLASMA_ROD = 50;
    /** mB of deuterium in each tick, and what it does to power and heat. */
    public static final double BOOST_FLOW = 0.05, BOOST_POWER = 1.1, BOOST_HEAT = 1.05;
    public static final double QUENCHED = 5000;

    /** This share of the heat made on average in the last minute goes on being made after a shutdown. */
    private static final double AFTERHEAT = 0.1;
    private static final int SECONDS = 60, SECOND = 20;
    /** A full buffer throttles the reactor until it has sunk to this share. */
    private static final double RESUME = 0.95;

    public enum Stage {
        NORMAL, WARM, ALARM, CRITICAL, MELTDOWN
    }

    /** The tanks of a reactor. Each method moves up to that many whole mB and returns how many it did. */
    public interface Tanks {
        int drainWater(int most);
        int drainWinterbreath(int most);
        int drainDeuterium(int most);
        int fillPlasma(int most);
    }

    /**
     * What came of a tick.
     *
     * @param energy   whole units of aether made
     * @param wear     to be added to the used part of every working cell, which is spent at {@link #CELL_LIFE}
     * @param meltdown whether the countdown has just run out
     */
    public record Result(int energy, int wear, boolean meltdown) {}

    /** Whole mB come out of a tank, but fractions are used. What is left of the last mB waits here. */
    private static final class Meter {
        double held;

        double draw(double wanted, IntUnaryOperator tank) {
            if (held < wanted) held += tank.applyAsInt((int) Math.ceil(wanted - held));
            double got = Math.min(held, wanted);
            held -= got;
            return got;
        }
    }

    // Settings
    private int setting;
    private int target = DEFAULT_TARGET;
    private boolean boost;
    private boolean autoShutdown = true;
    private boolean throttleWhenFull = true;

    // State
    private int rod;
    private double heat;
    /** Ticks left before the meltdown, or 0 when there is no countdown. */
    private int countdown;
    private int steady;
    private boolean tripped;
    private boolean throttled;
    private double energyRest, plasmaRest;
    private final Meter water = new Meter(), winterbreath = new Meter(), deuterium = new Meter();
    /** Heat made in each of the last seconds, the oldest at next. */
    private final double[] history = new double[SECONDS];
    private int next, ticks;
    private double second;
    /** Of the last tick, for screens. */
    private double lastEnergy, lastGain, lastCooling;

    /**
     * Runs one tick.
     *
     * @param cells      cells that work, 0 to {@link #CELLS}
     * @param stored     aether in the buffer
     * @param capacity   size of the buffer
     * @param output     REACTOR_OUTPUT of the world's settings
     * @param heatFactor REACTOR_HEAT of the world's settings
     */
    public Result tick(int cells, int stored, int capacity, double output, double heatFactor, Tanks tanks) {
        if (autoShutdown && heat >= CRITICAL && setting > 0) {
            setting = 0;
            tripped = true;
        }
        throttled = throttleWhenFull && (throttled ? stored > RESUME * capacity : stored >= capacity);
        int wanted = throttled ? 0 : Math.min(setting, autoShutdown ? SAFE_ROD : MAX_ROD);
        rod += Math.clamp(wanted - rod, -ROD_SPEED, ROD_SPEED);

        double share = (double) Math.clamp(cells, 0, CELLS) / CELLS, r = rod / 100.0;
        boolean working = share > 0 && rod > 0;
        double boosted = boost && working ? deuterium.draw(BOOST_FLOW, tanks::drainDeuterium) / BOOST_FLOW : 0;
        lastEnergy = POWER * share * r * output * (1 + (BOOST_POWER - 1) * boosted);
        double making = HEATING * share * r * r * heatFactor * (1 + (BOOST_HEAT - 1) * boosted);
        // Rods that are only down because the buffer is full, or on their way back from that, are no break. Everything else is.
        boolean asked = share > 0 && Math.min(setting, autoShutdown ? SAFE_ROD : MAX_ROD) >= SAFE_ROD;
        steady = asked && (rod >= SAFE_ROD || throttled || steady > 0) ? Math.min(steady + 1, Integer.MAX_VALUE - 1) : 0;

        if (working && rod >= PLASMA_ROD) {
            plasmaRest += PLASMA * share * r;
            int whole = (int) plasmaRest;
            // A full tank stops the plasma, not the reactor.
            if (whole > 0) tanks.fillPlasma(whole);
            plasmaRest -= whole;
        }

        boolean meltdown = heatUp(making, tanks);
        energyRest += lastEnergy;
        int whole = (int) energyRest;
        energyRest -= whole;
        return new Result(whole, working ? rod : 0, meltdown);
    }

    /** One tick with a hole in the shell: no power and no coolant, but the cells stay hot. */
    public Result tickBroken() {
        rod = 0;
        steady = 0;
        lastEnergy = 0;
        return new Result(0, 0, heatUp(0, null));
    }

    /** Adds the heat of this tick, cools, and counts down. Returns whether the countdown ran out. */
    private boolean heatUp(double making, Tanks tanks) {
        lastGain = Math.max(making, afterheat());
        remember(making);
        double warm = heat + lastGain - PASSIVE_LOSS * heat / MAX_HEAT;
        lastCooling = 0;
        if (tanks != null) {
            double excess = Math.max(0, warm - target);
            if (excess > 0) lastCooling = WINTERBREATH_COOLING * winterbreath.draw(Math.min(excess / WINTERBREATH_COOLING, WINTERBREATH_FLOW), tanks::drainWinterbreath);
            excess -= lastCooling;
            if (excess > 0) lastCooling += WATER_COOLING * water.draw(Math.min(excess / WATER_COOLING, WATER_FLOW), tanks::drainWater);
        }
        heat = Math.clamp(warm - lastCooling, 0, MAX_HEAT);
        // Or the last of it would take an hour to fade.
        if (lastGain == 0 && heat < 1) heat = 0;

        if (countdown == 0) {
            if (heat >= MAX_HEAT) countdown = COUNTDOWN;
            return false;
        }
        if (heat < SAVED) {
            countdown = 0;
            return false;
        }
        // A shutdown always helps, even without coolant. With a hole in the shell it does not.
        if (tanks != null && rod == 0) return false;
        return --countdown == 0;
    }

    /** The average of the last minute sinks to nothing within a minute of a shutdown, and the afterheat with it. */
    private double afterheat() {
        double sum = second;
        for (double part : history) sum += part;
        return AFTERHEAT * sum / (SECONDS * SECOND);
    }

    private void remember(double making) {
        second += making;
        if (++ticks < SECOND) return;
        history[next] = second;
        next = (next + 1) % SECONDS;
        ticks = 0;
        second = 0;
    }

    /** What a Quench Charge does to the heat. The caller turns the cells into spent aetherium. */
    public void quench() {
        heat = Math.max(0, heat - QUENCHED);
        setting = rod = steady = 0;
        if (heat < SAVED) countdown = 0;
    }

    /** Cold and shut down, with the settings kept. For a reactor that was ruined. */
    public void reset() {
        heat = second = energyRest = plasmaRest = 0;
        lastEnergy = lastGain = lastCooling = 0;
        setting = rod = countdown = steady = 0;
        tripped = throttled = false;
        Arrays.fill(history, 0);
    }

    // ---- Settings ----

    /** Where the rods should move to, in percent. */
    public int setting() {
        return setting;
    }

    /** A reactor that was shut down automatically cannot be started again before it is below {@link #CRITICAL}. */
    public void setSetting(int percent) {
        setting = Math.clamp(percent, 0, MAX_ROD);
        if (setting > 0) tripped = false;
    }

    /** The heat that coolant holds. */
    public int target() {
        return target;
    }

    public void setTarget(int heat) {
        target = Math.clamp(heat, 0, MAX_TARGET);
    }

    public boolean boost() {
        return boost;
    }

    public void setBoost(boolean on) {
        boost = on;
    }

    public boolean autoShutdown() {
        return autoShutdown;
    }

    public void setAutoShutdown(boolean on) {
        autoShutdown = on;
    }

    public boolean throttleWhenFull() {
        return throttleWhenFull;
    }

    public void setThrottleWhenFull(boolean on) {
        throttleWhenFull = on;
    }

    // ---- State ----

    /** Where the rods are, in percent. */
    public int rod() {
        return rod;
    }

    public double heat() {
        return heat;
    }

    public Stage stage() {
        return countdown > 0 ? Stage.MELTDOWN : heat >= CRITICAL ? Stage.CRITICAL : heat >= ALARM ? Stage.ALARM : heat >= WARM ? Stage.WARM : Stage.NORMAL;
    }

    /** Ticks left before the meltdown, or 0 when there is no countdown. */
    public int countdown() {
        return countdown;
    }

    /** Neither warm nor about to be. */
    public boolean isCold() {
        return heat == 0 && rod == 0 && countdown == 0 && afterheat() == 0;
    }

    /** For how many ticks it has worked at 100% or more without a break. Waiting for room in the buffer counts, if it would work at 100% otherwise. */
    public int steadyTicks() {
        return steady;
    }

    /** Whether the automatic shutdown has stopped it, and nobody has started it since. */
    public boolean tripped() {
        return tripped;
    }

    /** Whether it waits for room in the buffer. */
    public boolean throttled() {
        return throttled;
    }

    /** Aether, heat and cooling of the last tick. */
    public double lastEnergy() {
        return lastEnergy;
    }

    public double lastGain() {
        return lastGain;
    }

    public double lastCooling() {
        return lastCooling;
    }

    // ---- Saving ----

    private static final int VALUES = 18;

    /** Everything that must outlast a reload, always in the same order. Only add to the end. */
    public double[] save() {
        double[] saved = Arrays.copyOf(new double[]{setting, target, flag(boost), flag(autoShutdown), flag(throttleWhenFull), rod, heat, countdown, steady,
                flag(tripped), flag(throttled), energyRest, plasmaRest, water.held, winterbreath.held, deuterium.held, ticks, second}, VALUES + SECONDS);
        // The oldest second first, so that next need not be saved.
        for (int i = 0; i < SECONDS; i++) saved[VALUES + i] = history[(next + i) % SECONDS];
        return saved;
    }

    /** Reads what {@link #save} gave. Anything else is ignored. */
    public void load(double[] saved) {
        if (saved.length < VALUES + SECONDS || !Arrays.stream(saved).allMatch(Double::isFinite)) return;
        setSetting((int) saved[0]);
        setTarget((int) saved[1]);
        boost = saved[2] != 0;
        autoShutdown = saved[3] != 0;
        throttleWhenFull = saved[4] != 0;
        rod = Math.clamp((int) saved[5], 0, MAX_ROD);
        heat = Math.clamp(saved[6], 0, MAX_HEAT);
        countdown = Math.clamp((int) saved[7], 0, COUNTDOWN);
        steady = Math.max(0, (int) saved[8]);
        tripped = saved[9] != 0;
        throttled = saved[10] != 0;
        energyRest = saved[11];
        plasmaRest = saved[12];
        water.held = saved[13];
        winterbreath.held = saved[14];
        deuterium.held = saved[15];
        ticks = Math.clamp((int) saved[16], 0, SECOND - 1);
        second = saved[17];
        next = 0;
        System.arraycopy(saved, VALUES, history, 0, SECONDS);
    }

    private static double flag(boolean on) {
        return on ? 1 : 0;
    }
}
