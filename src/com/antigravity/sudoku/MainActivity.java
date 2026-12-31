package com.antigravity.sudoku;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.DialogInterface;
import android.content.SharedPreferences;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.SpannableString;
import android.text.Spanned;
import android.text.style.RelativeSizeSpan;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowInsets;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Random;

public class MainActivity extends Activity implements SudokuView.Listener {

    private static final String[] DIFF_NAMES = {"Fácil", "Medio", "Difícil", "Experto"};
    private static final int[] DIFF_CLUES = {42, 34, 28, 24};

    private static final int COLOR_BG = 0xFFF3F5FB;
    private static final int COLOR_PRIMARY = 0xFF3D5AFE;
    private static final int COLOR_TEXT = 0xFF1A237E;
    private static final int COLOR_SUBTLE = 0xFF5C6BC0;

    private SudokuView board;
    private TextView tvDiff, tvMistakes, tvTime, btnNotes;
    private final TextView[] numButtons = new TextView[10];

    private int difficulty = 0;
    private long elapsed = 0;
    private int mistakes = 0;
    private int hints = 0;
    private boolean notesMode = false;
    private boolean gameOver = false;
    private boolean generating = false;

    private final ArrayDeque<int[]> undo = new ArrayDeque<>();
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Random rnd = new Random();
    private SharedPreferences prefs;

    private final Runnable tick = new Runnable() {
        @Override
        public void run() {
            if (!gameOver && !generating) {
                elapsed++;
                updateInfo();
            }
            handler.postDelayed(this, 1000);
        }
    };

    // ------------------------------------------------------------------ ciclo de vida

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        prefs = getSharedPreferences("sudoku", MODE_PRIVATE);
        setupWindow();
        buildUi();
        if (!restore()) {
            newGame(0);
        } else {
            refresh();
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        handler.removeCallbacks(tick);
        handler.postDelayed(tick, 1000);
    }

    @Override
    protected void onPause() {
        super.onPause();
        handler.removeCallbacks(tick);
        save();
    }

    @SuppressWarnings("deprecation")
    private void setupWindow() {
        getWindow().setStatusBarColor(COLOR_BG);
        getWindow().setNavigationBarColor(COLOR_BG);
        int flags = 0;
        if (Build.VERSION.SDK_INT >= 23) flags |= View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR;
        if (Build.VERSION.SDK_INT >= 26) flags |= View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR;
        getWindow().getDecorView().setSystemUiVisibility(flags);
    }

    // ------------------------------------------------------------------ interfaz

    private int dp(float v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }

    private void setButtonBg(View b, int bg) {
        GradientDrawable shape = new GradientDrawable();
        shape.setColor(bg);
        shape.setCornerRadius(dp(12));
        GradientDrawable mask = new GradientDrawable();
        mask.setColor(Color.WHITE);
        mask.setCornerRadius(dp(12));
        b.setBackground(new RippleDrawable(ColorStateList.valueOf(0x33000000), shape, mask));
        if (Build.VERSION.SDK_INT >= 21) b.setElevation(bg == Color.WHITE ? dp(1) : dp(2));
    }

    private TextView makeButton(CharSequence text, int bg, int fg, float sp) {
        TextView b = new TextView(this);
        b.setText(text);
        b.setTextColor(fg);
        b.setTextSize(sp);
        b.setGravity(Gravity.CENTER);
        b.setTypeface(Typeface.DEFAULT_BOLD);
        b.setClickable(true);
        b.setFocusable(true);
        b.setPadding(dp(2), dp(10), dp(2), dp(10));
        setButtonBg(b, bg);
        return b;
    }

