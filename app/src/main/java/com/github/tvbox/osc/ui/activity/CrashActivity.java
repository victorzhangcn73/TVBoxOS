package com.github.tvbox.osc.ui.activity;

import android.app.Activity;
import android.graphics.Color;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import com.github.tvbox.osc.util.PyCrashHandler;

import java.io.BufferedReader;
import java.io.FileReader;

/** PY 测试包专用：屏幕显示崩溃堆栈，遥控器可上下滚动。 */
public class CrashActivity extends Activity {

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        String text = getIntent() != null ? getIntent().getStringExtra("text") : null;
        if (text == null || text.length() == 0) {
            java.io.File f = PyCrashHandler.lastCrashFile(this);
            if (f != null) {
                StringBuilder sb = new StringBuilder();
                try {
                    BufferedReader br = new BufferedReader(new FileReader(f));
                    String line;
                    while ((line = br.readLine()) != null) sb.append(line).append('\n');
                    br.close();
                } catch (Throwable ignored) {
                    sb.append("读取失败: ").append(ignored);
                }
                text = "文件: " + f.getName() + "\n\n" + sb.toString();
            } else {
                text = "没有找到崩溃记录";
            }
        }

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Color.rgb(24, 12, 12));
        root.setPadding(32, 24, 32, 24);

        TextView title = new TextView(this);
        title.setText("【PY 测试包】崩溃诊断");
        title.setTextColor(Color.rgb(255, 120, 120));
        title.setTextSize(24);
        title.setGravity(Gravity.CENTER);
        root.addView(title, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        ScrollView sv = new ScrollView(this);
        sv.setBackgroundColor(Color.rgb(12, 12, 12));
        TextView tv = new TextView(this);
        tv.setText(text);
        tv.setTextSize(13);
        tv.setTextColor(Color.rgb(220, 230, 220));
        tv.setPadding(16, 16, 16, 16);
        sv.addView(tv, new ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        sv.setFocusable(true);
        sv.requestFocus();
        LinearLayout.LayoutParams svLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f);
        svLp.topMargin = 20;
        svLp.bottomMargin = 20;
        root.addView(sv, svLp);

        Button close = new Button(this);
        close.setText("退出诊断页");
        close.setTextSize(18);
        close.setFocusable(true);
        close.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                finish();
            }
        });
        root.addView(close, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        setContentView(root);
    }
}
