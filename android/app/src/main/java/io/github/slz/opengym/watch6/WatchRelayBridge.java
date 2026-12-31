package io.github.slz.opengym.watch6;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import com.xiaomi.xms.wearable.Wearable;
import com.xiaomi.xms.wearable.auth.Permission;
import com.xiaomi.xms.wearable.message.MessageApi;
import com.xiaomi.xms.wearable.node.NodeApi;
import com.xiaomi.xms.wearable.service.OnServiceConnectionListener;
import org.json.JSONArray;
import org.json.JSONObject;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.ArrayDeque;
import java.util.Date;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Serialized Bluetooth relay between Redmi Watch 6 (Vela 4.0) and a self-hosted openGym server.
 * Handles permission checks, backoff reconnect, serialized sends, packet budgeting & diagnostics.
 */
public final class WatchRelayBridge {
    private static final String PREFS = "opengym_bridge";
    private static final String KEY_SERVER = "server_url";
    private static final String KEY_TOKEN = "watch_token";
    private static final String KEY_KEEPALIVE = "keep_alive";
    private static final int MAX_LOGS = 40;

    private final Context context;
    private final SharedPreferences prefs;
    private final Handler main = new Handler(Looper.getMainLooper());
    private final ExecutorService io = Executors.newSingleThreadExecutor();
    private final NodeApi nodes;
    private final MessageApi messages;
    private final ArrayDeque<JSONObject> sendQueue = new ArrayDeque<>();
    private final ArrayDeque<String> logs = new ArrayDeque<>();
    private final SimpleDateFormat timeFmt = new SimpleDateFormat("HH:mm:ss", Locale.US);

    private String nodeId;
    private boolean discovering;
    private boolean sending;
    private long connectGen;
    private long sendGen;
    private long nextConnectAt;
    private long reconnectDelayMs = 3000;
    private int consecutiveSendFailures;

    public String watchStatus = "未连接手表";
    public String cloudStatus = "未配对自建服务器";
    public String latestSummary = "暂无同步数据";
    public JSONObject latestBio;
    private Runnable uiListener;

    private final Runnable reconnectTask = () -> {
        if (keepAliveEnabled() && nodeId == null && !discovering) {
            connectWatch(false);
        }
    };

    public WatchRelayBridge(Context context) {
        this.context = context.getApplicationContext();
        this.prefs = this.context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        this.nodes = Wearable.getNodeApi(this.context);
        this.messages = Wearable.getMessageApi(this.context);
        updateCloudStatusLabel();
        log("Bridge v0.2.1 initialized");

        Wearable.getServiceApi(this.context).registerServiceConnectionListener(new OnServiceConnectionListener() {
            @Override
            public void onServiceConnected() {
                main.post(() -> {
                    log("XMS wear service connected");
                    nextConnectAt = 0;
                    if (keepAliveEnabled() || nodeId == null) connectWatch(false);
                });
            }

            @Override
            public void onServiceDisconnected() {
                main.post(() -> lostWatch("小米运动健康连接已断开"));
            }
        });
    }

    private void log(String msg) {
        String entry = "[" + timeFmt.format(new Date()) + "] " + msg;
        if (logs.size() >= MAX_LOGS) logs.removeFirst();
        logs.addLast(entry);
    }

    public String getLogsText() {
        if (logs.isEmpty()) return "暂无诊断日志";
        StringBuilder sb = new StringBuilder();
        for (String line : logs) {
            if (sb.length() > 0) sb.append('\n');
            sb.append(line);
        }
        return sb.toString();
    }

    public void setUiListener(Runnable listener) {
        if (uiListener != null) main.removeCallbacks(uiListener);
        uiListener = listener;
    }

    private void notifyUi() {
        if (uiListener == null) return;
        main.removeCallbacks(uiListener);
        main.post(uiListener);
    }

    public String getServer() { return prefs.getString(KEY_SERVER, ""); }
    public String getToken() { return prefs.getString(KEY_TOKEN, ""); }
    public boolean isPaired() { return !getServer().isEmpty() && !getToken().isEmpty(); }
    public boolean isWatchConnected() { return nodeId != null; }
    public boolean keepAliveEnabled() { return prefs.getBoolean(KEY_KEEPALIVE, true); }

