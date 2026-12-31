package project.aoop.space_sandbox.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import project.aoop.space_sandbox.entity.WarpGate;

import java.util.List;

@ConfigurationProperties(prefix = "warp")
public record WarpProperties(List<WarpGate> gates, double chargeSeconds,
                             double tunnelSeconds, double arriveSeconds,
                             double entryRadiusFactor, double arrivalSpeed) {
    public WarpProperties {
        gates = gates == null ? List.of() : List.copyOf(gates);
    }
}