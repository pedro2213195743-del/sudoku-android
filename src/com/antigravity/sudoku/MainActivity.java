package com.antigravity.sudoku;

import android.animation.ArgbEvaluator;
import android.animation.ObjectAnimator;
import android.animation.ValueAnimator;
import android.app.Activity;
import android.app.Dialog;
import android.content.ClipData;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.SpannableString;
import android.text.Spanned;
import android.text.style.RelativeSizeSpan;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowInsets;
import android.view.animation.AccelerateDecelerateInterpolator;
import android.view.animation.OvershootInterpolator;
import android.widget.CompoundButton;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;

import java.io.File;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Random;

public class MainActivity extends Activity implements SudokuView.Listener {

    static final String[] DIFF_NAMES = {"Fácil", "Intermedio", "Difícil", "Experto"};
    private static final String[] DIFF_DESC = {"Ideal para empezar", "Un reto equilibrado",
            "Para jugadores con experiencia", "Solo para maestros"};
    private static final int[] DIFF_COLORS = {0xFF00C853, 0xFF2979FF, 0xFFFF9100, 0xFFD50000};
    private static final int[] DIFF_CLUES = {42, 34, 28, 24};

    /** Número de errores con el que se pierde la partida. */
    static final int MAX_MISTAKES = 5;
    /** Segundos que se suman al tiempo por cada pista. */
    static final int HINT_PENALTY = 30;

    private static final int COLOR_BG = 0xFFF3F5FB;
    private static final int COLOR_PRIMARY = 0xFF3D5AFE;
    private static final int COLOR_TEXT = 0xFF1A237E;
    private static final int COLOR_SUBTLE = 0xFF5C6BC0;
    private static final int COLOR_ERROR = 0xFFD32F2F;
    private static final int COLOR_PENALTY = 0xFFFF6D00;

    private FrameLayout frame;
    private FrameLayout menu;
    private LinearLayout menuList;
    private boolean menuVisible = false;
    private final List<ValueAnimator> menuLoops = new ArrayList<>();

    private SudokuView board;
    private ConfettiView confetti;
    private SoundManager sm;
    private TextView tvDiff, tvMistakes, tvTime, btnNotes;
    private final TextView[] numButtons = new TextView[10];
    private final boolean[] numComplete = new boolean[10];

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
            if (!gameOver && !generating && !menuVisible) {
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
        sm = new SoundManager(this);
        sm.soundOn = prefs.getBoolean("sound", true);
        sm.musicOn = prefs.getBoolean("music", true);
        sm.vibrationOn = prefs.getBoolean("vibration", true);
        setupWindow();
        buildUi();
        if (restore()) {
            refresh();
        } else {
            gameOver = true; // no hay partida en curso
        }
        showMenu(false);
    }

    @Override
    @SuppressWarnings("deprecation")
    public void onBackPressed() {
        if (!menuVisible) {
            sm.play(SoundManager.BUTTON);
            showMenu(true);
        } else {
            super.onBackPressed();
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        handler.removeCallbacks(tick);
        handler.postDelayed(tick, 1000);
        sm.startMusic();
    }

    @Override
    protected void onPause() {
        super.onPause();
        handler.removeCallbacks(tick);
        sm.pauseMusic();
        save();
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        sm.release();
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

    // ------------------------------------------------------------------ utilidades de UI

    private int dp(float v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }

    static Drawable ripple(Drawable content, float radius) {
        GradientDrawable mask = new GradientDrawable();
        mask.setColor(Color.WHITE);
        mask.setCornerRadius(radius);
        return new RippleDrawable(ColorStateList.valueOf(0x33000000), content, mask);
    }

    /** Efecto de pulsación: el botón se encoge al tocarlo y rebota al soltarlo. */
    static void addPressEffect(View v) {
        v.setOnTouchListener(new View.OnTouchListener() {
            @Override
            public boolean onTouch(View view, MotionEvent e) {
                switch (e.getActionMasked()) {
                    case MotionEvent.ACTION_DOWN:
                        view.animate().scaleX(0.92f).scaleY(0.92f).setDuration(90)
                                .setInterpolator(null).start();
                        break;
                    case MotionEvent.ACTION_UP:
                    case MotionEvent.ACTION_CANCEL:
                        view.animate().scaleX(1f).scaleY(1f).setDuration(260)
                                .setInterpolator(new OvershootInterpolator(3f)).start();
                        break;
                    default:
                        break;
                }
                return false;
            }
        });
    }

    private void setButtonBg(View b, int bg) {
        b.setBackground(ripple(WinDialog.rounded(bg, dp(14)), dp(14)));
        b.setElevation(bg == Color.WHITE ? dp(1.5f) : dp(3));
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
        addPressEffect(b);
        return b;
    }

    private LinearLayout.LayoutParams weightParams(int margin) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        lp.setMargins(margin, margin, margin, margin);
        return lp;
    }

    @SuppressWarnings("deprecation")
    private void buildUi() {
        frame = new FrameLayout(this);
        frame.setBackgroundColor(COLOR_BG);

        final LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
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
        frame.addView(root, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT));

        buildMenu();

        confetti = new ConfettiView(this);
        frame.addView(confetti, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT));

