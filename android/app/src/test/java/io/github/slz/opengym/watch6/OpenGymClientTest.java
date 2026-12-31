package io.github.slz.opengym.watch6;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Test;
import static org.junit.Assert.*;

public class OpenGymClientTest {

    @Test
    public void cleanServerNormalizesUrls() {
        assertEquals("", OpenGymClient.cleanServer(null));
        assertEquals("", OpenGymClient.cleanServer("   "));
        assertEquals("http://example.com:8080", OpenGymClient.cleanServer("example.com:8080///"));
        assertEquals("https://gym.example.org", OpenGymClient.cleanServer("  https://gym.example.org/ "));
    }

    @Test
    public void compactSnapshotShrinksOversizedServerPayloadUnderBudget() throws Exception {
        JSONArray others = new JSONArray();
        for (int r = 0; r < 6; r++) {
            JSONArray entries = new JSONArray();
            for (int e = 0; e < 10; e++) {
                JSONArray sets = new JSONArray();
                for (int s = 0; s < 6; s++) {
                    sets.put(new JSONObject().put("w", 60 + s).put("r", 10).put("done", false).put("note", "extra-padding-text-for-ble-budget"));
                }
                entries.put(new JSONObject().put("id", "ex_" + r + "_" + e).put("name", "力量复合动作名称_" + e).put("mode", "reps").put("restSec", 90).put("sets", sets));
            }
            others.put(new JSONObject().put("routineIds", new JSONArray().put("r" + r)).put("name", "训练日_" + r).put("entries", entries));
        }
        JSONObject full = new JSONObject()
                .put("v", 1)
                .put("unit", "kg")
                .put("restSec", 90)
                .put("ready", new JSONObject().put("today", others.getJSONObject(0)).put("others", others));

        assertTrue("Expected raw fixture > 12KB", OpenGymClient.utf8Length(full) > 12000);
        JSONObject compact = OpenGymClient.compactSnapshot(full, 3500);
        int size = OpenGymClient.utf8Length(compact);
        assertTrue("Expected compact <= 3500B, got " + size, size <= 3500);
        assertEquals(1, compact.getInt("v"));
        assertEquals("kg", compact.getString("unit"));
        assertNotNull(compact.getJSONObject("ready").getJSONObject("today"));
        assertTrue(compact.getJSONObject("ready").getJSONObject("today").getJSONArray("entries").length() >= 1);
    }

    @Test
    public void compactSnapshotPreservesUnilateralSides() throws Exception {
        JSONObject sides = new JSONObject()
                .put("L", new JSONObject().put("w", 20).put("r", 10).put("done", false))
                .put("R", new JSONObject().put("w", 20).put("r", 10).put("done", false));
        JSONObject ex = new JSONObject()
                .put("id", "row")
                .put("name", "单臂划船")
                .put("mode", "reps")
                .put("perSide", true)
                .put("restSec", 90)
                .put("sets", new JSONArray().put(new JSONObject().put("w", 20).put("r", 10).put("done", false).put("sides", sides)));
        JSONObject full = new JSONObject()
                .put("v", 1).put("unit", "kg").put("restSec", 90)
                .put("ready", new JSONObject().put("today", new JSONObject().put("name", "拉日").put("entries", new JSONArray().put(ex))));
        JSONObject compact = OpenGymClient.compactSnapshot(full, 3500);
        JSONObject outEx = compact.getJSONObject("ready").getJSONObject("today").getJSONArray("entries").getJSONObject(0);
        assertTrue(outEx.getBoolean("perSide"));
        assertTrue(outEx.getJSONArray("sets").getJSONObject(0).has("sides"));
    }

    @Test
    public void compactSnapshotHandlesNullAndEmptySafely() {
        assertEquals(0, OpenGymClient.compactSnapshot(null, 3500).length());
        JSONObject empty = OpenGymClient.compactSnapshot(new JSONObject(), 3500);
        assertEquals(1, empty.optInt("v"));
        assertEquals("kg", empty.optString("unit"));
    }

    @Test
    public void redeemValidatesInputsBeforeNetwork() {
        try {
            OpenGymClient.redeem("", "ABCD1234EFGH");
            fail("Expected IllegalArgumentException for blank server");
        } catch (Exception e) {
            assertTrue(e instanceof IllegalArgumentException);
        }
        try {
            OpenGymClient.redeem("https://example.com", "12");
            fail("Expected IllegalArgumentException for short code");
        } catch (Exception e) {
            assertTrue(e instanceof IllegalArgumentException);
        }
    }

