package project.aoop.space_sandbox.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import project.aoop.space_sandbox.service.LevelFlowService;

import java.util.List;
import java.util.Map;

@ConfigurationProperties(prefix = "levelflow")
public record LevelFlowProperties(Map<Integer, LevelRule> levels) {
    public LevelFlowProperties {
        levels = levels == null ? Map.of() : Map.copyOf(levels);
    }

    public record LevelRule(List<LevelFlowService.Step> requires, boolean relay) {
        public LevelRule {
            requires = requires == null ? List.of() : List.copyOf(requires);
        }
    }
}