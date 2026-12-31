package com.antigravity.sudoku;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.os.SystemClock;
import android.view.MotionEvent;
import android.view.View;
import android.view.animation.DecelerateInterpolator;
import android.view.animation.OvershootInterpolator;

import java.util.Arrays;

/**
 * Dibuja el tablero de sudoku, gestiona la selección y reproduce las animaciones
 * (aparición, colocación, error, línea completada, pista y victoria).
 */
public class SudokuView extends View {

    public interface Listener {
        void onCellSelected(int index);
    }

    public int[] puzzle = new int[81];
    public int[] solution = new int[81];
    public int[] board = new int[81];
    public int[] notes = new int[81];
    public int selected = -1;

    private Listener listener;

    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint thin = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint thick = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint text = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint noteText = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint ring = new Paint(Paint.ANTI_ALIAS_FLAG);

    private final float inset;
    private float cellSize;

    // Tiempos de inicio de cada animación por celda (0 = inactiva).
    private final long[] popStart = new long[81];
    private final long[] shakeStart = new long[81];
    private final long[] glowStart = new long[81];
    private final int[] glowColor = new int[81];
    private final long[] hintStart = new long[81];
    private final long[] revealStart = new long[81];
    private long selectStart = 0;

    private static final long POP_MS = 340, SHAKE_MS = 480, GLOW_MS = 650, HINT_MS = 800,
            REVEAL_MS = 420, SELECT_MS = 160;

    private final OvershootInterpolator overshoot = new OvershootInterpolator(2.6f);
    private final DecelerateInterpolator decel = new DecelerateInterpolator(1.6f);

    private static final int COLOR_BG = 0xFFFFFFFF;
    private static final int COLOR_PEER = 0xFFE8EAF6;
    private static final int COLOR_SAME = 0xFFC5CAE9;
    private static final int COLOR_SELECTED = 0xFF9FA8DA;
    private static final int COLOR_ERROR_BG = 0xFFFFEBEE;
    private static final int COLOR_ERROR_SEL = 0xFFFFCDD2;
    private static final int COLOR_GIVEN = 0xFF212121;
    private static final int COLOR_USER = 0xFF3D5AFE;
    private static final int COLOR_ERROR = 0xFFD32F2F;
    private static final int COLOR_NOTE = 0xFF757575;
    public static final int GLOW_LINE = 0xFF536DFE;
    public static final int GLOW_WIN = 0xFFFFC107;
    public static final int GLOW_LOSE = 0xFFE53935;
    public static final int GLOW_REVEAL = 0xFFFF9100;
    private static final int COLOR_HINT = 0xFFFFB300;

    public SudokuView(Context context) {
        super(context);
        float d = context.getResources().getDisplayMetrics().density;
        thin.setColor(0xFFC5CAE9);
        thin.setStrokeWidth(1f * d);
        thick.setColor(0xFF283593);
        thick.setStrokeWidth(2.5f * d);
        thick.setStrokeCap(Paint.Cap.SQUARE);
        text.setTextAlign(Paint.Align.CENTER);
        noteText.setTextAlign(Paint.Align.CENTER);
        ring.setStyle(Paint.Style.STROKE);
        ring.setStrokeWidth(3f * d);
        inset = 2f * d;
    }

    public void setListener(Listener l) {
        this.listener = l;
    }

    // ------------------------------------------------------------ API de animaciones

    private static long now() {
        return SystemClock.uptimeMillis();
    }

    public void animatePlace(int idx) {
        popStart[idx] = now();
        invalidate();
    }

    public void animateError(int idx) {
        shakeStart[idx] = now();
        popStart[idx] = now();
        invalidate();
    }

    public void animateHint(int idx) {
        hintStart[idx] = now();
        popStart[idx] = now();
        invalidate();
    }

    /** Onda de brillo sobre las celdas indicadas, desde la celda origen hacia fuera. */
    public void animateGlow(int origin, int[] cells, int color) {
        long t = now();
        int or = origin / 9, oc = origin % 9;
        for (int c : cells) {
            int dist = Math.abs(c / 9 - or) + Math.abs(c % 9 - oc);
            long start = t + dist * 45L;
            if (glowStart[c] == 0 || start > glowStart[c]) {
                glowStart[c] = start;
                glowColor[c] = color;
            }
        }
        invalidate();
    }

