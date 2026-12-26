package com.aetherworks.gametest;

import com.aetherworks.Aetherworks;
import com.aetherworks.config.Knob;
import com.aetherworks.config.Preset;
import com.aetherworks.reactor.ReactorModel;
import com.aetherworks.reactor.ReactorModel.Stage;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.Arrays;
import java.util.Random;

/** The physics of the Aether Reactor against the figures of the design. Hours are run within one tick. */
@GameTestHolder(Aetherworks.MODID)
@PrefixGameTestTemplate(false)
public final class ReactorModelTests {
    private static final int CAPACITY = 10_000_000, LOTS = 100_000_000;

    /** A model with tanks, and a buffer that is always empty. Counts what goes in and out. */
    private static final class Rig implements ReactorModel.Tanks {
        final ReactorModel model = new ReactorModel();
        int water, winterbreath, deuterium, plasma, plasmaRoom = LOTS, cells = 9, stored;
        long energy, wear, ticks;
        double output = 1, heat = 1;

        Rig(int setting, int water, int winterbreath) {
            this.water = water;
            this.winterbreath = winterbreath;
            // Above 100% only without the automatic shutdown.
            model.setAutoShutdown(setting <= ReactorModel.SAFE_ROD);
            model.setSetting(setting);
        }

        boolean tick() {
            var result = model.tick(cells, stored, CAPACITY, output, heat, this);
            energy += result.energy();
            wear += result.wear();
            ticks++;
            return result.meltdown();
        }

        Rig run(int count) {
            for (int i = 0; i < count; i++) tick();
            return this;
        }

        /** Runs until the heat is reached and returns how long that took, or -1 if it never does. */
        int until(double heat) {
            for (int i = 0; i < 100_000; i++) {
                if (model.heat() >= heat) return i;
                tick();
            }
            return -1;
        }

        @Override public int drainWater(int most) { int n = Math.min(most, water); water -= n; return n; }
        @Override public int drainWinterbreath(int most) { int n = Math.min(most, winterbreath); winterbreath -= n; return n; }
        @Override public int drainDeuterium(int most) { int n = Math.min(most, deuterium); deuterium -= n; return n; }
        @Override public int fillPlasma(int most) { int n = Math.min(most, plasmaRoom - plasma); plasma += n; return n; }
    }

    private static void near(GameTestHelper helper, double actual, double expected, String what) {
        helper.assertTrue(Math.abs(actual - expected) <= 0.05 * Math.abs(expected), what + " is " + actual + ", not within 5% of " + expected);
    }

    /** Water at 77% settles where 5.93 of heat meet 5 of cooling and the passive loss. */
    @GameTest(template = "arena")
    public static void waterHoldsAtThreeQuarters(GameTestHelper helper) {
        Rig rig = new Rig(77, LOTS, 0).run(40_000);
        near(helper, rig.model.heat(), (10 * 0.77 * 0.77 - 5) * 5000, "heat");
        helper.assertTrue(rig.model.heat() < ReactorModel.WARM, "too hot: " + rig.model.heat());
        near(helper, rig.model.lastEnergy(), 18_500, "aether in a tick");
        long before = rig.water;
        rig.run(1000);
        near(helper, before - rig.water, 100_000, "water in 1,000 ticks");
        // At full power it is not enough, but the automatic shutdown steps in.
        rig.model.setSetting(100);
        for (int i = 0; i < 40_000; i++) {
            rig.tick();
            helper.assertTrue(rig.model.heat() < ReactorModel.SAVED && rig.model.countdown() == 0, "the shutdown came too late");
        }
        helper.assertTrue(rig.model.tripped() && rig.model.rod() == 0, "it was never shut down");
        helper.succeed();
    }

