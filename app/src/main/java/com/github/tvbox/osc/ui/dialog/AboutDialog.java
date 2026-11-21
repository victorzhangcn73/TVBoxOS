package com.github.tvbox.osc.ui.dialog;

import android.content.Context;
import android.view.View;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;

import com.github.tvbox.osc.R;
import com.github.tvbox.osc.util.AppUpdateChecker;
import com.github.tvbox.osc.util.DefaultConfig;

import org.jetbrains.annotations.NotNull;

public class AboutDialog extends BaseDialog {

    private AppUpdateChecker.Version foundVersion;
    private int localCode;
    private TextView tvCheck;
    private TextView tvStatus;

    public AboutDialog(@NonNull @NotNull Context context) {
        super(context);
        setContentView(R.layout.dialog_about);
        // 显示与 APK 文件名时间戳一致的完整版本号（versionName = 1.0.1.<编译时间>）
        // versionCode = yyDDDHHmm（例 263071236 = 26年306天12:36），同样随编译时间递增
        TextView tvVersion = findViewById(R.id.tvAboutVersion);
        if (tvVersion != null) {
            String versionName = DefaultConfig.getAppVersionName(context);
            localCode = DefaultConfig.getAppVersionCode(context);
            String name = (versionName == null || versionName.isEmpty()) ? "unknown" : versionName;
            tvVersion.setText("BroTV v" + name + " (code " + localCode + ")");
        }

        tvCheck = findViewById(R.id.tvCheckUpdate);
        tvStatus = findViewById(R.id.tvUpdateStatus);
        if (tvCheck != null) {
            tvCheck.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) { onCheckClicked(); }
            });
            // ★初始焦点（2026-11-21 用户反馈"进入页面没有焦点、按钮没有选中样式"）：
            //   电视遥控器必须先有焦点才能操作；对话框弹出即聚焦"检查更新"按钮。
            tvCheck.setFocusableInTouchMode(true);
            tvCheck.requestFocus();
            tvCheck.requestFocusFromTouch();
        }
    }

    /** 弹窗显示后再要一次焦点：对话框窗口创建前 requestFocus 可能无效。 */
    @Override
    public void show() {
        super.show();
        if (tvCheck != null) {
            tvCheck.requestFocus();
            tvCheck.requestFocusFromTouch();
        }
    }

    private void onCheckClicked() {
        // 若已发现新版本，再点一次即下载安装
        if (foundVersion != null) {
            tvCheck.setText("正在下载…");
            tvStatus.setText("正在下载新版，请稍候");
            AppUpdateChecker.downloadAndInstall(getContext(), foundVersion, localCode);
            return;
        }
        tvCheck.setText("正在检查…");
        tvStatus.setText("");
        AppUpdateChecker.check(getContext(), new AppUpdateChecker.CheckCallback() {
            @Override public void onResult(AppUpdateChecker.Version version, String error) {
                if (error != null) {
                    tvCheck.setText("检查更新");
                    tvStatus.setText("检查失败：" + error);
                    return;
                }
                if (AppUpdateChecker.isNewer(version.code, localCode)) {
                    foundVersion = version;
                    tvCheck.setText("下载并安装 v" + version.code);
                    String note = version.note == null ? "" : version.note;
                    tvStatus.setText("发现新版本 v" + version.code + "\n" + note);
                } else {
                    tvCheck.setText("检查更新");
                    tvStatus.setText("已是最新版本");
                }
            }
        });
    }
}