    /** Onda roja desde la celda del último error (fin de partida). */
    public void animateLose(int origin) {
        long t = now();
        int or = Math.max(0, origin) / 9, oc = Math.max(0, origin) % 9;
        for (int i = 0; i < 81; i++) {
            double dist = Math.hypot(i / 9 - or, i % 9 - oc);
            glowStart[i] = t + 250 + (long) (dist * 70);
            glowColor[i] = GLOW_LOSE;
        }
        invalidate();
    }

    /** Onda dorada que recorre todo el tablero desde el centro (victoria). */
    public void animateWin() {
        long t = now();
        for (int i = 0; i < 81; i++) {
            double dist = Math.hypot(i / 9 - 4, i % 9 - 4);
            glowStart[i] = t + (long) (dist * 90);
            glowColor[i] = GLOW_WIN;
            popStart[i] = glowStart[i];
        }
        invalidate();
    }

    /** Aparición escalonada en diagonal de los números al empezar partida. */
    public void animateReveal() {
        long t = now();
        Arrays.fill(popStart, 0);
        Arrays.fill(shakeStart, 0);
        Arrays.fill(glowStart, 0);
        Arrays.fill(hintStart, 0);
        for (int i = 0; i < 81; i++) {
            revealStart[i] = t + (i / 9 + i % 9) * 28L;
        }
        invalidate();
    }

