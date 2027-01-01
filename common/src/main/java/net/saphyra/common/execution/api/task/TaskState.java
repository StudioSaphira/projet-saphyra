package net.saphyra.common.execution.api.task;

/** Observable state of a single submission. A repeating task returns to SCHEDULED between runs. */
public enum TaskState {
    SCHEDULED, RUNNING, COMPLETED, CANCELLED, FAILED
}
