package com.example.xiper.common.grid.format;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Clock;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Map;
import org.junit.jupiter.api.Test;

class FormattersTest {

    @Test
    void 숫자() {
        assertThat(new NumberFormatter().format(1234567, null, Map.of())).isEqualTo("1,234,567");
        assertThat(new NumberFormatter().format(3, null, Map.of("suffix", "회"))).isEqualTo("3회");
        assertThat(new NumberFormatter().format(null, null, Map.of())).isNull();
    }

    @Test
    void 상대시간() {
        LocalDateTime now = LocalDateTime.of(2026, 12, 22, 12, 0);
        Clock clock = Clock.fixed(now.atZone(ZoneId.systemDefault()).toInstant(), ZoneId.systemDefault());
        RelativeTimeFormatter f = new RelativeTimeFormatter(clock);

        assertThat(f.format(now.minusSeconds(10), null, Map.of())).isEqualTo("방금 전");
        assertThat(f.format(now.minusMinutes(5), null, Map.of())).isEqualTo("5분 전");
        assertThat(f.format(now.minusHours(3), null, Map.of())).isEqualTo("3시간 전");
        assertThat(f.format(now.minusDays(2), null, Map.of())).isEqualTo("2일 전");
        assertThat(f.format(now.minusDays(40), null, Map.of())).isEqualTo("2026-11-12");
    }
}
