package project.aoop.space_sandbox.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "special-pickup")
public record SpecialPickupProperties(double laserCoreBurstSpeed,
                                      double laserCoreMagnetDelaySeconds,
                                      double laserCoreMagnetRadius,
                                      double laserCoreMagnetSpeed,
                                      double laserCoreTouchRadius) {}