    public void setKeepAlive(boolean enabled) {
        prefs.edit().putBoolean(KEY_KEEPALIVE, enabled).apply();
        log("keepAlive=" + enabled);
        if (enabled) {
            RelaySyncService.start(context);
            connectWatch(false);
        } else {
            main.removeCallbacks(reconnectTask);
            RelaySyncService.stop(context);
        }
        notifyUi();
    }

    public void saveServerAndToken(String server, String token) {
        prefs.edit()
                .putString(KEY_SERVER, OpenGymClient.cleanServer(server))
                .putString(KEY_TOKEN, token == null ? "" : token.trim())
                .apply();
        updateCloudStatusLabel();
        notifyUi();
    }

    private void updateCloudStatusLabel() {
        if (!isPaired()) {
            cloudStatus = "未配对（请输入地址与12位配对码）";
        } else {
            String tok = getToken();
            String tail = tok.length() >= 4 ? tok.substring(tok.length() - 4) : tok;
            cloudStatus = "已配对 · 令牌尾号 ****" + tail;
        }
    }

    public void pair(String rawServer, String code, Runnable onDone) {
        String server = OpenGymClient.cleanServer(rawServer);
        if (server.isEmpty()) {
            cloudStatus = "请填写自建 openGym 服务器地址";
            notifyUi();
            if (onDone != null) onDone.run();
            return;
        }
        cloudStatus = "正在验证配对码…";
        log("pairing with server...");
        notifyUi();
        io.execute(() -> {
            try {
                JSONObject res = OpenGymClient.redeem(server, code);
                String tok = res.optString("token", "");
                if (tok.isEmpty()) throw new RuntimeException("服务端未返回有效令牌");
                main.post(() -> {
                    saveServerAndToken(server, tok);
                    cloudStatus = "配对成功！正在拉取准备度…";
                    log("pairing succeeded");
                    notifyUi();
                    syncReadinessToWatch();
                    if (onDone != null) onDone.run();
                });
            } catch (Exception e) {
                main.post(() -> {
                    cloudStatus = "配对失败：" + e.getMessage();
                    log("pairing failed: " + e.getMessage());
                    notifyUi();
                    if (onDone != null) onDone.run();
                });
            }
        });
    }

    public void connectWatch(boolean requestPermission) {
        if (discovering || (!requestPermission && SystemClock.elapsedRealtime() < nextConnectAt)) return;
        if (nodeId != null && !requestPermission) {
            notifyUi();
            return;
        }
        discovering = true;
        final long gen = ++connectGen;
        nextConnectAt = SystemClock.elapsedRealtime() + 8000;
        watchStatus = "正在查找已配对的 Redmi Watch 6…";
        log("discovering watch, reqPerm=" + requestPermission);
        notifyUi();

        main.postDelayed(() -> {
            if (gen == connectGen && discovering) lostWatch("连接查询超时，请确认小米运动健康在线");
        }, 12000);

        nodes.getConnectedNodes()
                .addOnSuccessListener(found -> main.post(() -> {
                    if (gen != connectGen) return;
                    log("connected nodes=" + found.size());
                    if (found.isEmpty()) { lostWatch("未发现手表，请先在小米运动健康连接"); return; }
                    if (found.size() > 1) { lostWatch("发现多个设备，请只保留目标手表连接"); return; }
                    String selected = found.get(0).id;
                    if (requestPermission) {
                        Wearable.getAuthApi(context).requestPermission(selected, Permission.DEVICE_MANAGER)
                                .addOnSuccessListener(ok -> main.post(() -> verifyPermission(selected, gen)))
                                .addOnFailureListener(err -> main.post(() -> failConnect(gen, "授权失败：" + err.getMessage())));
                    } else {
                        verifyPermission(selected, gen);
                    }
                }))
                .addOnFailureListener(err -> main.post(() -> failConnect(gen, "查询手表失败：" + err.getMessage())));
    }

