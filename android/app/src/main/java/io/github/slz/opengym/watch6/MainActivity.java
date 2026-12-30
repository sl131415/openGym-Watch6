package io.github.slz.opengym.watch6;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.os.Bundle;
import android.text.InputType;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;

/**
 * Apple-inspired dark UI companion bridge v0.2.0 for Redmi Watch 6 & self-hosted openGym servers.
 * Includes native 7-day sleep & RHR trend chart and Bluetooth link diagnostics dialog.
 * Crafted by SLZ (3179382863@qq.com).
 */
public final class MainActivity extends Activity {
    private static final int BG_BLACK = Color.parseColor("#000000");
    private static final int BG_CARD = Color.parseColor("#1C1C1E");
    private static final int BG_INPUT = Color.parseColor("#2C2C2E");
    private static final int STROKE_CARD = Color.parseColor("#2E3138");
    private static final int TEXT_PRIMARY = Color.parseColor("#F5F5F7");
    private static final int TEXT_SECONDARY = Color.parseColor("#989FA9");
    private static final int ACCENT_BLUE = Color.parseColor("#0A84FF");
    private static final int ACCENT_GREEN = Color.parseColor("#30D158");
    private static final int ACCENT_AMBER = Color.parseColor("#FF9F0A");

    private WatchRelayBridge bridge;
    private TextView watchStatusTv;
    private TextView cloudStatusTv;
    private TextView summaryTv;
    private TrendChartView trendChart;
    private EditText serverEt;
    private EditText codeEt;
    private Switch keepAliveSw;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        bridge = ((OpenGymApp) getApplication()).bridge;
        requestRuntimePermissions();
        setContentView(buildContent());
        if (bridge.keepAliveEnabled()) RelaySyncService.start(this);
        bridge.setUiListener(this::refreshUi);
        refreshUi();
    }

    @Override
    protected void onResume() {
        super.onResume();
        refreshUi();
    }

    @Override
    protected void onDestroy() {
        bridge.setUiListener(null);
        super.onDestroy();
    }

    private void requestRuntimePermissions() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            if (checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT) != PackageManager.PERMISSION_GRANTED) {
                requestPermissions(new String[]{Manifest.permission.BLUETOOTH_CONNECT}, 100);
            }
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
                requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, 101);
            }
        }
    }

    private View buildContent() {
        ScrollView scroll = new ScrollView(this);
        scroll.setBackgroundColor(BG_BLACK);
        scroll.setFillViewport(true);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(18), dp(24), dp(18), dp(28));
        scroll.addView(root);

        // Header
        LinearLayout head = new LinearLayout(this);
        head.setOrientation(LinearLayout.HORIZONTAL);
        head.setGravity(Gravity.CENTER_VERTICAL);
        TextView title = makeText("openGym 腕上桥", 24, TEXT_PRIMARY, true);
        head.addView(title, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

        TextView badge = makeText("SLZ · v0.2.0", 12, Color.parseColor("#64B5FF"), true);
        badge.setPadding(dp(10), dp(4), dp(10), dp(4));
        badge.setBackground(roundRect(Color.parseColor("#112236"), Color.parseColor("#255A99"), 10));
        head.addView(badge);
        root.addView(head);

        TextView sub = makeText("Redmi Watch 6 科学训练与生理准备度伴侣桥", 13, TEXT_SECONDARY, false);
        sub.setPadding(0, dp(4), 0, dp(16));
        root.addView(sub);

        // Status Card
        LinearLayout statusCard = makeCard();
        statusCard.addView(makeText("实时链路状态", 15, TEXT_PRIMARY, true));
        watchStatusTv = makeText("", 13, ACCENT_GREEN, false);
        watchStatusTv.setPadding(0, dp(8), 0, dp(2));
        statusCard.addView(watchStatusTv);
        cloudStatusTv = makeText("", 13, ACCENT_BLUE, false);
        cloudStatusTv.setPadding(0, dp(2), 0, dp(2));
        statusCard.addView(cloudStatusTv);
        summaryTv = makeText("", 12, TEXT_SECONDARY, false);
        summaryTv.setPadding(0, dp(6), 0, 0);
        statusCard.addView(summaryTv);
        root.addView(statusCard, cardParams());

        // 7-Day Sleep & RHR Trend Card
        LinearLayout chartCard = makeCard();
        LinearLayout chartHead = new LinearLayout(this);
        chartHead.setOrientation(LinearLayout.HORIZONTAL);
        chartHead.setGravity(Gravity.CENTER_VERTICAL);
        chartHead.addView(makeText("近 7 天睡眠 & RHR 趋势", 15, TEXT_PRIMARY, true),
                new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        chartHead.addView(makeText("柱:睡眠h  线:RHR", 11, TEXT_SECONDARY, false));
        chartCard.addView(chartHead);
        trendChart = new TrendChartView(this);
        LinearLayout.LayoutParams cp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(148));
        cp.topMargin = dp(8);
        chartCard.addView(trendChart, cp);
        root.addView(chartCard, cardParams());

        // Self-hosted server pairing card
        LinearLayout pairCard = makeCard();
        pairCard.addView(makeText("自建 openGym 服务器配对", 15, TEXT_PRIMARY, true));
        TextView pairTip = makeText("在 openGym 网页端「设置 → Watch」生成 12 位配对码后填入下方：", 12, TEXT_SECONDARY, false);
        pairTip.setPadding(0, dp(4), 0, dp(10));
        pairCard.addView(pairTip);

        serverEt = makeInput("https://your-opengym-server:port", InputType.TYPE_TEXT_VARIATION_URI);
        serverEt.setText(bridge.getServer());
        pairCard.addView(serverEt, inputParams());

        codeEt = makeInput("12 位配对码（例：ABCD-1234-EFGH）", InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_CHARACTERS);
        pairCard.addView(codeEt, inputParams());

        Button pairBtn = makeButton("一键配对并同步", ACCENT_BLUE, Color.WHITE);
        pairBtn.setOnClickListener(v -> {
            String srv = serverEt.getText().toString().trim();
            String code = codeEt.getText().toString().trim();
            bridge.pair(srv, code, () -> {
                refreshUi();
                toast(bridge.cloudStatus);
            });
        });
        pairCard.addView(pairBtn, btnParams());
        root.addView(pairCard, cardParams());

        // Watch actions card
        LinearLayout actCard = makeCard();
        actCard.addView(makeText("手表互联与诊断", 15, TEXT_PRIMARY, true));

        Button connectBtn = makeButton("连接并授权手表", ACCENT_GREEN, Color.BLACK);
        connectBtn.setOnClickListener(v -> bridge.connectWatch(true));
        actCard.addView(connectBtn, btnParams());

        Button syncBtn = makeButton("立即同步准备度与训练计划", Color.parseColor("#2A303C"), TEXT_PRIMARY);
        syncBtn.setOnClickListener(v -> bridge.syncReadinessToWatch());
        actCard.addView(syncBtn, btnParams());

        Button openBtn = makeButton("一键拉起手表端 openGym", Color.parseColor("#2A303C"), TEXT_PRIMARY);
        openBtn.setOnClickListener(v -> bridge.openWatchApp());
        actCard.addView(openBtn, btnParams());

        Button demoBtn = makeButton("推送 V0.2.0 演示数据（含趋势图）", Color.parseColor("#2B2314"), ACCENT_AMBER);
        demoBtn.setOnClickListener(v -> {
            bridge.pushDemoSnapshot();
            refreshUi();
            toast(bridge.watchStatus);
        });
        actCard.addView(demoBtn, btnParams());

        Button diagBtn = makeButton("查看蓝牙链路诊断日志", Color.parseColor("#182538"), Color.parseColor("#7FC2FF"));
        diagBtn.setOnClickListener(v -> showDiagnosticsDialog());
        actCard.addView(diagBtn, btnParams());

        LinearLayout swRow = new LinearLayout(this);
        swRow.setOrientation(LinearLayout.HORIZONTAL);
        swRow.setGravity(Gravity.CENTER_VERTICAL);
        swRow.setPadding(0, dp(12), 0, dp(2));
        TextView swLbl = makeText("后台保活与 15 分钟自动同步", 13, TEXT_PRIMARY, false);
        swRow.addView(swLbl, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        keepAliveSw = new Switch(this);
        keepAliveSw.setChecked(bridge.keepAliveEnabled());
        keepAliveSw.setOnCheckedChangeListener((buttonView, isChecked) -> bridge.setKeepAlive(isChecked));
        swRow.addView(keepAliveSw);
        actCard.addView(swRow);
        root.addView(actCard, cardParams());

        // Footer
        TextView footer = makeText("openGym-Watch6 v0.2.0 · Crafted by SLZ\n联系邮箱：3179382863@qq.com", 12, TEXT_SECONDARY, false);
        footer.setGravity(Gravity.CENTER);
        footer.setPadding(0, dp(16), 0, dp(8));
        root.addView(footer);

        return scroll;
    }

    private void showDiagnosticsDialog() {
        String text = bridge.getLogsText();
        new AlertDialog.Builder(this)
                .setTitle("蓝牙链路诊断日志")
                .setMessage(text)
                .setPositiveButton("复制日志", (d, w) -> {
                    ClipboardManager cm = (ClipboardManager) getSystemService(CLIPBOARD_SERVICE);
                    if (cm != null) {
                        cm.setPrimaryClip(ClipData.newPlainText("openGym-diag", text));
                        toast("已复制诊断日志");
                    }
                })
                .setNegativeButton("关闭", null)
                .show();
    }

    private void refreshUi() {
        watchStatusTv.setText("手表：" + bridge.watchStatus);
        watchStatusTv.setTextColor(bridge.isWatchConnected() ? ACCENT_GREEN : ACCENT_AMBER);
        cloudStatusTv.setText("云端：" + bridge.cloudStatus);
        cloudStatusTv.setTextColor(bridge.isPaired() ? ACCENT_BLUE : TEXT_SECONDARY);
        summaryTv.setText(bridge.latestSummary);
        if (trendChart != null && bridge.latestBio != null) {
            trendChart.setHistory(bridge.latestBio.optJSONArray("history7d"));
        }
    }

    private LinearLayout makeCard() {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(16), dp(14), dp(16), dp(16));
        card.setBackground(roundRect(BG_CARD, STROKE_CARD, 18));
        return card;
    }

    private LinearLayout.LayoutParams cardParams() {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = dp(14);
        return lp;
    }

    private EditText makeInput(String hint, int inputType) {
        EditText et = new EditText(this);
        et.setHint(hint);
        et.setHintTextColor(Color.parseColor("#6D7480"));
        et.setTextColor(TEXT_PRIMARY);
        et.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        et.setInputType(inputType);
        et.setSingleLine(true);
        et.setPadding(dp(12), dp(10), dp(12), dp(10));
        et.setBackground(roundRect(BG_INPUT, Color.parseColor("#3A3F4B"), 12));
        return et;
    }

    private LinearLayout.LayoutParams inputParams() {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = dp(10);
        return lp;
    }

    private Button makeButton(String label, int bg, int fg) {
        Button b = new Button(this);
        b.setText(label);
        b.setAllCaps(false);
        b.setTextColor(fg);
        b.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        b.setTypeface(Typeface.DEFAULT_BOLD);
        b.setBackground(roundRect(bg, Color.TRANSPARENT, 14));
        return b;
    }

    private LinearLayout.LayoutParams btnParams() {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(46));
        lp.topMargin = dp(8);
        return lp;
    }

    private TextView makeText(String text, float sp, int color, boolean bold) {
        TextView tv = new TextView(this);
        tv.setText(text);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp);
        tv.setTextColor(color);
        if (bold) tv.setTypeface(Typeface.DEFAULT_BOLD);
        return tv;
    }

    private GradientDrawable roundRect(int fill, int stroke, int radiusDp) {
        GradientDrawable gd = new GradientDrawable();
        gd.setColor(fill);
        gd.setCornerRadius(dp(radiusDp));
        if (stroke != Color.TRANSPARENT) gd.setStroke(dp(1), stroke);
        return gd;
    }

    private int dp(int v) {
        return Math.round(TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v, getResources().getDisplayMetrics()));
    }

    private void toast(String msg) {
        Toast.makeText(this, msg, Toast.LENGTH_SHORT).show();
    }
}
