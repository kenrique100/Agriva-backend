package com.agriva.fishery.mapper;

import com.agriva.fishery.model.dto.response.WaterReadingResponse;
import com.agriva.fishery.model.entity.WaterReading;
import com.agriva.fishery.model.enums.WaterParameter;
import com.agriva.fishery.model.enums.WaterStatus;
import org.springframework.stereotype.Component;

import java.util.Map;
import java.util.stream.Collectors;

@Component
public class WaterReadingMapper {

    public WaterReadingResponse toResponse(WaterReading r) {
        return toResponse(r, null);
    }

    public WaterReadingResponse toResponse(WaterReading r,
                                           Map<WaterParameter, WaterStatus> perParam) {
        Map<String, String> perParamStr = perParam == null ? null
                : perParam.entrySet().stream()
                  .collect(Collectors.toMap(e -> e.getKey().name(),
                          e -> e.getValue().name()));
        return WaterReadingResponse.builder()
                .id(r.getId()).pondId(r.getPondId())
                .measuredAt(r.getMeasuredAt()).session(r.getSession()).source(r.getSource())
                .temperatureC(r.getTemperatureC())
                .dissolvedOxygenMgL(r.getDissolvedOxygenMgL())
                .ph(r.getPh())
                .ammoniaMgL(r.getAmmoniaMgL())
                .nitriteMgL(r.getNitriteMgL())
                .nitrateMgL(r.getNitrateMgL())
                .alkalinityMgL(r.getAlkalinityMgL())
                .hardnessMgL(r.getHardnessMgL())
                .salinityPpt(r.getSalinityPpt())
                .turbidityNtu(r.getTurbidityNtu())
                .status(r.getStatus())
                .perParameterStatus(perParamStr)
                .notes(r.getNotes())
                .voided(r.getVoidedAt() != null)
                .createdAt(r.getCreatedAt())
                .build();
    }
}