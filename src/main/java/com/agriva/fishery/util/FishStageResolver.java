package com.agriva.fishery.util;

import com.agriva.fishery.config.FishStageProperties;
import com.agriva.fishery.model.enums.FishStage;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;

@Component
@RequiredArgsConstructor
public class FishStageResolver {

    private final FishStageProperties props;

    public String resolve(BigDecimal avgWeightG) {
        if (avgWeightG == null || avgWeightG.signum() <= 0) return null;
        return toStage(avgWeightG).name();
    }

    public FishStage toStage(BigDecimal avgWeightG) {
        if (avgWeightG == null || avgWeightG.signum() <= 0) return null;
        if (avgWeightG.compareTo(props.getFryMaxG())        < 0) return FishStage.FRY;
        if (avgWeightG.compareTo(props.getFingerlingMaxG()) < 0) return FishStage.FINGERLING;
        if (avgWeightG.compareTo(props.getJuvenileMaxG())   < 0) return FishStage.JUVENILE;
        if (avgWeightG.compareTo(props.getGrowerMaxG())     < 0) return FishStage.GROWER;
        return FishStage.ADULT;
    }

    public BigDecimal getFryMaxG()        { return props.getFryMaxG(); }
    public BigDecimal getFingerlingMaxG() { return props.getFingerlingMaxG(); }
    public BigDecimal getJuvenileMaxG()   { return props.getJuvenileMaxG(); }
    public BigDecimal getGrowerMaxG()     { return props.getGrowerMaxG(); }
}