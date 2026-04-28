package com.bg7yoz.ft8cn.cq;

import android.util.Log;

import com.bg7yoz.ft8cn.Ft8Message;
import com.bg7yoz.ft8cn.GeneralVariables;
import com.bg7yoz.ft8cn.maidenhead.MaidenheadGrid;
import com.bg7yoz.ft8cn.database.DatabaseOpr;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Random;
import java.util.TreeMap;

/**
 * CQ呼叫队列管理器 - 核心类
 * 负责：
 * 1. 维护呼叫队列（按优先级排序）
 * 2. 计算每个呼叫的rank值
 * 3. 处理入队/出队逻辑
 * 4. 定向CQ管理
 * 5. 屏蔽列表管理
 *
 * @author BGY70Z
 */
public class CallQueueManager {
    private static final String TAG = "CallQueueManager";

    // 数据结构
    private TreeMap<Integer, CqCallEntry> callQueue;  // 按rank排序的队列
    private HashMap<String, CqCallEntry> callDict;     // 呼号→条目映射
    private HashMap<String, Integer> timeoutCallDict;  // 超时计数

    // 配置
    private int maxQueueSize = 50;            // 最大队列长度
    private int maxAutoGenEnqueue = 3;       // 最大自动入队数
    private int timeoutLimit = 3;            // 超时限制
    private int maxPrevTo = 10;              // 最大重复发送次数

    // 排序方法
    private CqRankMethod rankMethod = CqRankMethod.DIST_DECR;

    // 屏蔽列表
    private HashSet<String> blockList = new HashSet<>();
    private HashSet<String> unwantedCqList = new HashSet<>();

    // 定向CQ配置
    private ArrayList<String> directedCqPrefixes = new ArrayList<>();
    private Random random = new Random();
    private int directedCqIndex = 0;

    // 序列号生成器
    private int nextSequenceNumber = 1;

    // 数据库操作
    private DatabaseOpr databaseOpr;

    // 当前正在呼叫的目标
    private CqCallEntry currentCall = null;

    // 事件回调
    public interface OnQueueChangeListener {
        void onQueueChanged(ArrayList<CqCallEntry> queue);
    }
    private OnQueueChangeListener queueChangeListener;

    public CallQueueManager() {
        callQueue = new TreeMap<>();
        callDict = new HashMap<>();
        timeoutCallDict = new HashMap<>();
    }

    public void setDatabaseOpr(DatabaseOpr db) {
        this.databaseOpr = db;
    }

    public void setQueueChangeListener(OnQueueChangeListener listener) {
        this.queueChangeListener = listener;
    }

    // ==================== 配置方法 ====================

    public void setMaxQueueSize(int size) {
        this.maxQueueSize = size;
    }

    public int getMaxQueueSize() {
        return maxQueueSize;
    }

    public void setMaxAutoGenEnqueue(int max) {
        this.maxAutoGenEnqueue = max;
    }

    public int getMaxAutoGenEnqueue() {
        return maxAutoGenEnqueue;
    }

    public void setTimeoutLimit(int limit) {
        this.timeoutLimit = limit;
    }

    public int getTimeoutLimit() {
        return timeoutLimit;
    }

    public void setRankMethod(CqRankMethod method) {
        this.rankMethod = method;
    }

    public CqRankMethod getRankMethod() {
        return rankMethod;
    }

    public void setBlockList(HashSet<String> list) {
        this.blockList = list;
    }

    public HashSet<String> getBlockList() {
        return blockList;
    }

    public void addToBlockList(String prefix) {
        blockList.add(prefix.toUpperCase().trim());
    }

    public void removeFromBlockList(String prefix) {
        blockList.remove(prefix.toUpperCase().trim());
    }

    public boolean isBlocked(String callsign) {
        if (callsign == null) return false;
        String upperCall = callsign.toUpperCase();
        for (String prefix : blockList) {
            if (upperCall.startsWith(prefix)) {
                return true;
            }
        }
        return false;
    }

    public void setDirectedCqPrefixes(ArrayList<String> prefixes) {
        this.directedCqPrefixes = prefixes;
    }

    public ArrayList<String> getDirectedCqPrefixes() {
        return directedCqPrefixes;
    }

    /**
     * 获取下一个定向CQ前缀（随机选择）
     */
    public String getNextDirectedCq() {
        if (directedCqPrefixes == null || directedCqPrefixes.isEmpty()) {
            return "";
        }
        String prefix = directedCqPrefixes.get(random.nextInt(directedCqPrefixes.size()));
        return prefix.length() <= 4 ? prefix : "";
    }

    // ==================== 队列操作 ====================

    /**
     * 添加呼叫到队列
     */
    public boolean addEntry(Ft8Message msg) {
        return addEntry(msg, false);
    }

