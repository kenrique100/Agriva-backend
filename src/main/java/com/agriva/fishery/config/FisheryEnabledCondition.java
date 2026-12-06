package com.agriva.fishery.config;

import org.springframework.context.annotation.Condition;
import org.springframework.context.annotation.ConditionContext;
import org.springframework.core.type.AnnotatedTypeMetadata;

import java.util.Map;

public class FisheryEnabledCondition implements Condition {

    @Override
    public boolean matches(ConditionContext context, AnnotatedTypeMetadata metadata) {
        Map<String, Object> attrs = metadata.getAnnotationAttributes(
                ConditionalOnFishery.class.getName());
        String capability = attrs == null
                ? ""
                : String.valueOf(attrs.getOrDefault("capability", ""));

        if (!isEnabled(context, "agriva.fishery.enabled")) {
            return false;
        }
        if (capability != null && !capability.isBlank()) {
            String capabilityFlag = "agriva.fishery." + capability + ".enabled";
            return isEnabled(context, capabilityFlag);
        }
        return true;
    }

    private boolean isEnabled(ConditionContext context, String key) {
        String raw = context.getEnvironment().getProperty(key);
        return raw == null || Boolean.parseBoolean(raw);
    }
}