    private void verifyPermission(String selected, long gen) {
        if (gen != connectGen) return;
        Wearable.getAuthApi(context).checkPermission(selected, Permission.DEVICE_MANAGER)
                .addOnSuccessListener(granted -> main.post(() -> {
                    if (gen != connectGen) return;
                    if (!Boolean.TRUE.equals(granted)) {
                        lostWatch("请点击「连接并授权手表」授予互联权限");
                        return;
                    }
                    nodes.isWearAppInstalled(selected)
                            .addOnSuccessListener(installed -> main.post(() -> {
                                if (gen != connectGen) return;
                                if (!Boolean.TRUE.equals(installed)) {
                                    lostWatch("手表未安装 openGym 同签名 RPK");
                                    return;
                                }
                                if (selected.equals(nodeId)) {
                                    connected(selected, gen, true);
                                    return;
                                }
                                if (nodeId != null) messages.removeListener(nodeId);
                                nodeId = null;
                                messages.addListener(selected, (src, bytes) -> main.post(() -> receiveFromWatch(src, bytes)))
                                        .addOnSuccessListener(ignored -> main.post(() -> connected(selected, gen, false)))
                                        .addOnFailureListener(err -> main.post(() -> failConnect(gen, "监听注册失败：" + err.getMessage())));
                            }))
                            .addOnFailureListener(err -> main.post(() -> failConnect(gen, "检测手表应用失败：" + err.getMessage())));
                }))
                .addOnFailureListener(err -> main.post(() -> failConnect(gen, "权限检测失败：" + err.getMessage())));
    }

    private void connected(String selected, long gen, boolean reused) {
        if (gen != connectGen) return;
        main.removeCallbacks(reconnectTask);
        nodeId = selected;
        discovering = false;
        consecutiveSendFailures = 0;
        reconnectDelayMs = 3000;
        watchStatus = "已连接 Redmi Watch 6（互联就绪）";
        log(reused ? "watch link reused" : "watch link ready");
        notifyUi();
        if (isPaired()) syncReadinessToWatch();
    }

    public void openWatchApp() {
        if (nodeId == null) {
            watchStatus = "请先连接并授权手表";
            notifyUi();
            return;
        }
        log("launchWearApp requested");
        nodes.launchWearApp(nodeId, "/pages/index")
                .addOnSuccessListener(ignored -> main.post(() -> {
                    watchStatus = "已发送拉起手表端指令";
                    notifyUi();
                }))
                .addOnFailureListener(err -> main.post(() -> {
                    watchStatus = "拉起失败，请在手表手动打开：" + err.getMessage();
                    log("launchWearApp failed: " + err.getMessage());
                    notifyUi();
                }));
    }

    private void receiveFromWatch(String src, byte[] bytes) {
        if (nodeId == null || !nodeId.equals(src) || bytes == null || bytes.length > 8192) return;
        try {
            JSONObject msg = new JSONObject(new String(bytes, StandardCharsets.UTF_8));
            if (msg.optInt("v") != 1) return;
            String type = msg.optString("type", "");
            log("rx type=" + type + " bytes=" + bytes.length);
            if ("getReadiness".equals(type)) {
                syncReadinessToWatch();
            } else if ("sync".equals(type)) {
                handleWatchSync(msg.optJSONArray("events"));
            } else if ("wellness".equals(type)) {
                handleWatchWellness(msg);
            }
        } catch (Exception ignored) { /* Never crash on malformed packets */ }
    }

