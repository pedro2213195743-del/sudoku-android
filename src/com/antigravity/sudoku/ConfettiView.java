package com.antigravity.sudoku;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.os.SystemClock;
import android.view.View;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * Capa transparente que lanza confeti con física sencilla (gravedad, rozamiento, giro).
 */
public class ConfettiView extends View {

    private static final int[] COLORS = {
            0xFFFFC107, 0xFFFF5252, 0xFF448AFF, 0xFF69F0AE, 0xFFE040FB, 0xFFFFFFFF, 0xFFFF9100, 0xFF18FFFF
    };

    private static class Particle {
        float x, y, vx, vy, rot, vrot, w, h, wobble, wobbleSpeed;
        int color, shape;
    }

    private final List<Particle> particles = new ArrayList<>();
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Random rnd = new Random();
    private final float density;
    private long lastFrame = 0;

    public ConfettiView(Context context) {
        super(context);
        density = context.getResources().getDisplayMetrics().density;
        setClickable(false);
        setFocusable(false);
    }

    /** Dos cañones desde las esquinas inferiores + lluvia desde arriba. */
    public void burst() {
        int w = getWidth(), h = getHeight();
        if (w == 0 || h == 0) return;
        for (int i = 0; i < 70; i++) {
            particles.add(make(0, h * 0.75f, rnd.nextFloat() * 0.9f + 0.25f, true));
            particles.add(make(w, h * 0.75f, rnd.nextFloat() * 0.9f + 0.25f, false));
        }
        for (int i = 0; i < 90; i++) {
            Particle p = make(rnd.nextFloat() * w, -rnd.nextFloat() * h * 0.6f, 0, true);
            p.vx = (rnd.nextFloat() - 0.5f) * 120 * density;
            p.vy = rnd.nextFloat() * 120 * density;
            particles.add(p);
        }
        lastFrame = SystemClock.uptimeMillis();
        invalidate();
    }

    private Particle make(float x, float y, float power, boolean fromLeft) {
        Particle p = new Particle();
        p.x = x;
        p.y = y;
        double angle = Math.toRadians(fromLeft ? -(45 + rnd.nextFloat() * 30) : -(135 - rnd.nextFloat() * 30));
        float speed = power * 1100 * density;
        p.vx = (float) Math.cos(angle) * speed;
        p.vy = (float) Math.sin(angle) * speed;
        p.rot = rnd.nextFloat() * 360;
        p.vrot = (rnd.nextFloat() - 0.5f) * 720;
        p.w = (5 + rnd.nextFloat() * 6) * density;
        p.h = p.w * (0.4f + rnd.nextFloat() * 0.5f);
        p.wobble = rnd.nextFloat() * 6.28f;
        p.wobbleSpeed = 4 + rnd.nextFloat() * 6;
        p.color = COLORS[rnd.nextInt(COLORS.length)];
        p.shape = rnd.nextInt(3);
        return p;
    }

    @Override
    protected void onDraw(Canvas c) {
        if (particles.isEmpty()) return;
        long now = SystemClock.uptimeMillis();
        float dt = Math.min(0.05f, (now - lastFrame) / 1000f);
        lastFrame = now;
        float gravity = 900 * density;
        int h = getHeight();

        for (int i = particles.size() - 1; i >= 0; i--) {
            Particle p = particles.get(i);
            p.vy += gravity * dt;
            p.vx *= (1 - 1.6f * dt);
            p.vy *= (1 - 1.2f * dt);
            p.wobble += p.wobbleSpeed * dt;
            p.x += (p.vx + (float) Math.sin(p.wobble) * 40 * density) * dt;
            p.y += p.vy * dt;
            p.rot += p.vrot * dt;
            if (p.y > h + 40 * density) {
                particles.remove(i);
                continue;
            }
            float flip = (float) Math.abs(Math.cos(p.wobble));
            paint.setColor(p.color);
            c.save();
            c.translate(p.x, p.y);
            c.rotate(p.rot);
            c.scale(1f, 0.3f + 0.7f * flip);
            if (p.shape == 0) {
                c.drawCircle(0, 0, p.h * 0.7f, paint);
            } else {
                c.drawRect(-p.w / 2, -p.h / 2, p.w / 2, p.h / 2, paint);
            }
            c.restore();
        }
        if (!particles.isEmpty()) postInvalidateOnAnimation();
    }
}
