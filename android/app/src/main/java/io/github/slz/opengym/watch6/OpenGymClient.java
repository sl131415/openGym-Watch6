package io.github.slz.opengym.watch6;

import org.json.JSONArray;
import org.json.JSONObject;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;

/**
 * Minimal zero-dependency HTTP client for self-hosted openGym servers.
 * Also provides compactSnapshot() so large server payloads fit safely inside
 * Xiaomi Wear Interconnect's Bluetooth single-packet budget (~4096 bytes).
 */
public final class OpenGymClient {
    public static final int DEFAULT_MAX_BYTES = 3500;
    private static final int CONNECT_TIMEOUT_MS = 8000;
    private static final int READ_TIMEOUT_MS = 12000;

    private OpenGymClient() {}

    /** Normalize user-entered server URL; returns empty string if invalid/blank. */
    public static String cleanServer(String raw) {
        if (raw == null) return "";
        String s = raw.trim();
        if (s.isEmpty()) return "";
        while (s.endsWith("/")) s = s.substring(0, s.length() - 1);
        if (!s.startsWith("http://") && !s.startsWith("https://")) {
            s = "http://" + s;
        }
        return s;
    }

    /** Trim a full openGym server snapshot so the UTF-8 JSON stays within maxBytes. */
    public static JSONObject compactSnapshot(JSONObject full, int maxBytes) {
        JSONObject out = new JSONObject();
        if (full == null) return out;
        try {
            out.put("v", full.optInt("v", 1));
            out.put("unit", full.optString("unit", "kg"));
            out.put("restSec", full.optInt("restSec", 90));
            JSONObject readyIn = full.optJSONObject("ready");
            JSONObject readyOut = new JSONObject();
            if (readyIn != null) {
                JSONObject today = readyIn.optJSONObject("today");
                if (today != null) readyOut.put("today", compactRoutine(today, 6));
                JSONArray othersIn = readyIn.optJSONArray("others");
                JSONArray othersOut = new JSONArray();
                if (othersIn != null) {
                    int limit = Math.min(othersIn.length(), 4);
                    for (int i = 0; i < limit; i++) {
                        JSONObject r = othersIn.optJSONObject(i);
                        if (r != null) othersOut.put(compactRoutine(r, 4));
                    }
                }
                readyOut.put("others", othersOut);
            }
            out.put("ready", readyOut);

            // Shrink others list progressively until UTF-8 size fits budget.
            JSONArray others = readyOut.optJSONArray("others");
            while (others != null && others.length() > 0 && utf8Length(out) > maxBytes) {
                others.remove(others.length() - 1);
            }
            // If still over budget, trim trailing sets on today's exercises.
            if (utf8Length(out) > maxBytes && readyOut.optJSONObject("today") != null) {
                JSONObject today = readyOut.getJSONObject("today");
                JSONArray entries = today.optJSONArray("entries");
                while (entries != null && entries.length() > 1 && utf8Length(out) > maxBytes) {
                    entries.remove(entries.length() - 1);
                }
            }
        } catch (Exception ignored) { /* Return best-effort object */ }
        return out;
    }

    private static JSONObject compactRoutine(JSONObject r, int maxEntries) {
        JSONObject out = new JSONObject();
        try {
            if (r.has("routineIds")) out.put("routineIds", r.optJSONArray("routineIds"));
            out.put("name", r.optString("name", "训练计划"));
            JSONArray entriesOut = new JSONArray();
            JSONArray entriesIn = r.optJSONArray("entries");
            if (entriesIn != null) {
                int count = Math.min(entriesIn.length(), maxEntries);
                for (int i = 0; i < count; i++) {
                    JSONObject e = entriesIn.optJSONObject(i);
                    if (e == null) continue;
                    JSONObject ce = new JSONObject();
                    ce.put("id", e.optString("id", "ex" + i));
                    ce.put("name", e.optString("name", "动作"));
                    ce.put("mode", e.optString("mode", "reps"));
                    ce.put("restSec", e.optInt("restSec", 90));
                    if (e.optBoolean("perSide", false)) ce.put("perSide", true);
                    if (e.optBoolean("bodyweight", false)) ce.put("bodyweight", true);
                    JSONArray setsOut = new JSONArray();
                    JSONArray setsIn = e.optJSONArray("sets");
                    if (setsIn != null) {
                        int sCount = Math.min(setsIn.length(), 6);
                        for (int j = 0; j < sCount; j++) {
                            JSONObject s = setsIn.optJSONObject(j);
                            if (s == null) continue;
                            JSONObject cs = new JSONObject();
                            if (s.has("w")) cs.put("w", s.optDouble("w", 0));
                            if (s.has("r")) cs.put("r", s.optInt("r", 10));
                            if (s.has("sec")) cs.put("sec", s.optInt("sec", 60));
                            cs.put("done", s.optBoolean("done", false));
                            if (s.has("sides")) cs.put("sides", s.optJSONObject("sides"));
                            setsOut.put(cs);
                        }
                    }
                    ce.put("sets", setsOut);
                    entriesOut.put(ce);
                }
            }
            out.put("entries", entriesOut);
        } catch (Exception ignored) {}
        return out;
    }

    public static int utf8Length(JSONObject obj) {
        if (obj == null) return 0;
        return obj.toString().getBytes(StandardCharsets.UTF_8).length;
    }

