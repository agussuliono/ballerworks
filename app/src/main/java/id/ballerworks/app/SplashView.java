package id.ballerworks.app;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.view.View;
import android.view.animation.DecelerateInterpolator;

/* Splash Cyan Orbit Lock (konsep ChatGPT, dipilih Mas 2026-12-08):
   titik cahaya -> orbit cyan tipis -> ikon B muncul -> kilau -> diam bersih.
   Ikon saja tanpa tulisan. Glow redup, cincin tidak mendominasi. */
public class SplashView extends View {
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Bitmap icon;
    private float t = 0f;
    private Runnable onDone;

    public SplashView(Context ctx) {
        super(ctx);
        setClickable(false); setFocusable(false);
        icon = BitmapFactory.decodeResource(getResources(), R.mipmap.ic_launcher_foreground);
    }

    public void start(Runnable done) {
        onDone = done;
        ValueAnimator a = ValueAnimator.ofFloat(0f, 1f);
        a.setDuration(1650);
        a.setInterpolator(new DecelerateInterpolator(1.2f));
        a.addUpdateListener(v -> { t = (Float) v.getAnimatedValue(); invalidate(); });
        a.addListener(new android.animation.AnimatorListenerAdapter() {
            @Override public void onAnimationEnd(android.animation.Animator animation) {
                animate().alpha(0f).setDuration(220).withEndAction(() -> {
                    setVisibility(GONE);
                    if (getParent() instanceof android.view.ViewGroup)
                        ((android.view.ViewGroup) getParent()).removeView(SplashView.this);
                    if (onDone != null) onDone.run();
                }).start();
            }
        });
        a.start();
    }

    private static float clamp(float v) { return Math.max(0f, Math.min(1f, v)); }
    private static float ease(float p) { return 1f - (float) Math.pow(1f - p, 3); }

    @Override protected void onDraw(Canvas c) {
        float w = getWidth(), h = getHeight();
        float cx = w / 2f, cy = h * 0.47f;
        float ms = t * 1650f;
        c.drawColor(0xFF0B1628);
        float dens = getResources().getDisplayMetrics().density;
        // glow redup
        if (ms < 1280) {
            float ga = ease(clamp(ms / 260f)) * (1f - clamp((ms - 880f) / 400f));
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(0xFF35D7FF);
            paint.setAlpha((int) (30 * ga));
            c.drawCircle(cx, cy, 78 * dens * ease(clamp(ms / 260f)) + 8 * dens, paint);
            paint.setAlpha(255);
        }
        // titik cahaya
        if (ms < 430) {
            float p = ease(clamp(ms / 260f));
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(0xFF35D7FF);
            paint.setAlpha((int) (255 * p));
            c.drawCircle(cx, cy, (2 + 3 * p) * dens, paint);
            paint.setAlpha(255);
        }
        // orbit tipis
        if (ms > 180 && ms < 1280) {
            float q = ease(clamp((ms - 180f) / 540f));
            float fade = 1f - clamp((ms - 880f) / 400f);
            float radius = (76 + 16 * clamp((ms - 880f) / 400f)) * dens;
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeCap(Paint.Cap.ROUND);
            paint.setStrokeWidth(Math.max(1.5f * dens, (7 - 5.5f * clamp((ms - 880f) / 400f)) * dens));
            paint.setColor(0xFF35D7FF);
            paint.setAlpha((int) (200 * fade));
            float start = 120f - 18f * (1f - q);
            c.drawArc(new RectF(cx - radius, cy - radius, cx + radius, cy + radius),
                    start, 360f * q, false, paint);
            paint.setAlpha(255);
        }
        // ikon B
        if (ms > 430 && icon != null) {
            float scale = ms < 850
                    ? 0.82f + 0.215f * ease(clamp((ms - 430f) / 420f))
                    : 1.035f - 0.035f * ease(clamp((ms - 850f) / 130f));
            float alpha = clamp((ms - 430f) / 330f);
            float size = 180 * dens * scale;
            // crop tengah foreground (artwork di zona aman)
            int iw = icon.getWidth(), ih = icon.getHeight();
            android.graphics.Rect src = new android.graphics.Rect(
                    (int) (iw * 0.18f), (int) (ih * 0.18f), (int) (iw * 0.82f), (int) (ih * 0.82f));
            RectF dst = new RectF(cx - size / 2, cy - size / 2, cx + size / 2, cy + size / 2);
            paint.setStyle(Paint.Style.FILL);
            paint.setAlpha((int) (255 * alpha));
            c.save();
            c.rotate(-2.5f * (1f - ease(clamp((ms - 430f) / 550f))), cx, cy);
            c.drawBitmap(icon, src, dst, paint);
            c.restore();
            paint.setAlpha(255);
            // kilau diagonal
            if (ms > 880 && ms < 1280) {
                float q = clamp((ms - 880f) / 400f);
                float x = cx - size + 2 * size * q;
                paint.setColor(0xFFFFFFFF);
                paint.setAlpha((int) (46 * Math.sin(q * Math.PI)));
                android.graphics.Path shine = new android.graphics.Path();
                shine.moveTo(x - 21 * dens, cy + size / 2);
                shine.lineTo(x, cy + size / 2);
                shine.lineTo(x + 75 * dens, cy - size / 2);
                shine.lineTo(x + 54 * dens, cy - size / 2);
                shine.close();
                c.save();
                c.clipRect(dst);
                c.drawPath(shine, paint);
                c.restore();
                paint.setAlpha(255);
            }
        }
    }
}
