package com.bg7yoz.ft8cn.cq;

import com.bg7yoz.ft8cn.Ft8Message;

/**
 * CQ队列条目 - 对应Otto的EnqueueDecodeMessage
 * 存储呼叫的完整信息及优先级/排序数据
 *
 * @author BGY70Z
 */
public class CqCallEntry implements Comparable<CqCallEntry> {
    // 基础信息（来自Ft8Message）
    public Ft8Message message;          // 原始FT8消息
    public String callsign;            // 呼叫方呼号
    public String toCallsign;           // 被呼叫方（如CQ）
    public String maidenGrid;          // 网格
    public int snr;                    // 信噪比
    public float time_sec;            // 时间偏移
    public long utcTime;               // UTC时间戳
    public long band;                  // 波段
    public float freq_hz;              // 频率

    // 优先级信息（对应Otto的CallPriority）
    public int priority = CqPriority.PRIORITY_DEFAULT;

    // 排序信息
    public int distance;               // 距离(km)
    public int azimuth;                // 方位角(度)
    public int rank;                   // 排序值（越小越优先）
    public int sequenceNumber;         // 序列号（用于同优先级 Tie-breaker）

    // 标识信息
    public boolean isDx = false;              // 是否DX（大洲不同）
    public boolean isNewCountry = false;     // 是否新国家
    public boolean isNewCountryOnBand = false; // 是否新国家本波段
    public boolean isNewCallOnBand = false;    // 是否新呼号本波段
    public boolean isNewCallAnyBand = false;  // 是否新呼号任意波段
    public boolean autoGen = true;           // 是否自动生成（false=手动选择）
    public boolean isManualSelected = false; // 是否手动选中
    public String country = "";               // 国家
    public String continent = "";             // 大洲

    // 状态信息
    public long enqueueTime;          // 入队时间
    public int timeoutCount;          // 超时计数

    /**
     * 构造函数
     */
    public CqCallEntry() {
        this.enqueueTime = System.currentTimeMillis();
        this.timeoutCount = 0;
    }

    /**
     * 从Ft8Message创建CqCallEntry
     */
    public static CqCallEntry fromFt8Message(Ft8Message msg) {
        CqCallEntry entry = new CqCallEntry();
        entry.message = msg;
        entry.callsign = msg.getCallsignFrom();
        entry.toCallsign = msg.getCallsignTo();
        entry.maidenGrid = msg.extraInfo;
        entry.snr = msg.snr;
        entry.time_sec = msg.time_sec;
        entry.utcTime = msg.utcTime;
        entry.band = msg.band;
        entry.freq_hz = msg.freq_hz;
        return entry;
    }

    /**
     * 比较方法 - 按rank排序
     */
    @Override
    public int compareTo(CqCallEntry o) {
        if (this.rank != o.rank) {
            return Integer.compare(this.rank, o.rank);
        }
        // 同rank时，按sequenceNumber降序（后来的优先）
        return Integer.compare(o.sequenceNumber, this.sequenceNumber);
    }

    @Override
    public String toString() {
        return String.format("CqCallEntry[%s->%s, pri=%d, rank=%d, snr=%d, dist=%dkm, az=%d°]",
                callsign, toCallsign, priority, rank, snr, distance, azimuth);
    }
}