    // ------------------------------------------------------------ medida y dibujo

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        int ws = MeasureSpec.getSize(widthMeasureSpec);
        int hs = MeasureSpec.getSize(heightMeasureSpec);
        int hm = MeasureSpec.getMode(heightMeasureSpec);
        int s = (hm == MeasureSpec.UNSPECIFIED) ? ws : Math.min(ws, hs);
        setMeasuredDimension(s, s);
    }

    private static int withAlpha(int color, float a) {
        int alpha = Math.max(0, Math.min(255, (int) (a * 255)));
        return (color & 0x00FFFFFF) | (alpha << 24);
    }

    private float progress(long start, long dur, long t) {
        if (start == 0 || t < start) return -1f;
        float p = (t - start) / (float) dur;
        return p >= 1f ? 2f : p;
    }

    @Override
    protected void onDraw(Canvas c) {
        long t = now();
        boolean animating = false;

        float size = getWidth() - 2 * inset;
        cellSize = size / 9f;
        float cs = cellSize;

        fill.setColor(COLOR_BG);
        c.drawRect(inset, inset, inset + size, inset + size, fill);

        int selVal = selected >= 0 ? board[selected] : 0;
        int sr = selected >= 0 ? selected / 9 : -1;
        int sc = selected >= 0 ? selected % 9 : -1;
        float selP = progress(selectStart, SELECT_MS, t);
        if (selP >= 0 && selP <= 1) animating = true;
        float selScale = (selP < 0 || selP > 1) ? 1f : 0.7f + 0.3f * decel.getInterpolation(selP);

        for (int i = 0; i < 81; i++) {
            int r = i / 9, col = i % 9;
            float left = inset + col * cs;
            float top = inset + r * cs;

            // Fondo de la celda
            int color = 0;
            if (selected >= 0) {
                boolean sameBox = (r / 3 == sr / 3) && (col / 3 == sc / 3);
                if (i == selected) color = COLOR_SELECTED;
                else if (selVal != 0 && board[i] == selVal) color = COLOR_SAME;
                else if (r == sr || col == sc || sameBox) color = COLOR_PEER;
            }
            boolean wrong = board[i] != 0 && puzzle[i] == 0 && board[i] != solution[i];
            if (wrong) color = (i == selected) ? COLOR_ERROR_SEL : COLOR_ERROR_BG;
            if (color != 0) {
                fill.setColor(color);
                if (i == selected && selScale < 1f) {
                    float inner = cs * (1 - selScale) / 2f;
                    c.drawRect(left + inner, top + inner, left + cs - inner, top + cs - inner, fill);
                } else {
                    c.drawRect(left, top, left + cs, top + cs, fill);
                }
            }

            // Brillo (línea/bloque completado o victoria)
            float gp = progress(glowStart[i], GLOW_MS, t);
            if (glowStart[i] != 0 && gp < 0) animating = true;
            if (gp >= 0 && gp <= 1) {
                animating = true;
                fill.setColor(withAlpha(glowColor[i], 0.55f * (float) Math.sin(gp * Math.PI)));
                c.drawRect(left, top, left + cs, top + cs, fill);
            } else if (gp > 1) {
                glowStart[i] = 0;
            }

            // Destello rojo de error
            float sp = progress(shakeStart[i], SHAKE_MS, t);
            float shakeDx = 0;
            if (sp >= 0 && sp <= 1) {
                animating = true;
                fill.setColor(withAlpha(COLOR_ERROR, 0.35f * (1 - sp)));
                c.drawRect(left, top, left + cs, top + cs, fill);
                shakeDx = (float) (Math.sin(sp * Math.PI * 7) * (1 - sp) * cs * 0.14);
            } else if (sp > 1) {
                shakeStart[i] = 0;
            }

            // Pista: destello dorado + anillo expansivo
            float hp = progress(hintStart[i], HINT_MS, t);
            if (hp >= 0 && hp <= 1) {
                animating = true;
                fill.setColor(withAlpha(COLOR_HINT, 0.4f * (1 - hp)));
                c.drawRect(left, top, left + cs, top + cs, fill);
                ring.setColor(withAlpha(COLOR_HINT, 1 - hp));
                float e = decel.getInterpolation(hp);
                c.drawCircle(left + cs / 2, top + cs / 2, cs * (0.3f + 0.9f * e), ring);
            } else if (hp > 1) {
                hintStart[i] = 0;
            }

            // Escala del número (aparición / colocación)
            float scale = 1f, alpha = 1f;
            float rp = progress(revealStart[i], REVEAL_MS, t);
            if (revealStart[i] != 0 && rp < 0) {
                animating = true;
                scale = 0f;
            } else if (rp >= 0 && rp <= 1) {
                animating = true;
                scale = overshoot.getInterpolation(rp);
                alpha = Math.min(1f, rp * 2f);
            } else if (rp > 1) {
                revealStart[i] = 0;
            }
            float pp = progress(popStart[i], POP_MS, t);
            if (pp >= 0 && pp <= 1) {
                animating = true;
                scale *= 0.35f + 0.65f * overshoot.getInterpolation(pp);
            } else if (pp > 1) {
                popStart[i] = 0;
            }

            if (board[i] != 0 && scale > 0.01f) {
                text.setTextSize(cs * 0.62f * scale);
                if (puzzle[i] != 0) {
                    text.setColor(COLOR_GIVEN);
                    text.setTypeface(Typeface.DEFAULT_BOLD);
                } else {
                    text.setColor(wrong ? COLOR_ERROR : COLOR_USER);
                    text.setTypeface(Typeface.DEFAULT);
                }
                text.setAlpha((int) (alpha * 255));
                float y = top + cs / 2f - (text.descent() + text.ascent()) / 2f;
                c.drawText(String.valueOf(board[i]), left + cs / 2f + shakeDx, y, text);
                text.setAlpha(255);
            } else if (board[i] == 0 && notes[i] != 0) {
                noteText.setTextSize(cs * 0.27f);
                float sub = cs / 3f;
                for (int n = 1; n <= 9; n++) {
                    if ((notes[i] & (1 << n)) == 0) continue;
                    int nr = (n - 1) / 3, nc = (n - 1) % 3;
                    noteText.setColor(n == selVal ? COLOR_USER : COLOR_NOTE);
                    noteText.setTypeface(n == selVal ? Typeface.DEFAULT_BOLD : Typeface.DEFAULT);
                    float x = left + nc * sub + sub / 2f;
                    float y = top + nr * sub + sub / 2f - (noteText.descent() + noteText.ascent()) / 2f;
                    c.drawText(String.valueOf(n), x, y, noteText);
                }
            }
        }

        for (int k = 0; k <= 9; k++) {
            if (k % 3 == 0) continue;
            float p = inset + k * cs;
            c.drawLine(inset, p, inset + size, p, thin);
            c.drawLine(p, inset, p, inset + size, thin);
        }
        for (int k = 0; k <= 9; k += 3) {
            float p = inset + k * cs;
            c.drawLine(inset, p, inset + size, p, thick);
            c.drawLine(p, inset, p, inset + size, thick);
        }

        if (animating) postInvalidateOnAnimation();
    }

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        if (e.getAction() == MotionEvent.ACTION_DOWN && cellSize > 0) {
            int col = (int) ((e.getX() - inset) / cellSize);
            int row = (int) ((e.getY() - inset) / cellSize);
            col = Math.max(0, Math.min(8, col));
            row = Math.max(0, Math.min(8, row));
            int idx = row * 9 + col;
            if (idx != selected) selectStart = now();
            selected = idx;
            invalidate();
            if (listener != null) listener.onCellSelected(selected);
            performClick();
            return true;
        }
        return super.onTouchEvent(e);
    }

    @Override
    public boolean performClick() {
        return super.performClick();
    }
}