        // Cabecera
        LinearLayout header = new LinearLayout(this);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);
        TextView title = new TextView(this);
        title.setText("Sudoku");
        title.setTextSize(30);
        title.setTypeface(Typeface.create("sans-serif-black", Typeface.NORMAL));
        title.setTextColor(COLOR_TEXT);
        header.addView(title, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        TextView btnSettings = makeButton("⚙", Color.WHITE, COLOR_PRIMARY, 20);
        btnSettings.setPadding(0, 0, 0, 0);
        btnSettings.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                sm.play(SoundManager.BUTTON);
                showSettings();
            }
        });
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(dp(44), dp(44));
        slp.rightMargin = dp(8);
        header.addView(btnSettings, slp);

        TextView btnNew = makeButton("☰  Menú", COLOR_PRIMARY, Color.WHITE, 15);
        GradientDrawable ng = new GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT,
                new int[]{0xFF3D5AFE, 0xFF7C4DFF});
        ng.setCornerRadius(dp(14));
        btnNew.setBackground(ripple(ng, dp(14)));
        btnNew.setPadding(dp(18), dp(11), dp(18), dp(11));
        btnNew.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                sm.play(SoundManager.BUTTON);
                showMenu(true);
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
                sm.play(SoundManager.NOTE);
                sm.vibrate(10, 60);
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

        setContentView(frame);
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
        tvMistakes.setText("Errores: " + mistakes + "/" + MAX_MISTAKES);
        tvMistakes.setTextColor(mistakesColor());
        tvTime.setText("⏱ " + formatTime(elapsed));
    }

    private int mistakesColor() {
        return mistakes >= MAX_MISTAKES - 2 ? COLOR_ERROR : COLOR_SUBTLE;
    }

    private void updateNumpad(boolean animate) {
        int[] counts = new int[10];
        for (int i = 0; i < 81; i++) {
            int v = board.board[i];
            if (v != 0 && v == board.solution[i]) counts[v]++;
        }
        for (int n = 1; n <= 9; n++) {
            int left = 9 - counts[n];
            TextView b = numButtons[n];
            boolean complete = left <= 0;
            if (complete) {
                b.setText(twoLine(String.valueOf(n), "✓"));
                if (animate && !numComplete[n]) {
                    b.setScaleX(1.35f);
                    b.setScaleY(1.35f);
                    b.animate().scaleX(1f).scaleY(1f).alpha(0.35f).setDuration(500)
                            .setInterpolator(new OvershootInterpolator(3f)).start();
                } else {
                    b.setAlpha(0.35f);
                }
            } else {
                b.setText(twoLine(String.valueOf(n), String.valueOf(left)));
                b.setAlpha(1f);
            }
            numComplete[n] = complete;
        }
    }

    private void refresh() {
        refresh(false);
    }

    private void refresh(boolean animate) {
        board.invalidate();
        updateNumpad(animate);
        updateInfo();
    }

    static String formatTime(long s) {
        if (s >= 3600) {
            return String.format(Locale.US, "%d:%02d:%02d", s / 3600, (s / 60) % 60, s % 60);
        }
        return String.format(Locale.US, "%02d:%02d", s / 60, s % 60);
    }

    private void flashMistakes() {
        float d = getResources().getDisplayMetrics().density;
        ObjectAnimator shake = ObjectAnimator.ofFloat(tvMistakes, "translationX",
                0, -10 * d, 10 * d, -7 * d, 7 * d, -3 * d, 3 * d, 0);
        shake.setDuration(450);
        shake.start();
        ObjectAnimator color = ObjectAnimator.ofInt(tvMistakes, "textColor", COLOR_ERROR, mistakesColor());
        color.setEvaluator(new ArgbEvaluator());
        color.setDuration(1200);
        color.start();
    }

    /** Etiqueta flotante tipo "pastilla" que aparece bajo un elemento y se desvanece hacia arriba. */
    private void floatLabel(View anchor, String text, int color, int gravity) {
        final TextView t = new TextView(this);
        t.setText(text);
        t.setTextColor(Color.WHITE);
        t.setTextSize(14);
        t.setTypeface(Typeface.DEFAULT_BOLD);
        t.setPadding(dp(12), dp(5), dp(12), dp(5));
        t.setBackground(WinDialog.rounded(color, dp(50)));
        t.setElevation(dp(8));
        frame.addView(t, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));
        t.measure(View.MeasureSpec.UNSPECIFIED, View.MeasureSpec.UNSPECIFIED);
        int[] fl = new int[2], al = new int[2];
        frame.getLocationInWindow(fl);
        anchor.getLocationInWindow(al);
        float ax = al[0] - fl[0], ay = al[1] - fl[1];
        float x;
        if (gravity == Gravity.END) x = ax + anchor.getWidth() - t.getMeasuredWidth();
        else if (gravity == Gravity.START) x = ax;
        else x = ax + anchor.getWidth() / 2f - t.getMeasuredWidth() / 2f;
        x = Math.max(dp(8), Math.min(frame.getWidth() - t.getMeasuredWidth() - dp(8), x));
        t.setX(x);
        t.setY(ay + anchor.getHeight() + dp(4));
        t.setAlpha(0f);
        t.setScaleX(0.5f);
        t.setScaleY(0.5f);
        t.animate().alpha(1f).scaleX(1f).scaleY(1f).setDuration(300)
                .setInterpolator(new OvershootInterpolator(3f))
                .withEndAction(new Runnable() {
                    @Override
                    public void run() {
                        t.animate().alpha(0f).translationYBy(-dp(22)).setStartDelay(1100).setDuration(450)
                                .withEndAction(new Runnable() {
                                    @Override
                                    public void run() {
                                        frame.removeView(t);
                                    }
                                }).start();
                    }
                }).start();
    }

    /** Efecto en el cronómetro al sumar la penalización de una pista. */
    private void flashPenalty() {
        floatLabel(tvTime, "+" + HINT_PENALTY + " s", COLOR_PENALTY, Gravity.END);
        tvTime.setScaleX(1.3f);
        tvTime.setScaleY(1.3f);
        tvTime.animate().scaleX(1f).scaleY(1f).setDuration(500)
                .setInterpolator(new OvershootInterpolator(3f)).start();
        ObjectAnimator color = ObjectAnimator.ofInt(tvTime, "textColor", COLOR_PENALTY, COLOR_SUBTLE);
        color.setEvaluator(new ArgbEvaluator());
        color.setDuration(1400);
        color.start();
    }

    // ------------------------------------------------------------------ diálogos con estilo

    /** Crea un diálogo con tarjeta redondeada y animación de entrada. */
    private Dialog cardDialog(LinearLayout card) {
        final Dialog dialog = new Dialog(this);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
        FrameLayout wrapper = new FrameLayout(this);
        wrapper.setPadding(dp(22), dp(24), dp(22), dp(24));
        card.setBackground(WinDialog.rounded(Color.WHITE, dp(28)));
        card.setClipToOutline(true);
        card.setElevation(dp(14));
        wrapper.addView(card, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.CENTER));
        dialog.setContentView(wrapper);
        Window w = dialog.getWindow();
        if (w != null) {
            w.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            w.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            w.setDimAmount(0.5f);
        }
        card.setAlpha(0f);
        card.setScaleX(0.85f);
        card.setScaleY(0.85f);
        card.animate().alpha(1f).scaleX(1f).scaleY(1f).setDuration(320)
                .setInterpolator(new OvershootInterpolator(1.5f)).start();
        return dialog;
    }

    private LinearLayout dialogCard(String titleText, String subtitle) {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(20), dp(22), dp(20), dp(18));
        TextView title = new TextView(this);
        title.setText(titleText);
        title.setTextSize(22);
        title.setTextColor(COLOR_TEXT);
        title.setTypeface(Typeface.create("sans-serif-black", Typeface.NORMAL));
        card.addView(title);
        if (subtitle != null) {
            TextView sub = new TextView(this);
            sub.setText(subtitle);
            sub.setTextSize(14);
            sub.setTextColor(COLOR_SUBTLE);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.bottomMargin = dp(12);
            card.addView(sub, lp);
        }
        return card;
    }

    // ------------------------------------------------------------------ menú principal

    @SuppressWarnings("deprecation")
    private void buildMenu() {
        menu = new FrameLayout(this);
        menu.setBackground(new GradientDrawable(GradientDrawable.Orientation.TL_BR,
                new int[]{0xFF3D5AFE, 0xFF651FFF, 0xFF8E24AA}));
        menu.setClickable(true); // bloquea los toques al tablero de debajo

        // Círculos decorativos
        int[][] circles = {{-60, -40, 240}, {260, 380, 300}, {-90, 620, 220}};
        for (int[] c : circles) {
            View v = new View(this);
            GradientDrawable o = new GradientDrawable();
            o.setShape(GradientDrawable.OVAL);
            o.setColor(0x14FFFFFF);
            v.setBackground(o);
            FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(dp(c[2]), dp(c[2]));
            lp.leftMargin = dp(c[0]);
            lp.topMargin = dp(c[1]);
            menu.addView(v, lp);
        }

        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.setVerticalScrollBarEnabled(false);
        scroll.setOverScrollMode(View.OVER_SCROLL_NEVER);
        menuList = new LinearLayout(this);
        menuList.setOrientation(LinearLayout.VERTICAL);
        menuList.setGravity(Gravity.CENTER_HORIZONTAL);
        final int pad = dp(20);
        menuList.setPadding(pad, pad, pad, pad);
        scroll.addView(menuList, new ScrollView.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));
        menu.addView(scroll, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT));
        menu.setOnApplyWindowInsetsListener(new View.OnApplyWindowInsetsListener() {
            @Override
            public WindowInsets onApplyWindowInsets(View v, WindowInsets insets) {
                menuList.setPadding(pad + insets.getSystemWindowInsetLeft(),
                        dp(8) + insets.getSystemWindowInsetTop(),
                        pad + insets.getSystemWindowInsetRight(),
                        pad + insets.getSystemWindowInsetBottom());
                return insets;
            }
        });
        menu.setVisibility(View.GONE);
        frame.addView(menu, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT));
    }

    private boolean hasGameInProgress() {
        if (gameOver) return false;
        for (int v : board.puzzle) if (v != 0) return true;
        return false;
    }

    private void populateMenu() {
        for (ValueAnimator va : menuLoops) va.cancel();
        menuLoops.clear();
        menuList.removeAllViews();
        Typeface black = Typeface.create("sans-serif-black", Typeface.NORMAL);
        Typeface medium = Typeface.create("sans-serif-medium", Typeface.NORMAL);
        List<View> animated = new ArrayList<>();

        // Fila superior con ajustes
        LinearLayout top = new LinearLayout(this);
        top.setOrientation(LinearLayout.HORIZONTAL);
        top.setGravity(Gravity.END);
        TextView gear = new TextView(this);
        gear.setText("⚙");
        gear.setTextSize(20);
        gear.setTextColor(Color.WHITE);
        gear.setGravity(Gravity.CENTER);
        GradientDrawable gbg = new GradientDrawable();
        gbg.setShape(GradientDrawable.OVAL);
        gbg.setColor(0x33FFFFFF);
        gear.setBackground(ripple(gbg, dp(22)));
        gear.setClickable(true);
        addPressEffect(gear);
        gear.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                sm.play(SoundManager.BUTTON);
                showSettings();
            }
        });
        top.addView(gear, new LinearLayout.LayoutParams(dp(44), dp(44)));
        menuList.addView(top, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));

        // Logo flotante
        final ImageView logo = new ImageView(this);
        logo.setImageResource(R.mipmap.ic_launcher);
        logo.setElevation(dp(10));
        menuList.addView(logo, new LinearLayout.LayoutParams(dp(104), dp(104)));
        ObjectAnimator floatAnim = ObjectAnimator.ofFloat(logo, "translationY", 0f, -dp(8));
        floatAnim.setDuration(1600);
        floatAnim.setRepeatCount(ValueAnimator.INFINITE);
        floatAnim.setRepeatMode(ValueAnimator.REVERSE);
        floatAnim.setInterpolator(new AccelerateDecelerateInterpolator());
        floatAnim.start();
        menuLoops.add(floatAnim);

        TextView title = new TextView(this);
        title.setText("SUDOKU");
        title.setTextSize(42);
        title.setLetterSpacing(0.2f);
        title.setTextColor(Color.WHITE);
        title.setTypeface(black);
        title.setShadowLayer(dp(8), 0, dp(3), 0x40000000);
        LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        tlp.topMargin = dp(10);
        menuList.addView(title, tlp);
        animated.add(title);

        TextView tag = new TextView(this);
        tag.setText("Entrena tu mente, una casilla a la vez");
        tag.setTextSize(14);
        tag.setTextColor(0xCCFFFFFF);
        tag.setTypeface(medium);
        menuList.addView(tag);
        animated.add(tag);

        // Continuar partida
        if (hasGameInProgress()) {
            LinearLayout cont = new LinearLayout(this);
            cont.setOrientation(LinearLayout.HORIZONTAL);
            cont.setGravity(Gravity.CENTER_VERTICAL);
            cont.setPadding(dp(18), dp(14), dp(14), dp(14));
            GradientDrawable cg = new GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT,
                    new int[]{0xFFFFE082, 0xFFFFC107});
            cg.setCornerRadius(dp(20));
            cont.setBackground(ripple(cg, dp(20)));
            cont.setElevation(dp(6));
            cont.setClickable(true);
            TextView play = new TextView(this);
            play.setText("▶");
            play.setTextSize(22);
            play.setTextColor(0xFF3E2723);
            cont.addView(play);
            LinearLayout ct = new LinearLayout(this);
            ct.setOrientation(LinearLayout.VERTICAL);
            ct.setPadding(dp(14), 0, 0, 0);
            TextView c1 = new TextView(this);
            c1.setText("Continuar partida");
            c1.setTextSize(18);
            c1.setTextColor(0xFF3E2723);
            c1.setTypeface(black);
            TextView c2 = new TextView(this);
            c2.setText(DIFF_NAMES[difficulty] + "  ·  ⏱ " + formatTime(elapsed)
                    + "  ·  ❌ " + mistakes + "/" + MAX_MISTAKES);
            c2.setTextSize(13);
            c2.setTextColor(0xCC3E2723);
            c2.setTypeface(medium);
            ct.addView(c1);
            ct.addView(c2);
            cont.addView(ct, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            addPressEffect(cont);
            cont.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    sm.play(SoundManager.BUTTON);
                    hideMenu();
                }
            });
            LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT);
            clp.topMargin = dp(24);
            menuList.addView(cont, clp);
            animated.add(cont);
        }

        TextView section = new TextView(this);
        section.setText(hasGameInProgress() ? "O EMPIEZA UNO NUEVO" : "ELIGE LA DIFICULTAD");
        section.setTextSize(12);
        section.setLetterSpacing(0.18f);
        section.setTextColor(0xCCFFFFFF);
        section.setTypeface(black);
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        slp.topMargin = dp(24);
        slp.bottomMargin = dp(4);
        menuList.addView(section, slp);
        animated.add(section);

        for (int i = 0; i < DIFF_NAMES.length; i++) {
            View row = makeDifficultyRow(i, black, medium);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.topMargin = dp(10);
            menuList.addView(row, lp);
            animated.add(row);
        }

        // Reglas
        TextView rules = new TextView(this);
        rules.setText("💡 Cada pista suma +" + HINT_PENALTY + " s a tu tiempo\n❌ Con " + MAX_MISTAKES
                + " errores la partida termina");
        rules.setTextSize(13);
        rules.setLineSpacing(dp(4), 1f);
        rules.setTextColor(Color.WHITE);
        rules.setTypeface(medium);
        rules.setGravity(Gravity.CENTER);
        rules.setPadding(dp(16), dp(12), dp(16), dp(12));
        rules.setBackground(WinDialog.rounded(0x26FFFFFF, dp(16)));
        LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        rlp.topMargin = dp(22);
        menuList.addView(rules, rlp);
        animated.add(rules);

        // Entrada escalonada
        logo.setScaleX(0.3f);
        logo.setScaleY(0.3f);
        logo.setAlpha(0f);
        logo.animate().scaleX(1f).scaleY(1f).alpha(1f).setDuration(600)
                .setInterpolator(new OvershootInterpolator(2.5f)).start();
        for (int i = 0; i < animated.size(); i++) {
            View v = animated.get(i);
            v.setAlpha(0f);
            v.setTranslationY(dp(28));
            v.animate().alpha(1f).translationY(0f).setStartDelay(120 + i * 55L).setDuration(380)
                    .setInterpolator(new OvershootInterpolator(1.2f)).start();
        }
    }

    private View makeDifficultyRow(final int i, Typeface black, Typeface medium) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(14), dp(13), dp(14), dp(13));
        row.setBackground(ripple(WinDialog.rounded(Color.WHITE, dp(20)), dp(20)));
        row.setElevation(dp(4));
        row.setClickable(true);

        TextView badge = new TextView(this);
        badge.setText(String.valueOf(i + 1));
        badge.setTextColor(Color.WHITE);
        badge.setTextSize(18);
        badge.setTypeface(black);
        badge.setGravity(Gravity.CENTER);
        GradientDrawable circle = new GradientDrawable(GradientDrawable.Orientation.TL_BR,
                new int[]{DIFF_COLORS[i], darken(DIFF_COLORS[i])});
        circle.setShape(GradientDrawable.OVAL);
        badge.setBackground(circle);
        row.addView(badge, new LinearLayout.LayoutParams(dp(44), dp(44)));

        LinearLayout texts = new LinearLayout(this);
        texts.setOrientation(LinearLayout.VERTICAL);
        texts.setPadding(dp(14), 0, dp(8), 0);
        LinearLayout nameRow = new LinearLayout(this);
        nameRow.setOrientation(LinearLayout.HORIZONTAL);
        nameRow.setGravity(Gravity.CENTER_VERTICAL);
        TextView name = new TextView(this);
        name.setText(DIFF_NAMES[i]);
        name.setTextSize(18);
        name.setTextColor(COLOR_TEXT);
        name.setTypeface(black);
        nameRow.addView(name);
        TextView bars = new TextView(this);
        StringBuilder sb = new StringBuilder();
        for (int k = 0; k < 4; k++) sb.append(k <= i ? "●" : "○");
        bars.setText(sb.toString());
        bars.setTextSize(10);
        bars.setLetterSpacing(0.2f);
        bars.setTextColor(DIFF_COLORS[i]);
        bars.setPadding(dp(8), 0, 0, 0);
        nameRow.addView(bars);
        texts.addView(nameRow);
        TextView desc = new TextView(this);
        long best = prefs.getLong("best_" + i, 0);
        desc.setText(DIFF_DESC[i] + (best > 0 ? "\n🏆 Récord: " + formatTime(best) : ""));
        desc.setTextSize(13);
        desc.setTextColor(COLOR_SUBTLE);
        desc.setTypeface(medium);
        texts.addView(desc);
        row.addView(texts, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        TextView go = new TextView(this);
        go.setText("JUGAR");
        go.setTextSize(12);
        go.setLetterSpacing(0.1f);
        go.setTextColor(Color.WHITE);
        go.setTypeface(black);
        go.setPadding(dp(12), dp(7), dp(12), dp(7));
        go.setBackground(WinDialog.rounded(DIFF_COLORS[i], dp(50)));
        row.addView(go);

        addPressEffect(row);
        row.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                newGame(i, true);
                hideMenu();
            }
        });
        return row;
    }

    private static int darken(int color) {
        int r = (int) (((color >> 16) & 0xFF) * 0.7f);
        int g = (int) (((color >> 8) & 0xFF) * 0.7f);
        int b = (int) ((color & 0xFF) * 0.7f);
        return 0xFF000000 | (r << 16) | (g << 8) | b;
    }

    private void showMenu(boolean animate) {
        populateMenu();
        menuVisible = true;
        setMenuBars(true);
        menu.animate().cancel();
        menu.setVisibility(View.VISIBLE);
        if (animate) {
            menu.setAlpha(0f);
            menu.setScaleX(1.04f);
            menu.setScaleY(1.04f);
            menu.animate().alpha(1f).scaleX(1f).scaleY(1f).setDuration(280).start();
        } else {
            menu.setAlpha(1f);
        }
        save();
    }

    private void hideMenu() {
        menuVisible = false;
        setMenuBars(false);
        for (ValueAnimator va : menuLoops) va.cancel();
        menuLoops.clear();
        menu.animate().cancel();
        menu.animate().alpha(0f).scaleX(1.04f).scaleY(1.04f).setDuration(240)
                .withEndAction(new Runnable() {
                    @Override
                    public void run() {
                        if (!menuVisible) menu.setVisibility(View.GONE);
                    }
                }).start();
    }

    /** Barras del sistema claras sobre el degradado del menú y oscuras sobre el juego. */
    @SuppressWarnings("deprecation")
    private void setMenuBars(boolean onMenu) {
        getWindow().setStatusBarColor(onMenu ? 0xFF3D5AFE : COLOR_BG);
        getWindow().setNavigationBarColor(onMenu ? 0xFF7B1FA2 : COLOR_BG);
        int flags = 0;
        if (!onMenu) {
            if (Build.VERSION.SDK_INT >= 23) flags |= View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR;
            if (Build.VERSION.SDK_INT >= 26) flags |= View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR;
        }
        getWindow().getDecorView().setSystemUiVisibility(flags);
    }

    private void showSettings() {
        LinearLayout card = dialogCard("Ajustes", null);
        final Dialog dialog = cardDialog(card);
        addSwitch(card, "🔊", "Efectos de sonido", sm.soundOn, new CompoundButton.OnCheckedChangeListener() {
            @Override
            public void onCheckedChanged(CompoundButton b, boolean on) {
                sm.soundOn = on;
                prefs.edit().putBoolean("sound", on).apply();
                sm.play(SoundManager.BUTTON);
            }
        });
        addSwitch(card, "🎵", "Música de fondo", sm.musicOn, new CompoundButton.OnCheckedChangeListener() {
            @Override
            public void onCheckedChanged(CompoundButton b, boolean on) {
                sm.musicOn = on;
                prefs.edit().putBoolean("music", on).apply();
                if (on) sm.startMusic();
                else sm.stopMusic();
                sm.play(SoundManager.BUTTON);
            }
        });
        addSwitch(card, "📳", "Vibración", sm.vibrationOn, new CompoundButton.OnCheckedChangeListener() {
            @Override
            public void onCheckedChanged(CompoundButton b, boolean on) {
                sm.vibrationOn = on;
                prefs.edit().putBoolean("vibration", on).apply();
                sm.vibrate(30, 160);
                sm.play(SoundManager.BUTTON);
            }
        });
        TextView close = makeButton("Listo", COLOR_PRIMARY, Color.WHITE, 16);
        close.setPadding(0, dp(13), 0, dp(13));
        close.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                sm.play(SoundManager.BUTTON);
                dialog.dismiss();
            }
        });
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = dp(16);
        card.addView(close, lp);
        dialog.show();
    }

    private void addSwitch(LinearLayout parent, String icon, String label, boolean checked,
                           CompoundButton.OnCheckedChangeListener l) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(14), dp(8), dp(10), dp(8));
        row.setBackground(WinDialog.rounded(0xFFF3F5FB, dp(16)));
        TextView ic = new TextView(this);
        ic.setText(icon);
        ic.setTextSize(20);
        row.addView(ic);
        TextView tv = new TextView(this);
        tv.setText(label);
        tv.setTextSize(16);
        tv.setTextColor(COLOR_TEXT);
        tv.setTypeface(Typeface.DEFAULT_BOLD);
        tv.setPadding(dp(12), 0, 0, 0);
        row.addView(tv, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        Switch sw = new Switch(this);
        sw.setChecked(checked);
        sw.setOnCheckedChangeListener(l);
        row.addView(sw);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = dp(10);
        parent.addView(row, lp);
    }

    // ------------------------------------------------------------------ lógica de juego

    @Override
    public void onCellSelected(int index) {
        sm.play(SoundManager.TAP);
        sm.vibrate(6, 40);
    }

    private void newGame(final int diff, final boolean withSound) {
        if (generating) return;
        generating = true;
        difficulty = diff;
        updateInfo();
        if (withSound) {
            sm.play(SoundManager.NEWGAME);
            sm.vibrate(20, 90);
        }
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
                        board.animateReveal();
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

    private boolean isSolved(int idx) {
        return board.board[idx] != 0 && board.board[idx] == board.solution[idx];
    }

    /** Comprueba si la fila, columna o bloque de la celda han quedado completos y lanza el efecto. */
    private boolean celebrateGroups(int s) {
        int r = s / 9, c = s % 9, br = (r / 3) * 3, bc = (c / 3) * 3;
        int[] row = new int[9], col = new int[9], box = new int[9];
        boolean rowOk = true, colOk = true, boxOk = true;
        for (int i = 0; i < 9; i++) {
            row[i] = r * 9 + i;
            col[i] = i * 9 + c;
            box[i] = (br + i / 3) * 9 + bc + i % 3;
            rowOk &= isSolved(row[i]);
            colOk &= isSolved(col[i]);
            boxOk &= isSolved(box[i]);
        }
        if (rowOk) board.animateGlow(s, row, SudokuView.GLOW_LINE);
        if (colOk) board.animateGlow(s, col, SudokuView.GLOW_LINE);
        if (boxOk) board.animateGlow(s, box, SudokuView.GLOW_LINE);
        return rowOk || colOk || boxOk;
    }

    private void inputNumber(int n) {
        int s = board.selected;
        if (gameOver || generating) return;
        if (s < 0 || isLocked(s)) {
            sm.play(SoundManager.TAP, 0.7f);
            return;
        }
        List<Integer> rec = new ArrayList<>();
        if (notesMode) {
            if (board.board[s] != 0) return;
            record(rec, s);
            board.notes[s] ^= (1 << n);
            sm.play(SoundManager.NOTE);
            sm.vibrate(8, 50);
        } else {
            record(rec, s);
            if (board.board[s] == n) {
                board.board[s] = 0;
                sm.play(SoundManager.ERASE);
            } else {
                board.board[s] = n;
                board.notes[s] = 0;
                if (n != board.solution[s]) {
                    mistakes++;
                    board.animateError(s);
                    flashMistakes();
                    if (mistakes >= MAX_MISTAKES) {
                        pushUndo(rec);
                        refresh(true);
                        loseGame(s);
                        return;
                    }
                    sm.play(SoundManager.ERROR);
                    sm.vibratePattern(new long[]{0, 45, 70, 60}, new int[]{0, 200, 0, 255});
                    if (mistakes == MAX_MISTAKES - 1) {
                        floatLabel(tvMistakes, "⚠ Un error más y pierdes", COLOR_ERROR, Gravity.CENTER);
                    }
                } else {
                    clearPeerNotes(rec, s, n);
                    board.animatePlace(s);
                    if (!isWin() && celebrateGroups(s)) {
                        sm.play(SoundManager.COMPLETE);
                        sm.vibratePattern(new long[]{0, 25, 60, 25, 60, 40}, new int[]{0, 120, 0, 160, 0, 220});
                    } else {
                        sm.playNumber(n);
                        sm.vibrate(12, 80);
                    }
                }
            }
        }
        pushUndo(rec);
        refresh(true);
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
        sm.play(SoundManager.ERASE);
        sm.vibrate(10, 60);
        refresh();
    }

    private void undoMove() {
        if (gameOver || generating) return;
        if (undo.isEmpty()) {
            sm.play(SoundManager.TAP, 0.7f);
            return;
        }
        int[] a = undo.pop();
        for (int i = a.length - 3; i >= 0; i -= 3) {
            board.board[a[i]] = a[i + 1];
            board.notes[a[i]] = a[i + 2];
        }
        board.selected = a[0];
        if (board.board[a[0]] != 0) board.animatePlace(a[0]);
        sm.play(SoundManager.UNDO);
        sm.vibrate(10, 60);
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
        elapsed += HINT_PENALTY;
        pushUndo(rec);
        board.animateHint(s);
        sm.play(SoundManager.HINT);
        sm.vibrate(25, 120);
        flashPenalty();
        if (!isWin()) celebrateGroups(s);
        refresh(true);
        checkWin();
    }

    private boolean isWin() {
        for (int i = 0; i < 81; i++) {
            if (board.board[i] != board.solution[i]) return false;
        }
        return true;
    }

    private void checkWin() {
        if (!isWin()) return;
        gameOver = true;
        board.selected = -1;
        board.animateWin();

        String key = "best_" + difficulty;
        long best = prefs.getLong(key, 0);
        final boolean newRecord = best == 0 || elapsed < best;
        if (newRecord) {
            best = elapsed;
            prefs.edit().putLong(key, best).apply();
        }
        save();

        sm.play(SoundManager.WIN);
        sm.vibratePattern(new long[]{0, 40, 80, 40, 80, 120}, new int[]{0, 150, 0, 200, 0, 255});
        confetti.burst();

        final long bestFinal = best;
        handler.postDelayed(new Runnable() {
            @Override
            public void run() {
                if (isFinishing()) return;
                WinDialog.show(MainActivity.this, sm, DIFF_NAMES[difficulty], elapsed, mistakes, hints,
                        bestFinal, newRecord, new WinDialog.Callback() {
                            @Override
                            public void onNewGame() {
                                showMenu(true);
                            }

                            @Override
                            public void onShare() {
                                shareResult(newRecord);
                            }
                        });
            }
        }, 1300);
    }

    /** Fin de partida por alcanzar el máximo de errores. */
    private void loseGame(int lastCell) {
        gameOver = true;
        board.selected = -1;
        board.animateLose(lastCell);
        save();

        sm.play(SoundManager.GAMEOVER);
        sm.vibratePattern(new long[]{0, 80, 90, 80, 90, 300}, new int[]{0, 255, 0, 200, 0, 255});
        float d = getResources().getDisplayMetrics().density;
        ObjectAnimator shake = ObjectAnimator.ofFloat(board, "translationX",
                0, -16 * d, 16 * d, -12 * d, 12 * d, -6 * d, 6 * d, 0);
        shake.setDuration(600);
        shake.start();

        int solved = 0, empty = 0;
        for (int i = 0; i < 81; i++) {
            if (board.puzzle[i] != 0) continue;
            empty++;
            if (isSolved(i)) solved++;
        }
        final int progress = empty == 0 ? 100 : Math.round(100f * solved / empty);

        handler.postDelayed(new Runnable() {
            @Override
            public void run() {
                if (isFinishing()) return;
                WinDialog.showGameOver(MainActivity.this, sm, DIFF_NAMES[difficulty], elapsed, progress, hints,
                        new WinDialog.LoseCallback() {
                            @Override
                            public void onRetry() {
                                retrySamePuzzle();
                            }

                            @Override
                            public void onShowSolution() {
                                revealSolution();
                            }

                            @Override
                            public void onMenu() {
                                showMenu(true);
                            }
                        });
            }
        }, 1400);
    }

    /** Vuelve a empezar el mismo sudoku desde cero. */
    private void retrySamePuzzle() {
        board.board = board.puzzle.clone();
        board.notes = new int[81];
        board.selected = -1;
        elapsed = 0;
        mistakes = 0;
        hints = 0;
        undo.clear();
        gameOver = false;
        notesMode = false;
        updateNotesButton();
        refresh();
        board.animateReveal();
        sm.play(SoundManager.NEWGAME);
        sm.vibrate(20, 90);
        save();
    }

    /** Muestra la solución completa con una onda naranja sobre las casillas que faltaban. */
    private void revealSolution() {
        List<Integer> missing = new ArrayList<>();
        for (int i = 0; i < 81; i++) {
            if (!isSolved(i)) {
                missing.add(i);
                board.board[i] = board.solution[i];
                board.notes[i] = 0;
            }
        }
        int[] cells = new int[missing.size()];
        for (int i = 0; i < cells.length; i++) {
            cells[i] = missing.get(i);
            board.animatePlace(cells[i]);
        }
        board.animateGlow(40, cells, SudokuView.GLOW_REVEAL);
        sm.play(SoundManager.HINT);
        refresh(true);
        save();
    }

    private void shareResult(boolean newRecord) {
        int stars = WinDialog.stars(mistakes, hints);
        String starText = new String(new char[stars]).replace("\0", "⭐");
        String text = "🧩 ¡He completado un Sudoku " + DIFF_NAMES[difficulty].toLowerCase(Locale.ROOT)
                + " en " + formatTime(elapsed) + "! " + starText
                + "\nErrores: " + mistakes + "/" + MAX_MISTAKES + " · Pistas: " + hints
                + (hints > 0 ? " (+" + hints * HINT_PENALTY + " s)" : "")
                + (newRecord ? "\n🏆 ¡Nuevo récord personal!" : "")
                + "\n¿Puedes superarlo?";
        Intent send = new Intent(Intent.ACTION_SEND);
        send.putExtra(Intent.EXTRA_TEXT, text);
        try {
            File img = ShareCard.render(this, board.puzzle, board.solution, DIFF_NAMES[difficulty],
                    formatTime(elapsed), mistakes, hints, stars, newRecord);
            Uri uri = ShareProvider.uriFor(img.getName());
            send.setType("image/png");
            send.putExtra(Intent.EXTRA_STREAM, uri);
            send.setClipData(ClipData.newRawUri("", uri));
            send.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        } catch (Exception e) {
            send.setType("text/plain");
        }
        try {
            startActivity(Intent.createChooser(send, "Compartir resultado"));
        } catch (Exception e) {
            Toast.makeText(this, "No hay apps para compartir", Toast.LENGTH_SHORT).show();
        }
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
