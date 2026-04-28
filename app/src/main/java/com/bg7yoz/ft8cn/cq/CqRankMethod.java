package com.bg7yoz.ft8cn.cq;

/**
 * CQ排序方法枚举 - 对应Otto的RankMethods
 *
 * @author BGY70Z
 */
public enum CqRankMethod {
    CALL_ORDER(0, "按呼叫顺序"),
    MOST_RECENT(1, "按最近时间"),
    DIST_INCR(2, "距离升序"),
    DIST_DECR(3, "距离降序"),
    SNR_INCR(4, "SNR升序"),
    SNR_DECR(5, "SNR降序"),
    AZ_NQUAD(6, "方位角-北(337.5°-22.5°)"),
    AZ_NEQUAD(7, "方位角-东北(22.5°-67.5°)"),
    AZ_EQUAD(8, "方位角-东(67.5°-112.5°)"),
    AZ_SEQUAD(9, "方位角-东南(112.5°-157.5°)"),
    AZ_SQUAD(10, "方位角-南(157.5°-202.5°)"),
    AZ_SWQUAD(11, "方位角-西南(202.5°-247.5°)"),
    AZ_WQUAD(12, "方位角-西(247.5°-292.5°)"),
    AZ_NWQUAD(13, "方位角-西北(292.5°-337.5°)");

    private final int value;
    private final String displayName;

    CqRankMethod(int value, String displayName) {
        this.value = value;
        this.displayName = displayName;
    }

    public int getValue() {
        return value;
    }

    public String getDisplayName() {
        return displayName;
    }

    public static CqRankMethod fromValue(int value) {
        for (CqRankMethod method : values()) {
            if (method.value == value) {
                return method;
            }
        }
        return DIST_DECR; // 默认值
    }

    // 判断是否为方位角排序方法
    public boolean isAzimuthMethod() {
        return value >= AZ_NQUAD.value && value <= AZ_NWQUAD.value;
    }

    // 获取方位角范围的方向名称
    public static String getAzimuthRangeName(int azimuth) {
        if (azimuth >= 337.5 || azimuth < 22.5) return "北(N)";
        if (azimuth >= 22.5 && azimuth < 67.5) return "东北(NE)";
        if (azimuth >= 67.5 && azimuth < 112.5) return "东(E)";
        if (azimuth >= 112.5 && azimuth < 157.5) return "东南(SE)";
        if (azimuth >= 157.5 && azimuth < 202.5) return "南(S)";
        if (azimuth >= 202.5 && azimuth < 247.5) return "西南(SW)";
        if (azimuth >= 247.5 && azimuth < 292.5) return "西(W)";
        if (azimuth >= 292.5 && azimuth < 337.5) return "西北(NW)";
        return "未知";
    }
}
