package project.aoop.space_sandbox.service;

public record SlingshotRoute(String id, String from, String to, int minLevel,
                             double entryHalfAngleDeg, double gateRadiusFactor,
                             double minSpeed, double exitSpeed, double coastSeconds) {}