    @GameTest(template = "arena")
    public static void winterbreathHoldsTheTarget(GameTestHelper helper) {
        Rig full = new Rig(100, 0, LOTS).run(5000);
        near(helper, full.model.heat(), 3000, "heat at 100%");
        long energy = full.energy, cold = full.winterbreath;
        int plasma = full.plasma;
        full.run(72_000);
        near(helper, (full.energy - energy) / 72_000.0, 24_000, "aether at 100%");
        near(helper, cold - full.winterbreath, 6800, "winterbreath in an hour");
        near(helper, full.plasma - plasma, 72_000, "plasma in an hour");
        full.model.setTarget(1500);
        near(helper, full.run(5000).model.heat(), 1500, "heat at another target");

        Rig more = new Rig(140, 0, LOTS).run(20_000);
        near(helper, more.model.heat(), 3000, "heat at 140%");
        near(helper, more.model.lastEnergy(), 33_600, "aether at 140%");
        // Winterbreath comes first, so water is not touched while it is enough.
        Rig both = new Rig(100, 1000, LOTS).run(5000);
        helper.assertValueEqual(both.water, 1000, "water left beside winterbreath");
        helper.succeed();
    }

    /** At 150% heat wins slowly: 22.5 against 20 and at most 2. From the target to the limit, dH = 2.5 - H / 5000. */
    @GameTest(template = "arena")
    public static void overdrivenReactorsMelt(GameTestHelper helper) {
        Rig rig = new Rig(150, 0, LOTS);
        int start = rig.until(ReactorModel.DEFAULT_TARGET), end = rig.until(ReactorModel.MAX_HEAT);
        helper.assertTrue(start < 300, "slow to warm up: " + start);
        near(helper, end, 5000 * Math.log((12_500 - 3000) / (12_500 - 10_000.0)), "ticks to the limit at 150%");
        helper.assertValueEqual(rig.model.stage(), Stage.MELTDOWN, "stage at the limit");
        int left = rig.model.countdown();
        for (int i = 1; i < left; i++) helper.assertFalse(rig.tick(), "the meltdown came early");
        helper.assertTrue(rig.tick(), "no meltdown at the end of the countdown");

        // Without coolant, dH = 10 - H / 5000. The rods need 50 ticks, in which a third of the heat is made.
        Rig dry = new Rig(100, 0, 0);
        dry.model.setAutoShutdown(false);
        near(helper, dry.until(ReactorModel.MAX_HEAT), 5000 * Math.log(50_000 / 40_000.0) + 33, "ticks to the limit without coolant");
        helper.succeed();
    }

    @GameTest(template = "arena")
    public static void countdownStopsWhenCooled(GameTestHelper helper) {
        Rig rig = new Rig(150, 0, 0);
        rig.until(ReactorModel.MAX_HEAT);
        rig.run(100);
        helper.assertTrue(rig.model.countdown() > 0, "no countdown");
        rig.model.setSetting(0);
        rig.winterbreath = LOTS;
        rig.run(150);
        helper.assertTrue(rig.model.heat() < ReactorModel.SAVED && rig.model.countdown() == 0 && rig.model.stage() != Stage.MELTDOWN, "still melting at " + rig.model.heat());

        Rig quenched = new Rig(150, 0, 0);
        quenched.until(ReactorModel.MAX_HEAT);
        quenched.model.quench();
        helper.assertTrue(quenched.model.heat() == 5000 && quenched.model.countdown() == 0 && quenched.model.rod() == 0, "quenching left " + quenched.model.heat());
        quenched.cells = 0;
        quenched.run(2000);
        helper.assertTrue(quenched.model.heat() < 5000, "it heats up without cells");
        helper.succeed();
    }

