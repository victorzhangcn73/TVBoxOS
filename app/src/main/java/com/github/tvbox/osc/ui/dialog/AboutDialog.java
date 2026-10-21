package com.github.tvbox.osc.ui.dialog;

import android.content.Context;
import android.widget.TextView;

import androidx.annotation.NonNull;

import com.github.tvbox.osc.R;
import com.github.tvbox.osc.util.DefaultConfig;

import org.jetbrains.annotations.NotNull;

public class AboutDialog extends BaseDialog {

    public AboutDialog(@NonNull @NotNull Context context) {
        super(context);
        setContentView(R.layout.dialog_about);
        // 显示与 APK 文件名时间戳一致的完整版本号（versionName = 1.0.1.<编译时间>）
        TextView tvVersion = findViewById(R.id.tvAboutVersion);
        if (tvVersion != null) {
            String versionName = DefaultConfig.getAppVersionName(context);
            tvVersion.setText("BroTV v" + (versionName == null || versionName.isEmpty() ? "unknown" : versionName));
        }
    }
}