    /**
     * 添加呼叫到队列
     * @param msg FT8消息
     * @param isManual  是否手动选择
     */
    public boolean addEntry(Ft8Message msg, boolean isManual) {
        String call = msg.getCallsignFrom();

        // 检查是否已屏蔽
        if (isBlocked(call)) {
            Log.d(TAG, "addEntry: blocked call " + call);
            return false;
        }

        // 检查是否已在队列中
        if (callDict.containsKey(call)) {
            Log.d(TAG, "addEntry: call already in queue " + call);
            return false;
        }

        // 检查队列是否已满
        if (callQueue.size() >= maxQueueSize) {
            Log.d(TAG, "addEntry: queue is full");
            return false;
        }

        // 创建队列条目
        CqCallEntry entry = CqCallEntry.fromFt8Message(msg);
        entry.autoGen = !isManual;
        entry.isManualSelected = isManual;
        entry.sequenceNumber = getNextSequenceNumber();

        // 设置优先级
        entry.priority = calculatePriority(entry);

        // 计算距离和方位角
        calculateDistanceAndAzimuth(entry);

        // 计算rank值
        calculateRank(entry);

        // 添加到队列
        callDict.put(call, entry);
        insertIntoQueue(entry);

        Log.d(TAG, "addEntry: added " + entry);
        notifyQueueChanged();
        return true;
    }

    /**
     * 将条目插入队列（按rank排序）
     */
    private void insertIntoQueue(CqCallEntry entry) {
        // TreeMap会自动按key排序
        // 如果rank相同，使用sequenceNumber作为次级排序
        int key = entry.rank;
        while (callQueue.containsKey(key)) {
            key++; // 避免key冲突
        }
        entry.rank = key;
        callQueue.put(key, entry);
    }

    /**
     * 获取下一个要呼叫的条目
     */
    public CqCallEntry getNextCall() {
        if (callQueue.isEmpty()) {
            return null;
        }

        // 获取最高优先级的条目
        CqCallEntry entry = callQueue.firstEntry().getValue();
        if (entry == null) {
            return null;
        }

        // 检查超时
        if (checkTimeout(entry)) {
            removeEntry(entry.callsign);
            incrementTimeout(entry.callsign);
            return getNextCall(); // 递归获取下一个
        }

        // 移出队列并返回
        callQueue.remove(entry.rank);
        callDict.remove(entry.callsign);
        currentCall = entry;

        notifyQueueChanged();
        return entry;
    }

    /**
     * 获取但不移出队列中的下一个条目
     */
    public CqCallEntry peekNextCall() {
        if (callQueue.isEmpty()) {
            return null;
        }
        return callQueue.firstEntry().getValue();
    }

    /**
     * 从队列移除指定呼号
     */
    public boolean removeEntry(String callsign) {
        CqCallEntry entry = callDict.get(callsign);
        if (entry == null) {
            return false;
        }
        callQueue.remove(entry.rank);
        callDict.remove(callsign);
        notifyQueueChanged();
        return true;
    }

    /**
     * 清空队列
     */
    public void clearQueue() {
        callQueue.clear();
        callDict.clear();
        timeoutCallDict.clear();
        currentCall = null;
        notifyQueueChanged();
    }

    /**
     * 获取当前队列副本
     */
    public ArrayList<CqCallEntry> getQueueCopy() {
        ArrayList<CqCallEntry> list = new ArrayList<>();
        for (CqCallEntry entry : callQueue.values()) {
            list.add(entry);
        }
        return list;
    }

    /**
     * 获取队列大小
     */
    public int getQueueSize() {
        return callQueue.size();
    }

    /**
     * 检查指定呼号是否在队列中
     */
    public boolean contains(String callsign) {
        return callDict.containsKey(callsign);
    }

    /**
     * 获取当前正在呼叫的目标
     */
    public CqCallEntry getCurrentCall() {
        return currentCall;
    }

    /**
     * 清除当前呼叫
     */
    public void clearCurrentCall() {
        currentCall = null;
    }

    // ==================== 优先级和排序 ====================

    /**
     * 计算优先级
     */
    private int calculatePriority(CqCallEntry entry) {
        // 手动选择最高优先级
        if (entry.isManualSelected) {
            return CqPriority.PRIORITY_MANUAL_SEL;
        }

        // 呼叫我的呼号
        if (GeneralVariables.checkIsMyCallsign(entry.toCallsign)) {
            return CqPriority.PRIORITY_TO_MYCALL;
        }

        // 定向CQ（Wanted CQ）
        if (isWantedCq(entry)) {
            return CqPriority.PRIORITY_WANTED_CQ;
        }

        // 新国家判断
        if (entry.isNewCountry) {
            return CqPriority.PRIORITY_NEW_COUNTRY;
        }

        if (entry.isNewCountryOnBand) {
            return CqPriority.PRIORITY_NEW_COUNTRY_ON_BAND;
        }

        return CqPriority.PRIORITY_DEFAULT;
    }

    /**
     * 检查是否为Wanted CQ（定向CQ）
     */
    private boolean isWantedCq(CqCallEntry entry) {
        if (directedCqPrefixes == null || directedCqPrefixes.isEmpty()) {
            return false;
        }
        String message = entry.toCallsign;
        for (String prefix : directedCqPrefixes) {
            if (message.contains(prefix)) {
                return true;
            }
        }
        return false;
    }