    /** All coolant is lost at 100%: the automatic shutdown must save the reactor, afterheat and all. */
    @GameTest(template = "arena")
    public static void shutdownSavesALossOfCoolant(GameTestHelper helper) {
        for (Preset preset : new Preset[]{Preset.RELAXED, Preset.CHALLENGING, Preset.HARDCORE}) {
            Rig rig = new Rig(100, 0, LOTS);
            rig.heat = Knob.REACTOR_HEAT.forPreset(preset);
            rig.run(5000);
            near(helper, rig.model.heat(), 3000, "heat with winterbreath on " + preset);
            rig.winterbreath = 0;
            double most = 0;
            for (int i = 0; i < 20_000; i++) {
                rig.tick();
                most = Math.max(most, rig.model.heat());
            }
            helper.assertTrue(most >= ReactorModel.CRITICAL && most < ReactorModel.SAVED, preset + " reached " + most);
            helper.assertTrue(rig.model.tripped() && rig.model.heat() < ReactorModel.WARM, preset + " did not cool down: " + rig.model.heat());
            rig.model.setSetting(50);
            helper.assertTrue(rig.run(50).model.rod() == 50 && !rig.model.tripped(), "cannot be started again");
        }
        Rig hard = new Rig(70, LOTS, 0);
        hard.heat = Knob.REACTOR_HEAT.forPreset(Preset.HARDCORE);
        helper.assertTrue(hard.run(60_000).model.heat() < ReactorModel.ALARM, "water does not hold 70% on Hardcore: " + hard.model.heat());
        helper.succeed();
    }

    /** One cell gives 192,000,000 whatever the setting, and its wear is exact. */
    @GameTest(template = "arena")
    public static void cellsLastByTheirUse(GameTestHelper helper) {
        for (int setting : new int[]{50, 100, 140}) {
            Rig rig = new Rig(setting, LOTS, LOTS);
            rig.cells = 1;
            while (rig.wear < ReactorModel.CELL_LIFE) rig.tick();
            near(helper, rig.energy, ReactorModel.CELL_ENERGY, "aether from a cell at " + setting + "%");
            helper.assertTrue(rig.energy >= ReactorModel.CELL_ENERGY - 1 && rig.energy <= ReactorModel.CELL_ENERGY * 1.0001, "not exact at " + setting + "%: " + rig.energy);
        }
        Rig slow = new Rig(49, LOTS, 0).run(5000);
        helper.assertValueEqual(slow.plasma, 0, "plasma below 50%");
        Rig full = new Rig(100, 0, LOTS);
        full.plasmaRoom = 10;
        full.run(5000);
        helper.assertTrue(full.plasma == 10 && full.model.rod() == 100, "a full tank stopped the reactor");
        full.cells = 0;
        long before = full.energy;
        full.run(100);
        helper.assertTrue(full.energy == before && full.model.steadyTicks() == 0, "works without cells");
        helper.succeed();
    }

    @GameTest(template = "arena")
    public static void deuteriumHelpsALittle(GameTestHelper helper) {
        Rig rig = new Rig(100, 0, LOTS);
        rig.deuterium = 1000;
        rig.model.setBoost(true);
        rig.run(5000);
        near(helper, rig.model.lastEnergy(), 26_400, "boosted aether");
        near(helper, rig.model.lastGain(), 10.5, "boosted heat");
        near(helper, 1000 - rig.deuterium, 250, "deuterium in 5,000 ticks");
        rig.run(20_000);
        helper.assertTrue(rig.deuterium == 0 && Math.abs(rig.model.lastEnergy() - 24_000) < 1, "without deuterium it gives " + rig.model.lastEnergy());
        Rig empty = new Rig(100, 0, 0);
        empty.cells = 0;
        empty.deuterium = 1000;
        empty.model.setBoost(true);
        empty.run(1000);
        helper.assertTrue(empty.deuterium == 1000 && empty.energy == 0, "deuterium burns without cells");
        helper.succeed();
    }