    public void syncReadinessToWatch() {
        if (!isPaired()) {
            cloudStatus = "请先填写服务器地址并完成 12 位配对码绑定";
            notifyUi();
            return;
        }
        final String server = getServer();
        final String token = getToken();
        cloudStatus = "正在同步准备度与训练计划…";
        log("fetching /api/watch/readiness");
        notifyUi();
        io.execute(() -> {
            try {
                JSONObject res = OpenGymClient.fetchReadiness(server, token);
                JSONObject bio = res.optJSONObject("biometrics");
                JSONObject watchBio = OpenGymClient.trimBiometricsForWatch(bio, OpenGymClient.DEFAULT_MAX_BYTES - 200);
                JSONObject fullSnap = OpenGymClient.parseSnapshotField(res, "fallbackSnapshot");
                JSONObject compact = fullSnap != null
                        ? OpenGymClient.compactSnapshot(fullSnap, OpenGymClient.DEFAULT_MAX_BYTES - 400)
                        : null;

                main.post(() -> {
                    updateSummary(bio);
                    cloudStatus = "云端同步成功";
                    log("cloud readiness ok, watchBio=" + OpenGymClient.utf8Length(watchBio) + "B");
                    notifyUi();
                    if (watchBio != null) {
                        JSONObject packet = new JSONObject();
                        try {
                            packet.put("v", 1).put("type", "readiness").put("biometrics", watchBio);
                            if (compact != null && OpenGymClient.utf8Length(packet) + OpenGymClient.utf8Length(compact) + 32 <= OpenGymClient.DEFAULT_MAX_BYTES) {
                                packet.put("fallbackSnapshot", compact);
                                enqueuePacket(packet);
                            } else {
                                enqueuePacket(packet);
                                if (compact != null) {
                                    JSONObject snapPacket = new JSONObject()
                                            .put("v", 1).put("type", "syncResult")
                                            .put("accepted", new JSONArray())
                                            .put("json", compact);
                                    enqueuePacket(snapPacket);
                                }
                            }
                        } catch (Exception ignored) {}
                    }
                });
            } catch (Exception e) {
                main.post(() -> {
                    cloudStatus = "同步失败：" + e.getMessage();
                    log("cloud readiness err: " + e.getMessage());
                    notifyUi();
                });
            }
        });
    }

    private void handleWatchSync(JSONArray events) {
        if (!isPaired()) return;
        final String server = getServer();
        final String token = getToken();
        io.execute(() -> {
            try {
                JSONObject res = OpenGymClient.syncOutbox(server, token, events);
                JSONArray accepted = res.optJSONArray("accepted");
                JSONObject snap = OpenGymClient.parseSnapshotField(res, "json");
                JSONObject compact = snap != null ? OpenGymClient.compactSnapshot(snap, OpenGymClient.DEFAULT_MAX_BYTES - 300) : null;
                JSONObject out = new JSONObject().put("v", 1).put("type", "syncResult")
                        .put("accepted", accepted == null ? new JSONArray() : accepted);
                if (compact != null) out.put("json", compact);
                main.post(() -> {
                    cloudStatus = "训练队列已回传云端";
                    log("outbox synced");
                    notifyUi();
                    enqueuePacket(out);
                });
            } catch (Exception e) {
                main.post(() -> {
                    cloudStatus = "队列回传失败：" + e.getMessage();
                    log("outbox err: " + e.getMessage());
                    notifyUi();
                });
            }
        });
    }

    private void handleWatchWellness(JSONObject payload) {
        if (!isPaired()) return;
        final String server = getServer();
        final String token = getToken();
        io.execute(() -> {
            try {
                JSONObject res = OpenGymClient.postWellness(server, token, payload);
                JSONObject bio = res.optJSONObject("biometrics");
                JSONObject watchBio = OpenGymClient.trimBiometricsForWatch(bio, OpenGymClient.DEFAULT_MAX_BYTES - 200);
                JSONObject out = new JSONObject().put("v", 1).put("type", "wellnessResult").put("ok", true);
                if (watchBio != null) out.put("biometrics", watchBio);
                main.post(() -> {
                    if (bio != null) updateSummary(bio);
                    cloudStatus = "状态自评与节律已写入云端";
                    log("wellness saved");
                    notifyUi();
                    enqueuePacket(out);
                });
            } catch (Exception e) {
                main.post(() -> {
                    cloudStatus = "状态写入失败：" + e.getMessage();
                    log("wellness err: " + e.getMessage());
                    notifyUi();
                });
            }
        });
    }