    /**
     * 计算距离和方位角
     */
    private void calculateDistanceAndAzimuth(CqCallEntry entry) {
        String myGrid = GeneralVariables.getMyMaidenhead4Grid();
        if (myGrid == null || myGrid.isEmpty() || entry.maidenGrid == null || entry.maidenGrid.isEmpty()) {
            entry.distance = 0;
            entry.azimuth = 0;
            return;
        }

        entry.distance = (int) MaidenheadGrid.getDist(myGrid, entry.maidenGrid);
        entry.azimuth = MaidenheadGrid.getAzimuth(myGrid, entry.maidenGrid);
    }

    /**
     * 计算rank值
     * rank值越小，优先级越高
     */
    public void calculateRank(CqCallEntry entry) {
        // 高优先级呼叫使用大范围值确保不会被超越
        if (entry.priority < CqPriority.PRIORITY_DEFAULT) {
            int range = 8388608 / CqPriority.PRIORITY_DEFAULT;
            entry.rank = (range * (CqPriority.PRIORITY_DEFAULT - entry.priority))
                    + (-1 * entry.sequenceNumber);
            return;
        }

        // 根据rankMethod计算
        switch (rankMethod) {
            case CALL_ORDER:
                entry.rank = -1 * entry.sequenceNumber;
                break;
            case MOST_RECENT:
                entry.rank = entry.sequenceNumber;
                break;
            case DIST_DECR:
                entry.rank = entry.distance;
                break;
            case DIST_INCR:
                // 使用地球半周长减去距离，实现距离越近rank越小
                int earthDiameter = 20015; // km
                entry.rank = entry.distance > 0 ? earthDiameter - entry.distance : entry.distance;
                break;
            case SNR_DECR:
                entry.rank = entry.snr;
                break;
            case SNR_INCR:
                entry.rank = entry.snr * -1;
                break;
            default:
                // 方位角排序
                entry.rank = getAzimuthRank(entry.azimuth);
                break;
        }
    }

    /**
     * 计算方位角rank
     */
    private int getAzimuthRank(int azimuth) {
        switch (rankMethod) {
            case AZ_NQUAD:
                // 北 (337.5-22.5)
                if ((azimuth >= 337.5 && azimuth <= 360) || (azimuth >= 0 && azimuth < 22.5)) {
                    return 0;
                }
                return Math.abs(azimuth - 0);
            case AZ_NEQUAD:
                // 东北 (22.5-67.5)
                if (azimuth >= 22.5 && azimuth < 67.5) {
                    return 0;
                }
                return Math.abs(azimuth - 45);
            case AZ_EQUAD:
                // 东 (67.5-112.5)
                if (azimuth >= 67.5 && azimuth < 112.5) {
                    return 0;
                }
                return Math.abs(azimuth - 90);
            case AZ_SEQUAD:
                // 东南 (112.5-157.5)
                if (azimuth >= 112.5 && azimuth < 157.5) {
                    return 0;
                }
                return Math.abs(azimuth - 135);
            case AZ_SQUAD:
                // 南 (157.5-202.5)
                if (azimuth >= 157.5 && azimuth < 202.5) {
                    return 0;
                }
                return Math.abs(azimuth - 180);
            case AZ_SWQUAD:
                // 西南 (202.5-247.5)
                if (azimuth >= 202.5 && azimuth < 247.5) {
                    return 0;
                }
                return Math.abs(azimuth - 225);
            case AZ_WQUAD:
                // 西 (247.5-292.5)
                if (azimuth >= 247.5 && azimuth < 292.5) {
                    return 0;
                }
                return Math.abs(azimuth - 270);
            case AZ_NWQUAD:
                // 西北 (292.5-337.5)
                if (azimuth >= 292.5 && azimuth < 337.5) {
                    return 0;
                }
                return Math.abs(azimuth - 315);
            default:
                return 0;
        }
    }

    // ==================== 超时和状态管理 ====================

    /**
     * 检查是否超时
     */
    private boolean checkTimeout(CqCallEntry entry) {
        if (timeoutLimit <= 0) {
            return false; // 0表示不限制
        }
        Integer count = timeoutCallDict.get(entry.callsign);
        return count != null && count >= timeoutLimit;
    }

    /**
     * 增加超时计数
     */
    private void incrementTimeout(String callsign) {
        Integer count = timeoutCallDict.get(callsign);
        if (count == null) {
            count = 0;
        }
        timeoutCallDict.put(callsign, count + 1);
    }

    /**
     * 重置超时计数
     */
    public void resetTimeout(String callsign) {
        timeoutCallDict.remove(callsign);
    }

    /**
     * 获取序列号
     */
    private int getNextSequenceNumber() {
        return nextSequenceNumber++;
    }

    // ==================== 事件通知 ====================

    private void notifyQueueChanged() {
        if (queueChangeListener != null) {
            queueChangeListener.onQueueChanged(getQueueCopy());
        }
    }
}
