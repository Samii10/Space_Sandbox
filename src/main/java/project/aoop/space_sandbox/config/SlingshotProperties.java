package project.aoop.space_sandbox.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import project.aoop.space_sandbox.service.SlingshotRoute;

import java.util.List;

@ConfigurationProperties(prefix = "slingshot")
public record SlingshotProperties(List<SlingshotRoute> routes, double swingSeconds,
                                  double periapsisRadiusFactor,
                                  double lockedPlanetPullZoneFactor,
                                  double coastClearance,
                                  double wrongSideFlashSeconds) {
    public SlingshotProperties {
        routes = routes == null ? List.of() : List.copyOf(routes);
    }
}