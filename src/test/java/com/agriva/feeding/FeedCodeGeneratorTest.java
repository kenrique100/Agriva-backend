package com.agriva.feeding;

import com.agriva.feeding.utils.FeedCodeGenerator;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;

class FeedCodeGeneratorTest {

    @Test
    void generatesExpectedFormat() {
        String code = FeedCodeGenerator.generateLotCode(LocalDate.of(2026, 12, 13));
        assertThat(code).matches("LOT-20261213-[0-9A-F]{6}");
    }

    @Test
    void nullDateUsesToday() {
        String code = FeedCodeGenerator.generateLotCode(null);
        assertThat(code).matches("LOT-\\d{8}-[0-9A-F]{6}");
    }

    @Test
    void successiveCallsProduceDistinctCodes() {
        LocalDate d = LocalDate.of(2026, 12, 13);
        String a = FeedCodeGenerator.generateLotCode(d);
        String b = FeedCodeGenerator.generateLotCode(d);
        assertThat(a).isNotEqualTo(b);
    }
}