    /** Push rich V2 demo metrics (with factors, confNotes & 7d chart series) without needing a server. */
    public void pushDemoSnapshot() {
        try {
            JSONArray hist = new JSONArray()
                    .put(new JSONObject().put("d", "12-25").put("s", 5.8).put("r", 51).put("st", 28))
                    .put(new JSONObject().put("d", "12-26").put("s", 6.5).put("r", 54).put("st", 26))
                    .put(new JSONObject().put("d", "12-27").put("s", 7.1).put("r", 48).put("st", 21))
                    .put(new JSONObject().put("d", "12-28").put("s", 6.2).put("r", 49).put("st", 25))
                    .put(new JSONObject().put("d", "12-29").put("s", 7.4).put("r", 46).put("st", 19))
                    .put(new JSONObject().put("d", "12-30").put("s", 7.8).put("r", 45).put("st", 17))
                    .put(new JSONObject().put("d", "12-31").put("s", 7.5).put("r", 46).put("st", 18));

            JSONObject bio = new JSONObject()
                    .put("dataDate", "DEMO")
                    .put("weightKg", 70.0)
                    .put("waistCm", 78.5)
                    .put("history7d", hist)
                    .put("readiness", new JSONObject()
                            .put("score", 78).put("zone", "green").put("advice", "状态良好 · 可正常主项推进")
                            .put("grade", "A").put("confidence", "高置信·演示").put("confidencePct", 88)
                            .put("rhrNow", 46).put("rhrBase", 47.0).put("sleepAvgH", 7.4).put("acwr", 1.05)
                            .put("basis", new JSONArray().put("演示数据 · RHR 基线稳定").put("7天均睡 7.4h"))
                            .put("factors", new JSONArray()
                                    .put(new JSONObject().put("k", "RHR 基线").put("v", "46 vs 47.0").put("pct", 88).put("tone", "green"))
                                    .put(new JSONObject().put("k", "7天睡眠").put("v", "7.4h").put("pct", 94).put("tone", "green"))
                                    .put(new JSONObject().put("k", "负荷比 ACWR").put("v", "1.05").put("pct", 86).put("tone", "green"))
                                    .put(new JSONObject().put("k", "减载周期").put("v", "正常").put("pct", 92).put("tone", "green")))
                            .put("confNotes", new JSONArray().put("演示样本 28d 完备 (+32%)").put("7d 睡眠完备 (+30%)")))
                    .put("battery", new JSONObject()
                            .put("level", 76).put("charge", 82).put("drain", 6).put("label", "电量充沛")
                            .put("grade", "B+").put("confidence", "中高·演示").put("confidencePct", 78)
                            .put("basis", new JSONArray().put("充电 +82 / 消耗 -6"))
                            .put("factors", new JSONArray()
                                    .put(new JSONObject().put("k", "睡眠充电").put("v", "+82").put("pct", 82).put("tone", "green"))
                                    .put(new JSONObject().put("k", "压力消耗").put("v", "-6").put("pct", 86).put("tone", "green")))
                            .put("confNotes", new JSONArray().put("透明线性充放电演示模型")))
                    .put("fitnessAge", new JSONObject()
                            .put("age", 18).put("chronoAge", 20).put("delta", -2).put("vo2max", 56.2).put("waistMissing", false)
                            .put("grade", "B").put("confidence", "中·体能代理").put("confidencePct", 68)
                            .put("basis", new JSONArray().put("心肺体能估算 · 非血管年龄"))
                            .put("factors", new JSONArray()
                                    .put(new JSONObject().put("k", "估 VO₂max").put("v", "56.2").put("pct", 72).put("tone", "green"))
                                    .put(new JSONObject().put("k", "腰围输入").put("v", "78.5 cm").put("pct", 90).put("tone", "green")))
                            .put("confNotes", new JSONArray().put("已含演示腰围，非 PPG 血管年龄")))
                    .put("moodArousal", new JSONObject()
                            .put("arousalState", "平稳唤醒").put("arousalLevel", "low")
                            .put("emaMood", "平静").put("emaEnergy", 4)
                            .put("grade", "B·EMA").put("confidence", "需3秒自评").put("confidencePct", 82)
                            .put("note", "传感器仅测唤醒度，正负靠3秒自评")
                            .put("factors", new JSONArray()
                                    .put(new JSONObject().put("k", "生理唤醒度").put("v", "平稳").put("pct", 32).put("tone", "green"))
                                    .put(new JSONObject().put("k", "EMA 自评").put("v", "平静").put("pct", 95).put("tone", "green")))
                            .put("confNotes", new JSONArray().put("已完成演示 3 秒自评闭环")));

            updateSummary(bio);
            log("demo snapshot loaded (chart updated)");
            if (nodeId == null) {
                watchStatus = "已渲染手机趋势图（连手表后同步推送）";
                notifyUi();
                return;
            }
            JSONObject watchBio = OpenGymClient.trimBiometricsForWatch(bio, OpenGymClient.DEFAULT_MAX_BYTES - 200);
            enqueuePacket(new JSONObject().put("v", 1).put("type", "readiness").put("biometrics", watchBio));
            watchStatus = "已推送 V0.2.0 演示数据到手表";
            notifyUi();
        } catch (Exception ignored) {}
    }