    @Test
    public void fetchReadinessRequiresPairToken() {
        try {
            OpenGymClient.fetchReadiness("https://example.com", "");
            fail("Expected IllegalArgumentException for missing token");
        } catch (Exception e) {
            assertTrue(e instanceof IllegalArgumentException);
        }
    }

    @Test
    public void syncOutboxRequiresPairToken() {
        try {
            OpenGymClient.syncOutbox("https://example.com", null, new JSONArray());
            fail("Expected IllegalArgumentException for missing token");
        } catch (Exception e) {
            assertTrue(e instanceof IllegalArgumentException);
        }
    }

    @Test
    public void postWellnessRequiresPairToken() {
        try {
            OpenGymClient.postWellness("", "tok", new JSONObject());
            fail("Expected IllegalArgumentException for blank server");
        } catch (Exception e) {
            assertTrue(e instanceof IllegalArgumentException);
        }
    }

    @Test
    public void trimBiometricsStripsChartSeriesAndKeepsFactors() throws Exception {
        JSONObject bio = new JSONObject()
                .put("dataDate", "2026-12-30")
                .put("history7d", new JSONArray().put(new JSONObject().put("d", "12-30").put("s", 6.0).put("r", 48)))
                .put("flags", new JSONArray().put(new JSONObject().put("id", "R-DELOAD-CAP")))
                .put("readiness", new JSONObject()
                        .put("score", 44)
                        .put("factors", new JSONArray().put(new JSONObject().put("k", "RHR").put("v", "48").put("pct", 76).put("tone", "green")))
                        .put("confNotes", new JSONArray().put("RHR 28d 样本 28 天 (+32%)")));
        JSONObject trimmed = OpenGymClient.trimBiometricsForWatch(bio, 3000);
        assertFalse(trimmed.has("history7d"));
        assertFalse(trimmed.has("flags"));
        assertTrue(trimmed.getJSONObject("readiness").has("factors"));
        // Original bio must remain untouched for mobile TrendChartView
        assertTrue(bio.has("history7d"));
    }

    @Test
    public void trimBiometricsTrimsProseWhenExceedingTinyBudget() throws Exception {
        JSONArray notes = new JSONArray();
        for (int i = 0; i < 20; i++) notes.put("非常长的置信度解释说明文字用于触发蓝牙单包体积裁剪机制_" + i);
        JSONObject bio = new JSONObject()
                .put("readiness", new JSONObject()
                        .put("score", 50)
                        .put("basis", notes)
                        .put("confNotes", notes));
        JSONObject trimmed = OpenGymClient.trimBiometricsForWatch(bio, 300);
        assertFalse(trimmed.getJSONObject("readiness").has("confNotes"));
        assertFalse(trimmed.getJSONObject("readiness").has("basis"));
        assertEquals(50, trimmed.getJSONObject("readiness").getInt("score"));
    }

    @Test
    public void trimBiometricsHandlesNullSafely() {
        assertNull(OpenGymClient.trimBiometricsForWatch(null, 3000));
    }

    @Test
    public void parseSnapshotFieldSupportsStringAndObjectPayloads() throws Exception {
        JSONObject inner = new JSONObject().put("v", 1).put("unit", "kg").put("ready", new JSONObject().put("today", new JSONObject().put("name", "拉日").put("entries", new JSONArray())));
        JSONObject asString = new JSONObject().put("fallbackSnapshot", inner.toString());
        JSONObject parsed1 = OpenGymClient.parseSnapshotField(asString, "fallbackSnapshot");
        assertNotNull(parsed1);
        assertEquals("拉日", parsed1.getJSONObject("ready").getJSONObject("today").getString("name"));
        assertTrue(OpenGymClient.utf8Length(OpenGymClient.compactSnapshot(parsed1, 3500)) <= 3500);

        JSONObject asObject = new JSONObject().put("json", inner);
        JSONObject parsed2 = OpenGymClient.parseSnapshotField(asObject, "json");
        assertNotNull(parsed2);
        assertEquals(1, parsed2.getInt("v"));
    }

    @Test
    public void parseSnapshotFieldIgnoresNullAndInvalidJson() throws Exception {
        JSONObject parent = new JSONObject().put("a", JSONObject.NULL).put("b", "").put("c", "{not-json");
        assertNull(OpenGymClient.parseSnapshotField(parent, "a"));
        assertNull(OpenGymClient.parseSnapshotField(parent, "b"));
        assertNull(OpenGymClient.parseSnapshotField(parent, "c"));
        assertNull(OpenGymClient.parseSnapshotField(null, "a"));
    }
}
