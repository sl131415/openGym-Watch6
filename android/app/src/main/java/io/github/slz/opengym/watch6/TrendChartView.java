package io.github.slz.opengym.watch6;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.DashPathEffect;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.util.TypedValue;
import android.view.View;
import org.json.JSONArray;
import org.json.JSONObject;
import java.util.ArrayList;
import java.util.List;

/**
 * Pure-native dual-track 7-day trend chart (sleep bars + resting HR polyline).
 * Zero external charting libraries.
 */
public final class TrendChartView extends View {
    private static final class Point {
        final String label;
        final float sleepH;
        final float rhr;
        Point(String label, float sleepH, float rhr) {
            this.label = label;
            this.sleepH = sleepH;
            this.rhr = rhr;
        }
    }

    private final List<Point> points = new ArrayList<>();
    private final Paint barPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint linePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint dotPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint refPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint textPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF barRect = new RectF();
    private final Path linePath = new Path();

    public TrendChartView(Context context) {
        super(context);
        linePaint.setStyle(Paint.Style.STROKE);
        linePaint.setStrokeWidth(dp(2.5f));
        linePaint.setStrokeCap(Paint.Cap.ROUND);
        linePaint.setStrokeJoin(Paint.Join.ROUND);
        linePaint.setColor(Color.parseColor("#0A84FF"));

        refPaint.setStyle(Paint.Style.STROKE);
        refPaint.setStrokeWidth(dp(1f));
        refPaint.setColor(Color.parseColor("#3B4556"));
        refPaint.setPathEffect(new DashPathEffect(new float[]{dp(5), dp(4)}, 0));

        textPaint.setTextSize(sp(10.5f));
        textPaint.setColor(Color.parseColor("#98A0AD"));
        textPaint.setTextAlign(Paint.Align.CENTER);
    }

    public void setHistory(JSONArray history7d) {
        points.clear();
        if (history7d != null) {
            for (int i = 0; i < history7d.length(); i++) {
                JSONObject row = history7d.optJSONObject(i);
                if (row == null) continue;
                String d = row.optString("d", "");
                float s = row.isNull("s") ? -1f : (float) row.optDouble("s", -1);
                float r = row.isNull("r") ? -1f : (float) row.optDouble("r", -1);
                points.add(new Point(d, s, r));
            }
        }
        invalidate();
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        int h = Math.round(dp(148));
        setMeasuredDimension(MeasureSpec.getSize(widthMeasureSpec), h);
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        float w = getWidth();
        float h = getHeight();
        if (points.isEmpty()) {
            textPaint.setTextAlign(Paint.Align.CENTER);
            textPaint.setTextSize(sp(12.5f));
            textPaint.setColor(Color.parseColor("#6D7480"));
            canvas.drawText("同步云端或推送演示数据后显示 7 天趋势", w / 2f, h / 2f, textPaint);
            return;
        }

        float padL = dp(12), padR = dp(12), padT = dp(24), padB = dp(24);
        float chartW = w - padL - padR;
        float chartH = h - padT - padB;
        float step = chartW / Math.max(1, points.size());
        float barW = Math.min(dp(24), step * 0.56f);

        // 7h reference dashed line (0..9h scale)
        float maxSleep = 9.0f;
        float y7 = padT + chartH * (1f - 7.0f / maxSleep);
        canvas.drawLine(padL, y7, w - padR, y7, refPaint);
        textPaint.setTextSize(sp(9.5f));
        textPaint.setTextAlign(Paint.Align.LEFT);
        textPaint.setColor(Color.parseColor("#6E788A"));
        canvas.drawText("7h", padL, y7 - dp(3), textPaint);

        // Compute RHR range
        float rMin = 999f, rMax = 0f;
        for (Point p : points) {
            if (p.rhr > 0) {
                rMin = Math.min(rMin, p.rhr);
                rMax = Math.max(rMax, p.rhr);
            }
        }
        if (rMin > rMax) { rMin = 42f; rMax = 62f; }
        else { rMin -= 3f; rMax += 3f; }
        float rSpan = Math.max(6f, rMax - rMin);

        // 1. Sleep bars
        textPaint.setTextAlign(Paint.Align.CENTER);
        for (int i = 0; i < points.size(); i++) {
            Point p = points.get(i);
            float cx = padL + step * (i + 0.5f);
            if (p.sleepH > 0) {
                float frac = Math.min(1f, p.sleepH / maxSleep);
                float top = padT + chartH * (1f - frac);
                barRect.set(cx - barW / 2f, top, cx + barW / 2f, padT + chartH);
                int col = p.sleepH >= 7.0f ? Color.parseColor("#4430D158")
                        : p.sleepH >= 5.5f ? Color.parseColor("#55FF9F0A")
                        : Color.parseColor("#66FF453A");
                barPaint.setColor(col);
                canvas.drawRoundRect(barRect, dp(5), dp(5), barPaint);

                textPaint.setColor(Color.parseColor("#C7CED8"));
                textPaint.setTextSize(sp(9.5f));
                canvas.drawText(String.format("%.1f", p.sleepH), cx, padT + chartH - dp(4), textPaint);
            }
            textPaint.setColor(Color.parseColor("#8E99A8"));
            textPaint.setTextSize(sp(10f));
            canvas.drawText(p.label, cx, h - dp(6), textPaint);
        }

        // 2. Resting HR polyline overlay
        linePath.reset();
        boolean started = false;
        for (int i = 0; i < points.size(); i++) {
            Point p = points.get(i);
            if (p.rhr <= 0) continue;
            float cx = padL + step * (i + 0.5f);
            float frac = (p.rhr - rMin) / rSpan;
            float cy = padT + chartH * (1f - Math.max(0.08f, Math.min(0.95f, frac)));
            if (!started) { linePath.moveTo(cx, cy); started = true; }
            else linePath.lineTo(cx, cy);
        }
        if (started) {
            canvas.drawPath(linePath, linePaint);
            for (int i = 0; i < points.size(); i++) {
                Point p = points.get(i);
                if (p.rhr <= 0) continue;
                float cx = padL + step * (i + 0.5f);
                float frac = (p.rhr - rMin) / rSpan;
                float cy = padT + chartH * (1f - Math.max(0.08f, Math.min(0.95f, frac)));
                dotPaint.setColor(Color.parseColor("#0A84FF"));
                canvas.drawCircle(cx, cy, dp(3.5f), dotPaint);
                dotPaint.setColor(Color.parseColor("#FFFFFF"));
                canvas.drawCircle(cx, cy, dp(1.5f), dotPaint);
                textPaint.setColor(Color.parseColor("#7FC2FF"));
                textPaint.setTextSize(sp(9.5f));
                canvas.drawText(String.valueOf(Math.round(p.rhr)), cx, cy - dp(6), textPaint);
            }
        }
    }

    private float dp(float v) {
        return TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v, getResources().getDisplayMetrics());
    }

    private float sp(float v) {
        return TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, v, getResources().getDisplayMetrics());
    }
}