    private void updateSummary(JSONObject bio) {
        if (bio == null) return;
        latestBio = bio;
        JSONObject r = bio.optJSONObject("readiness");
        JSONObject b = bio.optJSONObject("battery");
        String score = r != null && r.has("score") ? String.valueOf(r.opt("score")) : "--";
        String rConf = r != null && r.has("confidencePct") ? (r.opt("confidencePct") + "%") : "";
        String level = b != null && b.has("level") ? String.valueOf(b.opt("level")) : "--";
        latestSummary = "准备度 " + score + " 分（A·" + rConf + "） · 电池 " + level + "%（B+） · " + bio.optString("dataDate", "");
    }

    private void enqueuePacket(JSONObject packet) {
        if (nodeId == null) return;
        if (sendQueue.size() > 6) sendQueue.removeFirst();
        sendQueue.addLast(packet);
        drainQueue();
    }

    private void drainQueue() {
        if (nodeId == null || sending || sendQueue.isEmpty()) return;
        JSONObject packet = sendQueue.removeFirst();
        byte[] data = packet.toString().getBytes(StandardCharsets.UTF_8);
        if (data.length > 4096) {
            watchStatus = "数据包超限 (" + data.length + " B)，已跳过";
            log("tx DROPPED oversized=" + data.length + "B");
            notifyUi();
            drainQueue();
            return;
        }
        final long gen = ++sendGen;
        sending = true;
        log("tx type=" + packet.optString("type") + " bytes=" + data.length);
        main.postDelayed(() -> {
            if (sending && gen == sendGen) {
                sending = false;
                consecutiveSendFailures++;
                log("tx timeout #" + consecutiveSendFailures);
                if (consecutiveSendFailures >= 2) lostWatch("发送超时，正在自动重连…");
                else { sendQueue.addFirst(packet); drainQueue(); }
            }
        }, 10000);

        messages.sendMessage(nodeId, data)
                .addOnSuccessListener(ignored -> main.post(() -> {
                    if (gen != sendGen) return;
                    sending = false;
                    consecutiveSendFailures = 0;
                    log("tx ok");
                    main.postDelayed(this::drainQueue, 200);
                }))
                .addOnFailureListener(err -> main.post(() -> {
                    if (gen != sendGen) return;
                    sending = false;
                    consecutiveSendFailures++;
                    log("tx err #" + consecutiveSendFailures + ": " + err.getMessage());
                    if (consecutiveSendFailures >= 2) lostWatch("发送失败，自动重连中：" + err.getMessage());
                    else { sendQueue.addFirst(packet); main.postDelayed(this::drainQueue, 1200); }
                }));
    }

    private void failConnect(long gen, String msg) {
        if (gen == connectGen) lostWatch(msg);
    }

    private void lostWatch(String msg) {
        main.removeCallbacks(reconnectTask);
        String old = nodeId;
        nodeId = null;
        discovering = false;
        sending = false;
        consecutiveSendFailures = 0;
        connectGen++;
        sendGen++;
        nextConnectAt = SystemClock.elapsedRealtime() + 3000;
        watchStatus = msg;
        log("link lost: " + msg);
        notifyUi();
        if (old != null) messages.removeListener(old);
        if (keepAliveEnabled()) {
            long delay = reconnectDelayMs;
            reconnectDelayMs = Math.min(12000, reconnectDelayMs * 2);
            main.postDelayed(reconnectTask, delay);
        }
    }
}
