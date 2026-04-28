package com.bg7yoz.ft8cn.cq;

/**
 * CQ呼叫优先级枚举 - 对应Otto的CallPriority
 * 数值越小，优先级越高
 *
 * @author BGY70Z
 */
public class CqPriority {
    // 优先级常量
    public static final int PRIORITY_RESERVED = 0;           // 保留
    public static final int PRIORITY_NEW_COUNTRY = 1;        // 新国家（任何频段）
    public static final int PRIORITY_NEW_COUNTRY_ON_BAND = 2;// 新国家在本频段
    public static final int PRIORITY_TO_MYCALL = 3;          // 呼叫我的呼号
    public static final int PRIORITY_MANUAL_SEL = 4;         // 手动选择
    public static final int PRIORITY_WANTED_CQ = 5;         // 定向CQ/Wanted CQ
    public static final int PRIORITY_DEFAULT = 6;           // 默认优先级

    // 获取优先级的显示名称
    public static String getDisplayName(int priority) {
        switch (priority) {
            case PRIORITY_RESERVED:
                return "保留";
            case PRIORITY_NEW_COUNTRY:
                return "新国家";
            case PRIORITY_NEW_COUNTRY_ON_BAND:
                return "新国家(本波段)";
            case PRIORITY_TO_MYCALL:
                return "呼叫我的";
            case PRIORITY_MANUAL_SEL:
                return "手动选择";
            case PRIORITY_WANTED_CQ:
                return "定向CQ";
            case PRIORITY_DEFAULT:
                return "默认";
            default:
                return "未知";
        }
    }
}
