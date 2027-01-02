package com.miophas.atlas.engine;

import static org.junit.jupiter.api.Assertions.assertTrue;
import com.miophas.atlas.engine.motion.Ramp;
import java.util.Random;
import org.junit.jupiter.api.Test;

class RampTest {
    /** Any limits, any way, also turned round while moving: it arrives, keeps its limits and does not run past the end. */
    @Test void arrivesWithinItsLimits() {
        var r = new Random(7); double worst = 0, slow = 0;
        for (int k = 0; k < 4000; k++) {
            double speed = Math.exp(r.nextDouble(-3, 4)), pull = speed * Math.exp(r.nextDouble(-2.5, 1.5)), jerk = pull * Math.exp(r.nextDouble(-1, 2.5)), way = speed * Math.exp(r.nextDouble(-3, 3.5)) * (r.nextBoolean() ? 1 : -1);
            var ramp = new Ramp(speed, pull, jerk); double past = 0, last = 0; boolean there = false; int turn = k % 3 == 0 ? r.nextInt(100) : -1, t = 0; double goal = turn >= 0 ? -way : way;
            double ideal = Math.abs(way) / speed + speed / pull + pull / jerk + 2 * Math.sqrt(Math.abs(way) / pull) + (turn < 0 ? 0 : 2 * turn * Ramp.TICK + speed / pull), jolt = Math.max(jerk, pull / Ramp.TICK);
            for (; t < 20_000 && !there; t++) {
                if (t == turn) goal = way;
                there = ramp.step(goal) && t >= turn;
                if (turn < 0) past = Math.max(past, (ramp.at() - way) * Math.signum(way));
                assertTrue(Math.abs(ramp.speed()) <= speed * 1.0001 + 1e-9, "speed"); assertTrue(Math.abs(ramp.pull()) <= pull * 1.0001 + 1e-6, "pull " + ramp.pull() + " of " + pull);
                assertTrue(Math.abs(ramp.pull() - last) <= 2.0001 * (pull / Math.ceil(pull / jerk / Ramp.TICK)) + 1e-6, "jolt " + Math.abs(ramp.pull() - last) / (pull / Math.ceil(pull / jerk / Ramp.TICK)) + " n " + Math.ceil(pull / jerk / Ramp.TICK) + " t " + t + " turn " + turn + " a " + ramp.pull() / pull + " rests " + ramp.rests()); last = ramp.pull();
            }
            assertTrue(there, "never there: " + speed + " " + pull + " " + jerk + " " + way);
            worst = Math.max(worst, past / Math.abs(way)); slow = Math.max(slow, t * 0.05 / (ideal + 0.2));
        }
        System.out.printf("ramp: worst overshoot %.6f %% of the way, slowest %.2f times the ideal%n", worst * 100, slow);
        assertTrue(worst < 1e-9, "overshoot " + worst); assertTrue(slow < 1.6, "slow " + slow);
    }
}