    @GameTest(template = "arena")
    public static void rodsFollowTheRules(GameTestHelper helper) {
        Rig rig = new Rig(100, 0, LOTS);
        rig.model.setSetting(150);
        for (int i = 0; i < 100; i++) {
            int before = rig.model.rod();
            rig.tick();
            helper.assertTrue(Math.abs(rig.model.rod() - before) <= 2, "the rods jumped");
        }
        helper.assertValueEqual(rig.model.rod(), 100, "rods with the automatic shutdown on");
        rig.run(600);
        helper.assertTrue(rig.model.steadyTicks() >= 600, "steady for " + rig.model.steadyTicks());
        rig.model.setAutoShutdown(false);
        helper.assertValueEqual(rig.run(25).model.rod(), 150, "rods with it off");
        rig.model.setAutoShutdown(true);
        rig.run(25);
        // A full buffer throttles until there is some room.
        rig.stored = CAPACITY;
        int steady = rig.model.steadyTicks();
        helper.assertTrue(rig.run(75).model.rod() == 0 && rig.model.throttled() && rig.model.steadyTicks() == steady + 75, "a full buffer did not throttle it, or broke its run");
        rig.stored = CAPACITY - 1;
        helper.assertValueEqual(rig.run(10).model.rod(), 0, "rods with hardly any room");
        rig.stored = CAPACITY / 2;
        helper.assertTrue(rig.run(50).model.rod() == 100, "it did not start again");
        rig.model.setThrottleWhenFull(false);
        rig.stored = CAPACITY;
        helper.assertTrue(rig.run(75).model.rod() == 100, "it was throttled with the switch off");
        // A hole in the shell: no power and no coolant, and the heat of the last minute fades.
        int cold = rig.winterbreath;
        double heat = rig.model.heat();
        rig.model.tickBroken();
        helper.assertTrue(rig.model.rod() == 0 && rig.winterbreath == cold && rig.model.lastGain() > 0.5, "wrong when broken");
        for (int i = 0; i < 1300; i++) rig.model.tickBroken();
        helper.assertTrue(rig.model.lastGain() < 0.01 && rig.model.heat() < heat + 700, "the afterheat does not fade: " + rig.model.lastGain());
        helper.succeed();
    }

    /** With default settings and nobody using the aether, the buffer is full long before a reactor counts as running. The wait counts, but nothing else does. */
    @GameTest(template = "arena")
    public static void waitingForRoomIsNoBreak(GameTestHelper helper) {
        for (Preset preset : new Preset[]{Preset.RELAXED, Preset.CHALLENGING, Preset.HARDCORE}) {
            Rig rig = new Rig(100, 0, LOTS);
            rig.output = Knob.REACTOR_OUTPUT.forPreset(preset);
            for (int i = 0; i < 49; i++) rig.tick();
            helper.assertValueEqual(rig.model.steadyTicks(), 0, "steady ticks while the rods rise for the first time");
            // Someone uses a little now and then, so it stops and starts again.
            boolean waited = false, resumed = false;
            for (int i = 1; i <= 5000; i++) {
                rig.stored = (int) Math.min(CAPACITY, rig.energy - i * 1000L);
                rig.energy = Math.min(rig.energy, CAPACITY + i * 1000L);
                rig.tick();
                helper.assertValueEqual(rig.model.steadyTicks(), i, "steady ticks on " + preset);
                resumed |= waited && !rig.model.throttled() && rig.model.rod() > 0 && rig.model.rod() < 100;
                waited |= rig.model.throttled();
            }
            helper.assertTrue(waited && resumed, "it was never full, or never started again, on " + preset);
        }
        // Full, idle, and everything that must not count.
        Rig rig = new Rig(99, 0, LOTS);
        rig.stored = CAPACITY;
        helper.assertTrue(rig.run(1000).model.throttled() && rig.model.steadyTicks() == 0, "a full buffer counts below 100%");
        rig.model.setSetting(100);
        helper.assertValueEqual(rig.run(700).model.steadyTicks(), 700, "steady ticks of a full reactor at 100%");
        rig.model.setSetting(99);
        helper.assertValueEqual(rig.run(1).model.steadyTicks(), 0, "steady ticks once set below 100%");
        rig.model.setSetting(100);
        rig.run(700).cells = 0;
        helper.assertValueEqual(rig.run(1).model.steadyTicks(), 0, "steady ticks without cells");
        rig.cells = 9;
        rig.run(700).model.tickBroken();
        helper.assertValueEqual(rig.model.steadyTicks(), 0, "steady ticks with a hole in the shell");
        rig.run(700).model.quench();
        helper.assertValueEqual(rig.run(700).model.steadyTicks(), 0, "steady ticks after quenching");
        // With the switch off, only real work counts.
        rig.model.setThrottleWhenFull(false);
        rig.model.setSetting(100);
        helper.assertValueEqual(rig.run(49).model.steadyTicks(), 0, "steady ticks while the rods rise");
        helper.assertValueEqual(rig.run(10).model.steadyTicks(), 10, "steady ticks at 100%");
        // One that was shut down automatically does not run, however full it is.
        Rig hot = new Rig(100, 0, 0);
        hot.until(ReactorModel.CRITICAL);
        helper.assertTrue(hot.model.steadyTicks() > 0, "it did not run at all");
        hot.stored = CAPACITY;
        helper.assertTrue(hot.run(700).model.tripped() && hot.model.steadyTicks() == 0, "it counts as running after the automatic shutdown");
        helper.succeed();
    }