    private LinearLayout.LayoutParams weightParams(int margin) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        lp.setMargins(margin, margin, margin, margin);
        return lp;
    }

    @SuppressWarnings("deprecation")
    private void buildUi() {
        final LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(COLOR_BG);
        final int pad = dp(12);
        root.setPadding(pad, pad, pad, pad);
        root.setOnApplyWindowInsetsListener(new View.OnApplyWindowInsetsListener() {
            @Override
            public WindowInsets onApplyWindowInsets(View v, WindowInsets insets) {
                v.setPadding(pad + insets.getSystemWindowInsetLeft(),
                        pad + insets.getSystemWindowInsetTop(),
                        pad + insets.getSystemWindowInsetRight(),
                        pad + insets.getSystemWindowInsetBottom());
                return insets;
            }
        });

        // Cabecera
        LinearLayout header = new LinearLayout(this);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);
        TextView title = new TextView(this);
        title.setText("Sudoku");
        title.setTextSize(30);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        title.setTextColor(COLOR_TEXT);
        header.addView(title, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView btnNew = makeButton("＋ Nuevo juego", COLOR_PRIMARY, Color.WHITE, 15);
        btnNew.setPadding(dp(16), dp(10), dp(16), dp(10));
        btnNew.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                showNewGameDialog();
            }
        });
        header.addView(btnNew, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        root.addView(header, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        // Información
        LinearLayout info = new LinearLayout(this);
        info.setOrientation(LinearLayout.HORIZONTAL);
        tvDiff = infoText(Gravity.START);
        tvMistakes = infoText(Gravity.CENTER);
        tvTime = infoText(Gravity.END);
        info.addView(tvDiff, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        info.addView(tvMistakes, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        info.addView(tvTime, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        LinearLayout.LayoutParams infoLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        infoLp.topMargin = dp(14);
        root.addView(info, infoLp);

        // Tablero
        FrameLayout boardFrame = new FrameLayout(this);
        board = new SudokuView(this);
        board.setListener(this);
        boardFrame.addView(board, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.CENTER));
        LinearLayout.LayoutParams boardLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f);
        boardLp.topMargin = dp(8);
        boardLp.bottomMargin = dp(8);
        root.addView(boardFrame, boardLp);

        // Acciones
        LinearLayout actions = new LinearLayout(this);
        actions.setOrientation(LinearLayout.HORIZONTAL);
        TextView btnUndo = makeButton(twoLine("↶", "Deshacer"), Color.WHITE, COLOR_PRIMARY, 20);
        TextView btnErase = makeButton(twoLine("⌫", "Borrar"), Color.WHITE, COLOR_PRIMARY, 20);
        btnNotes = makeButton(twoLine("✎", "Notas"), Color.WHITE, COLOR_PRIMARY, 20);
        TextView btnHint = makeButton(twoLine("💡", "Pista"), Color.WHITE, COLOR_PRIMARY, 20);
        btnUndo.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                undoMove();
            }
        });
        btnErase.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                erase();
            }
        });
        btnNotes.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                notesMode = !notesMode;
                updateNotesButton();
            }
        });
        btnHint.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                hint();
            }
        });
        actions.addView(btnUndo, weightParams(dp(4)));
        actions.addView(btnErase, weightParams(dp(4)));
        actions.addView(btnNotes, weightParams(dp(4)));
        actions.addView(btnHint, weightParams(dp(4)));
        root.addView(actions, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        // Teclado numérico
        LinearLayout pad1 = new LinearLayout(this);
        pad1.setOrientation(LinearLayout.HORIZONTAL);
        for (int n = 1; n <= 9; n++) {
            final int num = n;
            TextView b = makeButton(String.valueOf(n), Color.WHITE, COLOR_PRIMARY, 26);
            b.setPadding(0, dp(8), 0, dp(8));
            b.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    inputNumber(num);
                }
            });
            numButtons[n] = b;
            pad1.addView(b, weightParams(dp(3)));
        }
        LinearLayout.LayoutParams padLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        padLp.topMargin = dp(4);
        root.addView(pad1, padLp);

        setContentView(root);
        updateNotesButton();
    }

    private TextView infoText(int gravity) {
        TextView t = new TextView(this);
        t.setTextSize(15);
        t.setTextColor(COLOR_SUBTLE);
        t.setTypeface(Typeface.DEFAULT_BOLD);
        t.setGravity(gravity);
        return t;
    }

    private CharSequence twoLine(String top, String bottom) {
        SpannableString s = new SpannableString(top + "\n" + bottom);
        s.setSpan(new RelativeSizeSpan(0.6f), top.length() + 1, s.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        return s;
    }

    private void updateNotesButton() {
        if (notesMode) {
            btnNotes.setText(twoLine("✎", "Notas: Sí"));
            btnNotes.setTextColor(Color.WHITE);
            setButtonBg(btnNotes, COLOR_PRIMARY);
        } else {
            btnNotes.setText(twoLine("✎", "Notas: No"));
            btnNotes.setTextColor(COLOR_PRIMARY);
            setButtonBg(btnNotes, Color.WHITE);
        }
    }

    private void updateInfo() {
        tvDiff.setText(generating ? "Generando…" : DIFF_NAMES[difficulty]);
        tvMistakes.setText("Errores: " + mistakes);
        tvTime.setText("⏱ " + formatTime(elapsed));
    }

    private void updateNumpad() {
        int[] counts = new int[10];
        for (int i = 0; i < 81; i++) {
            int v = board.board[i];
            if (v != 0 && v == board.solution[i]) counts[v]++;
        }
        for (int n = 1; n <= 9; n++) {
            int left = 9 - counts[n];
            TextView b = numButtons[n];
            if (left <= 0) {
                b.setText(twoLine(String.valueOf(n), "✓"));
                b.setAlpha(0.35f);
            } else {
                b.setText(twoLine(String.valueOf(n), String.valueOf(left)));
                b.setAlpha(1f);
            }
        }
    }

    private void refresh() {
        board.invalidate();
        updateNumpad();
        updateInfo();
    }

    private static String formatTime(long s) {
        if (s >= 3600) {
            return String.format(Locale.US, "%d:%02d:%02d", s / 3600, (s / 60) % 60, s % 60);
        }
        return String.format(Locale.US, "%02d:%02d", s / 60, s % 60);
    }

    // ------------------------------------------------------------------ lógica de juego

    @Override
    public void onCellSelected(int index) {
        // El tablero ya se redibuja solo; no hace falta nada más.
    }

    private void showNewGameDialog() {
        new AlertDialog.Builder(this)
                .setTitle("Nuevo juego — elige dificultad")
                .setItems(DIFF_NAMES, new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        newGame(which);
                    }
                })
                .setNegativeButton("Cancelar", null)
                .show();
    }

    private void newGame(final int diff) {
        if (generating) return;
        generating = true;
        difficulty = diff;
        updateInfo();
        new Thread(new Runnable() {
            @Override
            public void run() {
                final int[][] r = new SudokuGenerator().generate(DIFF_CLUES[diff]);
                runOnUiThread(new Runnable() {
                    @Override
                    public void run() {
                        board.puzzle = r[0];
                        board.solution = r[1];
                        board.board = r[0].clone();
                        board.notes = new int[81];
                        board.selected = -1;
                        elapsed = 0;
                        mistakes = 0;
                        hints = 0;
                        undo.clear();
                        gameOver = false;
                        generating = false;
                        notesMode = false;
                        updateNotesButton();
                        refresh();
                        save();
                    }
                });
            }
        }).start();
    }

    private boolean isLocked(int s) {
        return board.puzzle[s] != 0 || (board.board[s] != 0 && board.board[s] == board.solution[s]);
    }

    private void record(List<Integer> rec, int idx) {
        rec.add(idx);
        rec.add(board.board[idx]);
        rec.add(board.notes[idx]);
    }

    private void pushUndo(List<Integer> rec) {
        if (rec.isEmpty()) return;
        int[] a = new int[rec.size()];
        for (int i = 0; i < a.length; i++) a[i] = rec.get(i);
        undo.push(a);
        while (undo.size() > 500) undo.removeLast();
    }

    private void clearPeerNotes(List<Integer> rec, int s, int n) {
        int r = s / 9, c = s % 9;
        int bit = 1 << n;
        for (int p = 0; p < 81; p++) {
            if (p == s) continue;
            int pr = p / 9, pc = p % 9;
            boolean peer = pr == r || pc == c || (pr / 3 == r / 3 && pc / 3 == c / 3);
            if (peer && (board.notes[p] & bit) != 0) {
                record(rec, p);
                board.notes[p] &= ~bit;
            }
        }
    }

    private void inputNumber(int n) {
        int s = board.selected;
        if (gameOver || generating || s < 0 || isLocked(s)) return;
        List<Integer> rec = new ArrayList<>();
        if (notesMode) {
            if (board.board[s] != 0) return;
            record(rec, s);
            board.notes[s] ^= (1 << n);
        } else {
            record(rec, s);
            if (board.board[s] == n) {
                board.board[s] = 0;
            } else {
                board.board[s] = n;
                board.notes[s] = 0;
                if (n != board.solution[s]) {
                    mistakes++;
                } else {
                    clearPeerNotes(rec, s, n);
                }
            }
        }
        pushUndo(rec);
        refresh();
        checkWin();
    }

    private void erase() {
        int s = board.selected;
        if (gameOver || generating || s < 0 || isLocked(s)) return;
        if (board.board[s] == 0 && board.notes[s] == 0) return;
        List<Integer> rec = new ArrayList<>();
        record(rec, s);
        board.board[s] = 0;
        board.notes[s] = 0;
        pushUndo(rec);
        refresh();
    }

    private void undoMove() {
        if (gameOver || generating || undo.isEmpty()) return;
        int[] a = undo.pop();
        for (int i = a.length - 3; i >= 0; i -= 3) {
            board.board[a[i]] = a[i + 1];
            board.notes[a[i]] = a[i + 2];
        }
        board.selected = a[0];
        refresh();
    }

    private void hint() {
        if (gameOver || generating) return;
        int s = board.selected;
        if (s < 0 || board.board[s] == board.solution[s]) {
            List<Integer> candidates = new ArrayList<>();
            for (int i = 0; i < 81; i++) {
                if (board.board[i] != board.solution[i]) candidates.add(i);
            }
            if (candidates.isEmpty()) return;
            s = candidates.get(rnd.nextInt(candidates.size()));
            board.selected = s;
        }
        List<Integer> rec = new ArrayList<>();
        record(rec, s);
        board.board[s] = board.solution[s];
        board.notes[s] = 0;
        clearPeerNotes(rec, s, board.solution[s]);
        hints++;
        pushUndo(rec);
        refresh();
        checkWin();
    }

    private void checkWin() {
        for (int i = 0; i < 81; i++) {
            if (board.board[i] != board.solution[i]) return;
        }
        gameOver = true;
        board.selected = -1;
        board.invalidate();

        String key = "best_" + difficulty;
        long best = prefs.getLong(key, 0);
        boolean record = best == 0 || elapsed < best;
        if (record) {
            best = elapsed;
            prefs.edit().putLong(key, best).apply();
        }
        save();

        String msg = "Has completado un sudoku " + DIFF_NAMES[difficulty].toLowerCase(Locale.ROOT)
                + " en " + formatTime(elapsed) + ".\n\n"
                + "Errores: " + mistakes + "\n"
                + "Pistas usadas: " + hints + "\n"
                + (record ? "🏆 ¡Nuevo récord!" : "Mejor tiempo: " + formatTime(best));

        new AlertDialog.Builder(this)
                .setTitle("🎉 ¡Felicidades!")
                .setMessage(msg)
                .setPositiveButton("Nuevo juego", new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        showNewGameDialog();
                    }
                })
                .setNegativeButton("Cerrar", null)
                .show();
    }

    // ------------------------------------------------------------------ persistencia

    private static String toStr(int[] a) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < a.length; i++) {
            if (i > 0) sb.append(',');
            sb.append(a[i]);
        }
        return sb.toString();
    }

    private static int[] fromStr(String s) {
        if (s == null || s.isEmpty()) return null;
        String[] parts = s.split(",");
        if (parts.length != 81) return null;
        int[] a = new int[81];
        try {
            for (int i = 0; i < 81; i++) a[i] = Integer.parseInt(parts[i]);
        } catch (NumberFormatException e) {
            return null;
        }
        return a;
    }

    private void save() {
        if (generating || prefs == null) return;
        prefs.edit()
                .putBoolean("has", true)
                .putString("puzzle", toStr(board.puzzle))
                .putString("solution", toStr(board.solution))
                .putString("board", toStr(board.board))
                .putString("notes", toStr(board.notes))
                .putLong("elapsed", elapsed)
                .putInt("mistakes", mistakes)
                .putInt("hints", hints)
                .putInt("difficulty", difficulty)
                .putBoolean("gameOver", gameOver)
                .apply();
    }

    private boolean restore() {
        if (!prefs.getBoolean("has", false) || prefs.getBoolean("gameOver", false)) return false;
        int[] p = fromStr(prefs.getString("puzzle", null));
        int[] sol = fromStr(prefs.getString("solution", null));
        int[] b = fromStr(prefs.getString("board", null));
        int[] n = fromStr(prefs.getString("notes", null));
        if (p == null || sol == null || b == null || n == null) return false;
        board.puzzle = p;
        board.solution = sol;
        board.board = b;
        board.notes = n;
        elapsed = prefs.getLong("elapsed", 0);
        mistakes = prefs.getInt("mistakes", 0);
        hints = prefs.getInt("hints", 0);
        difficulty = Math.max(0, Math.min(DIFF_NAMES.length - 1, prefs.getInt("difficulty", 0)));
        gameOver = false;
        return true;
    }
}
