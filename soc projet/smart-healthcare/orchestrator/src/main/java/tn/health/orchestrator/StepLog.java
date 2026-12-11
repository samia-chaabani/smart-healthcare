package tn.health.orchestrator;

/** Trace d'une étape du workflow, affichée dans le client web. */
public record StepLog(String step, String protocol, boolean success, String detail) {}
