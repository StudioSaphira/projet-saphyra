package net.saphyra.common.execution.api.task;

import net.minecraft.resources.Identifier;

/** Optional process-wide policy. Publish before server startup under KEY via ServiceDirectory. */
public interface SchedulingPolicy {
    Identifier KEY = Identifier.fromNamespaceAndPath("saphyra", "scheduling_policy");

    /** Maximum active submissions per server or dimension scope. */
    default int capacity() { return 4096; }

    /** Effective dispatch priority. Called once at submission. */
    default int priority(Identifier id, TaskPlan plan) { return plan.priority(); }
}
