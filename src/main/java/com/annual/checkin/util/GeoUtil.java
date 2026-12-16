package com.annual.checkin.util;

/**
 * 地理距离计算（Haversine 公式）。
 */
public final class GeoUtil {

    private static final double EARTH_RADIUS_M = 6_371_000.0;

    private GeoUtil() {}

    /**
     * 计算两点球面距离（米）。
     *
     * @param lat1 纬度1
     * @param lng1 经度1
     * @param lat2 纬度2
     * @param lng2 经度2
     * @return 距离（米）
     */
    public static double distance(double lat1, double lng1, double lat2, double lng2) {
        double dLat = Math.toRadians(lat2 - lat1);
        double dLng = Math.toRadians(lng2 - lng1);
        double a = Math.sin(dLat / 2) * Math.sin(dLat / 2)
                + Math.cos(Math.toRadians(lat1)) * Math.cos(Math.toRadians(lat2))
                * Math.sin(dLng / 2) * Math.sin(dLng / 2);
        double c = 2 * Math.atan2(Math.sqrt(a), Math.sqrt(1 - a));
        return EARTH_RADIUS_M * c;
    }

    /**
     * 定位是否有效：
     * 距离在半径内，且精度不超过上限。
     */
    public static boolean inRange(double lat, double lng, double accuracy,
                                  double venueLat, double venueLng,
                                  int radiusM, int accuracyLimitM) {
        if (lat < -90 || lat > 90 || lng < -180 || lng > 180) {
            return false;
        }
        if (accuracy < 0 || accuracy > accuracyLimitM) {
            return false;
        }
        return distance(lat, lng, venueLat, venueLng) <= radiusM;
    }
}
