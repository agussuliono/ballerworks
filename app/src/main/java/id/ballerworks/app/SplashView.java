package id.ballerworks.app;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;
import android.view.View;
import android.view.animation.LinearInterpolator;

/* Port Java persis BallerWorksPrismPulseView_v2.kt kiriman Mas (2026-12-09). */
public class SplashView extends View {
    private final int bg = Color.rgb(11, 22, 40);
    private final Paint tilePaint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.DITHER_FLAG);
    private final Paint rimPaint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.DITHER_FLAG);
    private final Paint glowPaint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.DITHER_FLAG);
    private final Paint bPaint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.DITHER_FLAG);
    private final Paint ribbonPaint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.DITHER_FLAG);
    private final Paint sheenPaint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.DITHER_FLAG);
    private final RectF tileRect = new RectF();
    private final Path bPath = new Path();
    private final Path ribbonPath = new Path();
    private float p = 0f;
    private boolean didStart = false;

    public SplashView(Context ctx) {
        super(ctx);
        setBackgroundColor(bg);
        setClickable(false); setFocusable(false);
        bPaint.setStyle(Paint.Style.STROKE);
        bPaint.setStrokeCap(Paint.Cap.ROUND);
        bPaint.setStrokeJoin(Paint.Join.ROUND);
        sheenPaint.setStyle(Paint.Style.STROKE);
        sheenPaint.setStrokeCap(Paint.Cap.ROUND);
    }

    public void start(Runnable done) {
        if (didStart) return;
        didStart = true;
        ValueAnimator a = ValueAnimator.ofFloat(0f, 1f);
        a.setDuration(1650);
        a.setInterpolator(new LinearInterpolator());
        a.addUpdateListener(v -> { p = (Float) v.getAnimatedValue(); invalidate(); });
        a.addListener(new android.animation.AnimatorListenerAdapter() {
            @Override public void onAnimationEnd(android.animation.Animator animation) {
                animate().alpha(0f).setDuration(220).withEndAction(() -> {
                    setVisibility(GONE);
                    if (getParent() instanceof android.view.ViewGroup)
                        ((android.view.ViewGroup) getParent()).removeView(SplashView.this);
                    if (done != null) done.run();
                }).start();
            }
        });
        a.start();
    }

    private static float clamp01(float x) { return Math.max(0f, Math.min(1f, x)); }
    private static float easeOutCubic(float x) { float u = 1f - x; return 1f - u * u * u; }
    private static float easeInOutCubic(float x) {
        if (x < 0.5f) return 4f * x * x * x;
        float u = -2f * x + 2f; return 1f - u * u * u / 2f;
    }
    private static float lerp(float a, float b, float x) { return a + (b - a) * x; }
    private static int alpha(int color, int a) {
        return (color & 0x00FFFFFF) | (Math.max(0, Math.min(255, a)) << 24);
    }

    @Override protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        canvas.drawColor(bg);
        float side = Math.min(getWidth(), getHeight());
        if (side <= 0f) return;
        float d = side * 0.68f;
        float l = (getWidth() - d) * 0.5f;
        float t = (getHeight() - d) * 0.465f;
        float cx = l + d * 0.5f, cy = t + d * 0.5f;
        float fade = easeOutCubic(clamp01(p / 0.20f));
        float scale;
        if (p < 0.32f) scale = lerp(0.94f, 1.025f, easeOutCubic(p / 0.32f));
        else if (p < 0.55f) scale = lerp(1.025f, 1f, easeInOutCubic((p - 0.32f) / 0.23f));
        else scale = 1f;

        canvas.save();
        canvas.translate(cx, cy); canvas.scale(scale, scale); canvas.translate(-cx, -cy);

        glowPaint.setShader(new RadialGradient(cx, cy, d * 0.74f,
                new int[]{alpha(Color.rgb(0,132,255), (int)(42 * fade)),
                          alpha(Color.rgb(0,90,180), (int)(18 * fade)), Color.TRANSPARENT},
                new float[]{0.48f, 0.76f, 1f}, Shader.TileMode.CLAMP));
        canvas.drawCircle(cx, cy, d * 0.74f, glowPaint);
        glowPaint.setShader(null);

        tileRect.set(l, t, l + d, t + d);
        float corner = d * 0.205f;
        tilePaint.setShader(new LinearGradient(l, t, l + d * 0.82f, t + d,
                new int[]{Color.rgb(7,47,88), Color.rgb(4,29,61), Color.rgb(3,19,45)},
                new float[]{0f, 0.50f, 1f}, Shader.TileMode.CLAMP));
        canvas.drawRoundRect(tileRect, corner, corner, tilePaint);
        tilePaint.setShader(null);

        int rimA = (int) (95 + 65 * easeInOutCubic(clamp01(p / 0.48f)));
        rimPaint.setStyle(Paint.Style.STROKE);
        rimPaint.setStrokeWidth(d * 0.0045f);
        rimPaint.setColor(alpha(Color.rgb(48,169,245), rimA));
        canvas.drawRoundRect(tileRect, corner, corner, rimPaint);
        rimPaint.setStrokeWidth(d * 0.0018f);
        rimPaint.setColor(alpha(Color.rgb(126,220,255), (int) (rimA * 0.55f)));
        canvas.drawRoundRect(tileRect, corner, corner, rimPaint);
        rimPaint.setStyle(Paint.Style.FILL);

        buildB(l, t, d);
        bPaint.setStrokeWidth(d * 0.142f);
        bPaint.setShader(new LinearGradient(l + d * 0.35f, t + d * 0.18f, l + d * 0.70f, t + d * 0.82f,
                new int[]{Color.rgb(126,148,176), Color.rgb(96,118,146), Color.rgb(116,138,166)}, null, Shader.TileMode.CLAMP));
        bPaint.setAlpha((int) (255 * fade));
        canvas.drawPath(bPath, bPaint);
        bPaint.setShader(null);

        buildRibbon(l, t, d);
        ribbonPaint.setShader(new LinearGradient(l + d * 0.27f, t + d * 0.76f, l + d * 0.68f, t + d * 0.43f,
                new int[]{Color.rgb(0,128,150), Color.rgb(0,158,178), Color.rgb(0,110,134)},
                new float[]{0f, 0.54f, 1f}, Shader.TileMode.CLAMP));
        ribbonPaint.setAlpha((int) (255 * fade));
        canvas.drawPath(ribbonPath, ribbonPaint);
        ribbonPaint.setShader(null);

        float sweep = clamp01((p - 0.315f) / 0.32f);
        float sweepAlpha;
        if (p < 0.315f || p > 0.70f) sweepAlpha = 0f;
        else if (p < 0.60f) sweepAlpha = easeInOutCubic((p - 0.315f) / 0.285f);
        else sweepAlpha = 1f - easeOutCubic((p - 0.60f) / 0.10f);
        if (sweepAlpha > 0f) {
            float x = lerp(l + d * 0.27f, l + d * 0.72f, sweep);
            float y = lerp(t + d * 0.82f, t + d * 0.39f, sweep);
            canvas.save(); canvas.clipPath(ribbonPath);
            sheenPaint.setStrokeWidth(d * 0.050f);
            sheenPaint.setColor(alpha(Color.WHITE, (int) (55f * sweepAlpha)));
            canvas.drawLine(x - d * 0.09f, y + d * 0.09f, x + d * 0.09f, y - d * 0.09f, sheenPaint);
            sheenPaint.setStrokeWidth(d * 0.012f);
            sheenPaint.setColor(alpha(Color.rgb(224,253,255), (int) (145f * sweepAlpha)));
            canvas.drawLine(x - d * 0.09f, y + d * 0.09f, x + d * 0.09f, y - d * 0.09f, sheenPaint);
            canvas.restore();
        }
        canvas.restore();
    }

    private void buildB(float l, float t, float d) {
        bPath.reset();
        bPath.moveTo(l + d * 0.34f, t + d * 0.22f);
        bPath.lineTo(l + d * 0.53f, t + d * 0.22f);
        bPath.cubicTo(l + d * 0.77f, t + d * 0.22f, l + d * 0.77f, t + d * 0.47f, l + d * 0.55f, t + d * 0.49f);
        bPath.lineTo(l + d * 0.34f, t + d * 0.49f);
        bPath.moveTo(l + d * 0.34f, t + d * 0.50f);
        bPath.lineTo(l + d * 0.55f, t + d * 0.50f);
        bPath.cubicTo(l + d * 0.79f, t + d * 0.50f, l + d * 0.79f, t + d * 0.78f, l + d * 0.55f, t + d * 0.78f);
        bPath.lineTo(l + d * 0.34f, t + d * 0.78f);
    }

    private void buildRibbon(float l, float t, float d) {
        ribbonPath.reset();
        ribbonPath.moveTo(l + d * 0.32f, t + d * 0.78f);
        ribbonPath.cubicTo(l + d * 0.28f, t + d * 0.75f, l + d * 0.30f, t + d * 0.67f, l + d * 0.36f, t + d * 0.61f);
        ribbonPath.lineTo(l + d * 0.57f, t + d * 0.43f);
        ribbonPath.cubicTo(l + d * 0.62f, t + d * 0.39f, l + d * 0.68f, t + d * 0.40f, l + d * 0.72f, t + d * 0.44f);
        ribbonPath.lineTo(l + d * 0.46f, t + d * 0.70f);
        ribbonPath.cubicTo(l + d * 0.41f, t + d * 0.75f, l + d * 0.37f, t + d * 0.80f, l + d * 0.32f, t + d * 0.78f);
        ribbonPath.close();
    }
}
