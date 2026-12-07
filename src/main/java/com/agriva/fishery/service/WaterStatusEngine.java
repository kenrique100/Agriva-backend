package com.agriva.fishery.service;

import com.agriva.fishery.model.entity.WaterReading;
import com.agriva.fishery.model.entity.WaterThreshold;
import com.agriva.fishery.model.enums.WaterParameter;
import com.agriva.fishery.model.enums.WaterStatus;
import com.agriva.fishery.repository.WaterThresholdRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Component
@RequiredArgsConstructor
public class WaterStatusEngine {

    private final WaterThresholdRepository thresholdRepo;

    public WaterStatus computeStatus(UUID farmId, String species, String stage, WaterReading reading) {
        Map<WaterParameter, BigDecimal> values = extractValues(reading);
        if (values.isEmpty()) return WaterStatus.UNKNOWN;

        List<WaterThreshold> thresholds = thresholdRepo.findApplicable(farmId, species, stage);
        Map<String, WaterThreshold> byParam = new java.util.HashMap<>();
        thresholds.forEach(t -> byParam.put(t.getParameter(), t));

        WaterStatus worst = WaterStatus.OPTIMAL;
        for (Map.Entry<WaterParameter, BigDecimal> e : values.entrySet()) {
            WaterThreshold t = byParam.get(e.getKey().name());
            if (t == null) continue;
            WaterStatus s = evaluate(e.getValue(), t);
            if (s.ordinal() > worst.ordinal()) {
                worst = s;
            }
        }
        return worst;
    }

    public Map<WaterParameter, WaterStatus> computePerParameter(UUID farmId, String species, String stage, WaterReading reading) {
        Map<WaterParameter, WaterStatus> out = new EnumMap<>(WaterParameter.class);
        List<WaterThreshold> thresholds = thresholdRepo.findApplicable(farmId, species, stage);
        Map<String, WaterThreshold> byParam = new java.util.HashMap<>();
        thresholds.forEach(t -> byParam.put(t.getParameter(), t));

        extractValues(reading).forEach((p, v) -> {
            WaterThreshold t = byParam.get(p.name());
            out.put(p, t == null ? WaterStatus.UNKNOWN : evaluate(v, t));
        });
        return out;
    }

    private Map<WaterParameter, BigDecimal> extractValues(WaterReading r) {
        Map<WaterParameter, BigDecimal> m = new EnumMap<>(WaterParameter.class);
        if (r.getTemperatureC() != null) m.put(WaterParameter.TEMPERATURE, r.getTemperatureC());
        if (r.getDissolvedOxygenMgL() != null) m.put(WaterParameter.DISSOLVED_OXYGEN, r.getDissolvedOxygenMgL());
        if (r.getPh() != null) m.put(WaterParameter.PH, r.getPh());
        if (r.getAmmoniaMgL() != null) m.put(WaterParameter.AMMONIA, r.getAmmoniaMgL());
        if (r.getNitriteMgL() != null) m.put(WaterParameter.NITRITE, r.getNitriteMgL());
        if (r.getNitrateMgL() != null) m.put(WaterParameter.NITRATE, r.getNitrateMgL());
        if (r.getAlkalinityMgL() != null) m.put(WaterParameter.ALKALINITY, r.getAlkalinityMgL());
        if (r.getHardnessMgL() != null) m.put(WaterParameter.HARDNESS, r.getHardnessMgL());
        if (r.getSalinityPpt() != null) m.put(WaterParameter.SALINITY, r.getSalinityPpt());
        if (r.getTurbidityNtu() != null) m.put(WaterParameter.TURBIDITY, r.getTurbidityNtu());
        return m;
    }

    private WaterStatus evaluate(BigDecimal value, WaterThreshold t) {
        // Critical first
        if (t.getCriticalMin() != null && value.compareTo(t.getCriticalMin()) < 0) return WaterStatus.CRITICAL;
        if (t.getCriticalMax() != null && value.compareTo(t.getCriticalMax()) > 0) return WaterStatus.CRITICAL;
        // Warning
        if (t.getWarningMin() != null && value.compareTo(t.getWarningMin()) < 0) return WaterStatus.WARNING;
        if (t.getWarningMax() != null && value.compareTo(t.getWarningMax()) > 0) return WaterStatus.WARNING;
        // Optimal
        return WaterStatus.OPTIMAL;
    }
}