    /** Saved at any moment and loaded into a new model, it goes on exactly as if nothing had happened. */
    @GameTest(template = "arena")
    public static void savingChangesNothing(GameTestHelper helper) {
        for (int moment : new int[]{0, 7, 133, 700, 1500}) {
            Rig one = new Rig(137, 30_000, 20), two = new Rig(0, 0, 0);
            one.deuterium = 5;
            one.model.setBoost(true);
            one.model.setTarget(2500);
            one.run(moment);
            two.model.load(one.model.save());
            helper.assertTrue(Arrays.equals(one.model.save(), two.model.save()), "saving after " + moment + " ticks changes something");
            two.water = one.water;
            two.winterbreath = one.winterbreath;
            two.deuterium = one.deuterium;
            two.plasma = one.plasma;
            long before = one.energy;
            for (int i = 0; i < 2000; i++) helper.assertValueEqual(two.tick(), one.tick(), "meltdown " + i + " ticks later");
            helper.assertTrue(one.model.heat() == two.model.heat() && one.energy - before == two.energy && one.water == two.water && one.plasma == two.plasma,
                    "saved after " + moment + " ticks it went another way");
        }
        ReactorModel fresh = new ReactorModel();
        fresh.load(new double[0]);
        double[] broken = new ReactorModel().save();
        broken[6] = Double.NaN;
        fresh.load(broken);
        helper.assertTrue(fresh.heat() == 0 && fresh.autoShutdown() && fresh.target() == ReactorModel.DEFAULT_TARGET, "bad data was read");
        helper.succeed();
    }

    /** Shutting down helps at any moment of the countdown but the very last, even without a drop of coolant. A hole in the shell does not stop it. */
    @GameTest(template = "arena")
    public static void shutdownHoldsTheCountdown(GameTestHelper helper) {
        // The rods need 75 ticks from the highest setting.
        int fall = ReactorModel.MAX_ROD / ReactorModel.ROD_SPEED;
        for (int left = ReactorModel.COUNTDOWN - 1; left >= fall; left -= left > 100 ? 61 : 1) {
            Rig rig = new Rig(150, 0, 0);
            rig.until(ReactorModel.MAX_HEAT);
            while (rig.model.countdown() > left) rig.tick();
            rig.model.setSetting(0);
            for (int i = 0; i < 20_000; i++) helper.assertFalse(rig.tick(), "shut down " + left + " ticks before the end, it still melted");
            helper.assertTrue(rig.model.countdown() == 0 && rig.model.heat() < ReactorModel.WARM, "it does not cool down: " + rig.model.heat());
        }
        Rig broken = new Rig(150, 0, 0);
        broken.until(ReactorModel.MAX_HEAT);
        int ticks = 1;
        while (!broken.model.tickBroken().meltdown() && ticks < 5000) ticks++;
        near(helper, ticks, ReactorModel.COUNTDOWN, "ticks to the meltdown with a hole in the shell");
        // Once mended, it can be held again.
        Rig mended = new Rig(150, 0, 0);
        mended.until(ReactorModel.MAX_HEAT);
        for (int i = 0; i < 300; i++) mended.model.tickBroken();
        mended.model.setSetting(0);
        for (int i = 0; i < 5000; i++) helper.assertFalse(mended.tick(), "melted after it was mended");
        helper.succeed();
    }

