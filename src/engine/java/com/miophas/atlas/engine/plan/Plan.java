// SPDX-License-Identifier: Apache-2.0
package com.miophas.atlas.engine.plan;

import java.util.List;
import java.util.Map;

/** What has to be done for one order. {@code jobs}: what comes first stands first. {@code takes}: what is taken from the store. {@code missing}: what nobody can make and is not there. */
public record Plan(String item, long count, List<Job> jobs, Map<String, Long> takes, Map<String, Long> missing, double eu, int steps, boolean tooLarge) {
    /** One recipe, {@code times} times; {@code uses}: what goes in, all times together; {@code after}: the jobs that must be done before. */
    public record Job(Recipe recipe, long times, Map<String, Long> uses, List<Integer> after) { }
    public boolean ready() { return missing.isEmpty() && !tooLarge; }
}
