package project.aoop.space_sandbox.entity;

public record WarpGate(String id, String planet, double orbitAngleDeg,
                       double orbitRadius, double ringRadius, String exitGateId) {}