    /**
     * Whatever is done to a reactor with the automatic shutdown on, it never comes to a countdown. With it off, there is always
     * time between the alarm and the end. Each preset runs for twenty hours with random settings, coolant, cells, and holes in the shell.
     */
    @GameTest(template = "arena")
    public static void carelessUseIsForgiven(GameTestHelper helper) {
        for (Preset preset : new Preset[]{Preset.RELAXED, Preset.CHALLENGING, Preset.HARDCORE}) for (boolean auto : new boolean[]{true, false}) {
            Random random = new Random(preset.ordinal() * 2L + (auto ? 1 : 0));
            Rig rig = new Rig(100, 0, 0);
            rig.heat = Knob.REACTOR_HEAT.forPreset(preset);
            rig.model.setAutoShutdown(auto);
            int sinceAlarm = 0, least = Integer.MAX_VALUE, meltdowns = 0, broken = 0;
            double most = 0;
            for (int i = 0; i < 1_440_000; i++) {
                if (random.nextInt(400) == 0) switch (random.nextInt(8)) {
                    case 0, 1 -> rig.model.setSetting(random.nextInt(151));
                    case 2 -> rig.water = random.nextInt(3) * 16_000;
                    case 3 -> rig.winterbreath = random.nextInt(3) * 100;
                    case 4 -> rig.cells = random.nextInt(10);
                    case 5 -> rig.model.setTarget(random.nextInt(12_000));
                    case 6 -> rig.model.setBoost(random.nextBoolean());
                    default -> broken = random.nextInt(600);
                }
                boolean melted = broken > 0 ? rig.model.tickBroken().meltdown() : rig.tick();
                broken = Math.max(0, broken - 1);
                most = Math.max(most, rig.model.heat());
                if (rig.model.heat() < ReactorModel.ALARM && !melted) sinceAlarm = 0;
                else sinceAlarm++;
                if (melted) {
                    least = Math.min(least, sinceAlarm);
                    meltdowns++;
                    sinceAlarm = 0;
                    rig.model.reset();
                    rig.model.setAutoShutdown(auto);
                }
            }
            if (auto) helper.assertTrue(meltdowns == 0 && most < ReactorModel.SAVED, preset + " with the automatic shutdown: " + meltdowns + " meltdowns, heat up to " + most);
            else helper.assertTrue(least >= ReactorModel.COUNTDOWN, preset + " melted " + least + " ticks after the alarm");
        }
        helper.succeed();
    }

    /** The slider for the heat to hold stays below the shutdown, and a reactor cools down to nothing. */
    @GameTest(template = "arena")
    public static void reactorsGetCold(GameTestHelper helper) {
        Rig rig = new Rig(100, 0, LOTS);
        rig.model.setTarget(50_000);
        helper.assertValueEqual(rig.model.target(), ReactorModel.MAX_TARGET, "the highest target");
        helper.assertFalse(rig.run(500).model.isCold(), "cold at full power");
        rig.model.setSetting(0);
        helper.assertTrue(rig.run(150_000).model.isCold(), "still " + rig.model.heat());
        // Cold also means that a hole in the shell changes nothing.
        helper.assertFalse(rig.model.tickBroken().meltdown(), "melted while cold");
        helper.assertTrue(rig.model.isCold(), "warmed up by itself");
        helper.succeed();
    }

    private ReactorModelTests() {}
}
