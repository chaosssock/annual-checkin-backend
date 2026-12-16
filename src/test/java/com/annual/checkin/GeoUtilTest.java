package com.annual.checkin;

import com.annual.checkin.util.GeoUtil;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class GeoUtilTest {

    private static final double VENUE_LAT = 31.230416;
    private static final double VENUE_LNG = 121.473701;

    @Test
    void 同一点距离为零() {
        assertEquals(0.0, GeoUtil.distance(VENUE_LAT, VENUE_LNG, VENUE_LAT, VENUE_LNG), 0.01);
    }

    @Test
    void 纬度偏移一公里约等于1111米() {
        double d = GeoUtil.distance(VENUE_LAT, VENUE_LNG, VENUE_LAT + 0.01, VENUE_LNG);
        assertTrue(d > 1100 && d < 1120, "实际=" + d);
    }

    @Test
    void 测试点_场内200米放行() {
        assertTrue(GeoUtil.inRange(31.232213, 121.473701, 35,
                VENUE_LAT, VENUE_LNG, 500, 1000));
    }

    @Test
    void 测试点_边界内490米放行() {
        assertTrue(GeoUtil.inRange(31.234818, 121.473701, 50,
                VENUE_LAT, VENUE_LNG, 500, 1000));
    }

    @Test
    void 测试点_边界外510米拒绝() {
        assertFalse(GeoUtil.inRange(31.234997, 121.473701, 50,
                VENUE_LAT, VENUE_LNG, 500, 1000));
    }

    @Test
    void 测试点_场外5公里拒绝() {
        assertFalse(GeoUtil.inRange(31.275332, 121.473701, 50,
                VENUE_LAT, VENUE_LNG, 500, 1000));
    }

    @Test
    void 精度过差拒绝_即使在会场内() {
        assertFalse(GeoUtil.inRange(VENUE_LAT, VENUE_LNG, 1001,
                VENUE_LAT, VENUE_LNG, 500, 1000));
        assertTrue(GeoUtil.inRange(VENUE_LAT, VENUE_LNG, 1000,
                VENUE_LAT, VENUE_LNG, 500, 1000));
    }

    @Test
    void 非法坐标拒绝() {
        assertFalse(GeoUtil.inRange(91, 0, 10, VENUE_LAT, VENUE_LNG, 500, 1000));
        assertFalse(GeoUtil.inRange(0, 181, 10, VENUE_LAT, VENUE_LNG, 500, 1000));
    }
}
