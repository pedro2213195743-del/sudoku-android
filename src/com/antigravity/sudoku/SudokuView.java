package com.antigravity.sudoku;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.view.MotionEvent;
import android.view.View;

/**
 * Dibuja el tablero de sudoku y gestiona la selección de celdas.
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

    private float inset;
    private float cellSize;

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
        inset = 2f * d;
    }

    public void setListener(Listener l) {
        this.listener = l;
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        int ws = MeasureSpec.getSize(widthMeasureSpec);
        int hs = MeasureSpec.getSize(heightMeasureSpec);
        int hm = MeasureSpec.getMode(heightMeasureSpec);
        int s = (hm == MeasureSpec.UNSPECIFIED) ? ws : Math.min(ws, hs);
        setMeasuredDimension(s, s);
    }

    @Override
    protected void onDraw(Canvas c) {
        float size = getWidth() - 2 * inset;
        cellSize = size / 9f;
        float cs = cellSize;

        fill.setColor(COLOR_BG);
        c.drawRect(inset, inset, inset + size, inset + size, fill);

        int selVal = selected >= 0 ? board[selected] : 0;
        int sr = selected >= 0 ? selected / 9 : -1;
        int sc = selected >= 0 ? selected % 9 : -1;

        for (int i = 0; i < 81; i++) {
            int r = i / 9, col = i % 9;
            float left = inset + col * cs;
            float top = inset + r * cs;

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
                c.drawRect(left, top, left + cs, top + cs, fill);
            }

            if (board[i] != 0) {
                text.setTextSize(cs * 0.62f);
                if (puzzle[i] != 0) {
                    text.setColor(COLOR_GIVEN);
                    text.setTypeface(Typeface.DEFAULT_BOLD);
                } else {
                    text.setColor(wrong ? COLOR_ERROR : COLOR_USER);
                    text.setTypeface(Typeface.DEFAULT);
                }
                float y = top + cs / 2f - (text.descent() + text.ascent()) / 2f;
                c.drawText(String.valueOf(board[i]), left + cs / 2f, y, text);
            } else if (notes[i] != 0) {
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
    }

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        if (e.getAction() == MotionEvent.ACTION_DOWN && cellSize > 0) {
            int col = (int) ((e.getX() - inset) / cellSize);
            int row = (int) ((e.getY() - inset) / cellSize);
            col = Math.max(0, Math.min(8, col));
            row = Math.max(0, Math.min(8, row));
            selected = row * 9 + col;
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
