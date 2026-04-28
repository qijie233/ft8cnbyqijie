package com.bg7yoz.ft8cn.ui;

import android.annotation.SuppressLint;
import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.TextView;

import com.bg7yoz.ft8cn.R;
import com.bg7yoz.ft8cn.cq.CqRankMethod;

import java.util.ArrayList;
import java.util.List;

/**
 * CQ排序方法下拉框适配器
 */
public class CqRankMethodSpinnerAdapter extends BaseAdapter {
    private final List<CqRankMethod> rankMethods = new ArrayList<>();
    private final Context mContext;

    public CqRankMethodSpinnerAdapter(Context context) {
        mContext = context;
        for (CqRankMethod method : CqRankMethod.values()) {
            rankMethods.add(method);
        }
    }

    @Override
    public int getCount() {
        return rankMethods.size();
    }

    @Override
    public Object getItem(int position) {
        return rankMethods.get(position);
    }

    @Override
    public long getItemId(int position) {
        return rankMethods.get(position).getValue();
    }

    @SuppressLint({"DefaultLocale", "ViewHolder", "InflateParams"})
    @Override
    public View getView(int position, View convertView, ViewGroup parent) {
        LayoutInflater inflater = LayoutInflater.from(mContext);
        convertView = inflater.inflate(R.layout.launch_supervision_spinner_item, null);
        if (convertView != null) {
            TextView textView = convertView.findViewById(R.id.timeOutTextView);
            CqRankMethod method = rankMethods.get(position);
            textView.setText(String.format("%d. %s", position + 1, method.getDisplayName()));
        }
        return convertView;
    }

    /**
     * 根据排序方法值获取位置
     */
    public static int getPositionByValue(int value) {
        for (int i = 0; i < CqRankMethod.values().length; i++) {
            if (CqRankMethod.values()[i].getValue() == value) {
                return i;
            }
        }
        return 3; // 默认返回 DIST_DECR
    }
}