    /**
     * Produce a watch-safe clone of biometrics by removing mobile-only chart series
     * (`history7d`) and progressively trimming long prose fields if needed to stay within maxBytes.
     */
    public static JSONObject trimBiometricsForWatch(JSONObject bio, int maxBytes) {
        if (bio == null) return null;
        try {
            JSONObject copy = new JSONObject(bio.toString());
            copy.remove("history7d");
            copy.remove("flags");
            copy.remove("latestForm");
            if (utf8Length(copy) <= maxBytes) return copy;

            String[] sections = {"readiness", "battery", "fitnessAge", "moodArousal"};
            for (String key : sections) {
                JSONObject sec = copy.optJSONObject(key);
                if (sec != null) sec.remove("confNotes");
                if (utf8Length(copy) <= maxBytes) return copy;
            }
            for (String key : sections) {
                JSONObject sec = copy.optJSONObject(key);
                if (sec != null) sec.remove("basis");
                if (utf8Length(copy) <= maxBytes) return copy;
            }
            return copy;
        } catch (Exception e) {
            return bio;
        }
    }

    /** Parse a snapshot field that may arrive as either a JSONObject or a serialized JSON string. */
    public static JSONObject parseSnapshotField(JSONObject parent, String key) {
        if (parent == null || key == null || parent.isNull(key)) return null;
        Object raw = parent.opt(key);
        if (raw instanceof JSONObject) return (JSONObject) raw;
        if (raw instanceof String) {
            String s = ((String) raw).trim();
            if (s.isEmpty()) return null;
            try { return new JSONObject(s); } catch (Exception ignored) { return null; }
        }
        return null;
    }

    /** Redeem a 12-character watch pairing code for a persistent watch token. */
    public static JSONObject redeem(String server, String code) throws Exception {
        String base = cleanServer(server);
        if (base.isEmpty()) throw new IllegalArgumentException("请先填写自建 openGym 服务器地址");
        String cleaned = code == null ? "" : code.replaceAll("[^A-Za-z0-9]", "").toUpperCase();
        if (cleaned.length() < 6) throw new IllegalArgumentException("请输入有效的配对码");
        JSONObject body = new JSONObject().put("code", cleaned).put("name", "Redmi Watch 6");
        return requestJson("POST", base + "/api/watch/redeem", null, body);
    }

    /** Fetch biometrics readiness bundle and optional fallback snapshot. */
    public static JSONObject fetchReadiness(String server, String token) throws Exception {
        String base = cleanServer(server);
        if (base.isEmpty() || token == null || token.isEmpty()) {
            throw new IllegalArgumentException("请先完成云端服务器配对");
        }
        return requestJson("GET", base + "/api/watch/readiness", token, null);
    }

    /** Sync queued workout outbox events to the openGym server. */
    public static JSONObject syncOutbox(String server, String token, JSONArray events) throws Exception {
        String base = cleanServer(server);
        if (base.isEmpty() || token == null || token.isEmpty()) {
            throw new IllegalArgumentException("请先完成云端服务器配对");
        }
        JSONObject body = new JSONObject().put("events", events == null ? new JSONArray() : events);
        return requestJson("POST", base + "/api/watch/box", token, body);
    }

    /** Submit quick EMA mood/energy, weight, waist, or rhythm check-in. */
    public static JSONObject postWellness(String server, String token, JSONObject payload) throws Exception {
        String base = cleanServer(server);
        if (base.isEmpty() || token == null || token.isEmpty()) {
            throw new IllegalArgumentException("请先完成云端服务器配对");
        }
        return requestJson("POST", base + "/api/watch/wellness", token, payload == null ? new JSONObject() : payload);
    }

    private static JSONObject requestJson(String method, String urlStr, String token, JSONObject body) throws Exception {
        HttpURLConnection conn = (HttpURLConnection) new URL(urlStr).openConnection();
        try {
            conn.setRequestMethod(method);
            conn.setConnectTimeout(CONNECT_TIMEOUT_MS);
            conn.setReadTimeout(READ_TIMEOUT_MS);
            conn.setRequestProperty("Accept", "application/json");
            if (token != null && !token.isEmpty()) {
                conn.setRequestProperty("Authorization", "Bearer " + token);
            }
            if (body != null) {
                conn.setDoOutput(true);
                conn.setRequestProperty("Content-Type", "application/json; charset=UTF-8");
                byte[] bytes = body.toString().getBytes(StandardCharsets.UTF_8);
                try (OutputStream os = conn.getOutputStream()) {
                    os.write(bytes);
                }
            }
            int code = conn.getResponseCode();
            InputStream is = code >= 200 && code < 300 ? conn.getInputStream() : conn.getErrorStream();
            String respText = readAll(is);
            if (code < 200 || code >= 300) {
                String detail = respText;
                try {
                    JSONObject err = new JSONObject(respText);
                    detail = err.optString("error", respText);
                } catch (Exception ignored) {}
                throw new RuntimeException("HTTP " + code + ": " + detail);
            }
            return respText.isEmpty() ? new JSONObject() : new JSONObject(respText);
        } finally {
            conn.disconnect();
        }
    }

    private static String readAll(InputStream is) throws Exception {
        if (is == null) return "";
        try (InputStream in = is; ByteArrayOutputStream bos = new ByteArrayOutputStream()) {
            byte[] buf = new byte[4096];
            int n;
            while ((n = in.read(buf)) != -1) bos.write(buf, 0, n);
            return bos.toString(StandardCharsets.UTF_8.name());
        }
    }
}
