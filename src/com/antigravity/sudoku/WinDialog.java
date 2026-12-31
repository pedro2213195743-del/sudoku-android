package com.antigravity.sudoku;

import android.animation.ObjectAnimator;
import android.animation.ValueAnimator;
import android.app.Activity;
import android.app.Dialog;
import android.content.DialogInterface;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.animation.AccelerateDecelerateInterpolator;
import android.view.animation.DecelerateInterpolator;
import android.view.animation.OvershootInterpolator;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Tarjeta de victoria animada: cabecera con degradado, trofeo, estrellas,
 * estadísticas con contador y botones de acción.
 */
public final class WinDialog {

    public interface Callback {
        void onNewGame();

        void onShare();
    }

    private WinDialog() {
    }

    /** Calcula 1-3 estrellas según errores y pistas. */
    public static int stars(int mistakes, int hints) {
        int penalty = mistakes + hints;
        if (penalty == 0) return 3;
        if (penalty <= 3) return 2;
        return 1;
    }

    public static Dialog show(final Activity a, final SoundManager sm, String difficulty, final long elapsed,
                              final int mistakes, final int hints, long best, boolean record,
                              final Callback cb) {
        final float d = a.getResources().getDisplayMetrics().density;
        final List<ValueAnimator> loops = new ArrayList<>();
        final int stars = stars(mistakes, hints);
        Typeface black = Typeface.create("sans-serif-black", Typeface.NORMAL);
        Typeface medium = Typeface.create("sans-serif-medium", Typeface.NORMAL);

        final Dialog dialog = new Dialog(a);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);

        FrameLayout wrapper = new FrameLayout(a);
        wrapper.setPadding(px(d, 22), px(d, 24), px(d, 22), px(d, 24));

        final LinearLayout card = new LinearLayout(a);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackground(rounded(Color.WHITE, 30 * d));
        card.setClipToOutline(true);
        card.setElevation(16 * d);
        wrapper.addView(card, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.CENTER));

        // ---------------------------------------------------------------- cabecera
        LinearLayout header = new LinearLayout(a);
        header.setOrientation(LinearLayout.VERTICAL);
        header.setGravity(Gravity.CENTER_HORIZONTAL);
        header.setPadding(px(d, 20), px(d, 26), px(d, 20), px(d, 22));
        GradientDrawable hg = new GradientDrawable(GradientDrawable.Orientation.TL_BR,
                new int[]{0xFF3D5AFE, 0xFF651FFF, 0xFF8E24AA});
        header.setBackground(hg);
        card.addView(header, matchWrap());

        final TextView trophy = text(a, "🏆", 62, Color.WHITE, Typeface.DEFAULT);
        trophy.setGravity(Gravity.CENTER);
        header.addView(trophy, wrap());

        TextView title = text(a, "¡Sudoku completado!", 25, Color.WHITE, black);
        title.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams tlp = wrap();
        tlp.topMargin = px(d, 4);
        header.addView(title, tlp);

        TextView chip = text(a, "NIVEL " + difficulty.toUpperCase(Locale.ROOT), 12, Color.WHITE, medium);
        chip.setLetterSpacing(0.15f);
        chip.setPadding(px(d, 14), px(d, 5), px(d, 14), px(d, 5));
        chip.setBackground(rounded(0x33FFFFFF, 50 * d));
        LinearLayout.LayoutParams clp = wrap();
        clp.topMargin = px(d, 10);
        header.addView(chip, clp);

        LinearLayout starRow = new LinearLayout(a);
        starRow.setOrientation(LinearLayout.HORIZONTAL);
        starRow.setGravity(Gravity.CENTER);
        final TextView[] starViews = new TextView[3];
        for (int i = 0; i < 3; i++) {
            TextView s = text(a, "★", i == 1 ? 50 : 40, i < stars ? 0xFFFFD54F : 0x40FFFFFF, Typeface.DEFAULT_BOLD);
            s.setShadowLayer(i < stars ? 14 * d : 0, 0, 0, 0xAAFFC107);
            s.setPadding(px(d, 6), 0, px(d, 6), 0);
            s.setScaleX(0f);
            s.setScaleY(0f);
            if (i != 1) s.setTranslationY(6 * d);
            starViews[i] = s;
            starRow.addView(s, wrap());
        }
        LinearLayout.LayoutParams slp = wrap();
        slp.topMargin = px(d, 8);
        header.addView(starRow, slp);

        final TextView badge;
        if (record) {
            badge = text(a, "🏆  ¡NUEVO RÉCORD!", 13, 0xFF3E2723, black);
            badge.setLetterSpacing(0.08f);
            badge.setPadding(px(d, 16), px(d, 7), px(d, 16), px(d, 7));
            GradientDrawable bg = new GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT,
                    new int[]{0xFFFFE082, 0xFFFFC107});
            bg.setCornerRadius(50 * d);
            badge.setBackground(bg);
        } else {
            badge = text(a, "Mejor tiempo: " + MainActivity.formatTime(best), 14, 0xDDFFFFFF, medium);
        }
        LinearLayout.LayoutParams blp = wrap();
        blp.topMargin = px(d, 10);
        header.addView(badge, blp);

        // ---------------------------------------------------------------- cuerpo
        LinearLayout body = new LinearLayout(a);
        body.setOrientation(LinearLayout.VERTICAL);
        body.setPadding(px(d, 18), px(d, 18), px(d, 18), px(d, 18));
        card.addView(body, matchWrap());

        LinearLayout tiles = new LinearLayout(a);
        tiles.setOrientation(LinearLayout.HORIZONTAL);
        final TextView tvTime = addTile(a, tiles, d, "⏱", "Tiempo", black, medium);
        final TextView tvMist = addTile(a, tiles, d, "❌", "Errores", black, medium);
        final TextView tvHint = addTile(a, tiles, d, "💡", "Pistas", black, medium);
        body.addView(tiles, matchWrap());

        String[] msgs = {"¡Completado! Sigue practicando para ganar más estrellas.",
                "¡Muy bien hecho! Estás a un paso de la perfección.",
                "¡Perfecto! Sin errores y sin pistas. Eres un maestro."};
        TextView msg = text(a, msgs[stars - 1], 14, 0xFF5C6BC0, medium);
        msg.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams mlp = matchWrap();
        mlp.topMargin = px(d, 14);
        body.addView(msg, mlp);

        if (hints > 0) {
            TextView pen = text(a, "⏱ El tiempo incluye +" + (hints * MainActivity.HINT_PENALTY)
                    + " s de penalización por " + hints + (hints == 1 ? " pista" : " pistas"), 13, 0xFFE65100, medium);
            pen.setGravity(Gravity.CENTER);
            pen.setPadding(px(d, 12), px(d, 7), px(d, 12), px(d, 7));
            pen.setBackground(rounded(0xFFFFF3E0, 12 * d));
            LinearLayout.LayoutParams plp = matchWrap();
            plp.topMargin = px(d, 10);
            body.addView(pen, plp);
        }

        TextView btnNew = text(a, "▶  Nuevo juego", 17, Color.WHITE, black);
        btnNew.setGravity(Gravity.CENTER);
        btnNew.setPadding(0, px(d, 15), 0, px(d, 15));
        GradientDrawable ng = new GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT,
                new int[]{0xFF3D5AFE, 0xFF7C4DFF});
        ng.setCornerRadius(50 * d);
        btnNew.setBackground(MainActivity.ripple(ng, 50 * d));
        btnNew.setElevation(4 * d);
        LinearLayout.LayoutParams nlp = matchWrap();
        nlp.topMargin = px(d, 18);
        body.addView(btnNew, nlp);

        LinearLayout row = new LinearLayout(a);
        row.setOrientation(LinearLayout.HORIZONTAL);
        TextView btnShare = text(a, "↗  Compartir", 15, 0xFF3D5AFE, black);
        btnShare.setGravity(Gravity.CENTER);
        btnShare.setPadding(0, px(d, 12), 0, px(d, 12));
        GradientDrawable sg = rounded(Color.WHITE, 50 * d);
        sg.setStroke(px(d, 2), 0xFF3D5AFE);
        btnShare.setBackground(MainActivity.ripple(sg, 50 * d));
        TextView btnClose = text(a, "Cerrar", 15, 0xFF5C6BC0, black);
        btnClose.setGravity(Gravity.CENTER);
        btnClose.setPadding(0, px(d, 12), 0, px(d, 12));
        btnClose.setBackground(MainActivity.ripple(rounded(0xFFEEF0FA, 50 * d), 50 * d));
        LinearLayout.LayoutParams l1 = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        l1.rightMargin = px(d, 6);
        LinearLayout.LayoutParams l2 = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        l2.leftMargin = px(d, 6);
        row.addView(btnShare, l1);
        row.addView(btnClose, l2);
        LinearLayout.LayoutParams rlp = matchWrap();
        rlp.topMargin = px(d, 10);
        body.addView(row, rlp);

        MainActivity.addPressEffect(btnNew);
        MainActivity.addPressEffect(btnShare);
        MainActivity.addPressEffect(btnClose);

        btnNew.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                sm.play(SoundManager.BUTTON);
                dialog.dismiss();
                cb.onNewGame();
            }
        });
        btnShare.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                sm.play(SoundManager.BUTTON);
                cb.onShare();
            }
        });
        btnClose.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                sm.play(SoundManager.BUTTON);
                dialog.dismiss();
            }
        });

        dialog.setContentView(wrapper);
        Window w = dialog.getWindow();
        if (w != null) {
            w.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            w.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            w.setDimAmount(0.55f);
        }
        dialog.setOnDismissListener(new DialogInterface.OnDismissListener() {
            @Override
            public void onDismiss(DialogInterface di) {
                for (ValueAnimator va : loops) va.cancel();
            }
        });

        // ---------------------------------------------------------------- animaciones
        card.setAlpha(0f);
        card.setScaleX(0.7f);
        card.setScaleY(0.7f);
        card.setTranslationY(40 * d);
        card.animate().alpha(1f).scaleX(1f).scaleY(1f).translationY(0f)
                .setDuration(480).setInterpolator(new OvershootInterpolator(1.3f)).start();

        trophy.setScaleX(0f);
        trophy.setScaleY(0f);
        trophy.setRotation(-35f);
        trophy.animate().scaleX(1f).scaleY(1f).rotation(0f).setStartDelay(180).setDuration(600)
                .setInterpolator(new OvershootInterpolator(3f))
                .withEndAction(new Runnable() {
                    @Override
                    public void run() {
                        ObjectAnimator f = ObjectAnimator.ofFloat(trophy, "translationY", 0f, -7 * d);
                        f.setDuration(1300);
                        f.setRepeatCount(ValueAnimator.INFINITE);
                        f.setRepeatMode(ValueAnimator.REVERSE);
                        f.setInterpolator(new AccelerateDecelerateInterpolator());
                        f.start();
                        loops.add(f);
                    }
                }).start();

        for (int i = 0; i < 3; i++) {
            final int idx = i;
            starViews[i].animate().scaleX(1f).scaleY(1f).setStartDelay(520 + i * 230L).setDuration(420)
                    .setInterpolator(new OvershootInterpolator(4f))
                    .withStartAction(new Runnable() {
                        @Override
                        public void run() {
                            if (idx < stars) {
                                sm.play(SoundManager.PLACE, (float) Math.pow(2, (7 + idx * 5) / 12.0));
                                sm.vibrate(18, 120);
                            }
                        }
                    }).start();
        }

        if (record) {
            ObjectAnimator px = ObjectAnimator.ofFloat(badge, "scaleX", 1f, 1.08f);
            ObjectAnimator py = ObjectAnimator.ofFloat(badge, "scaleY", 1f, 1.08f);
            for (ObjectAnimator o : new ObjectAnimator[]{px, py}) {
                o.setDuration(700);
                o.setRepeatCount(ValueAnimator.INFINITE);
                o.setRepeatMode(ValueAnimator.REVERSE);
                o.setStartDelay(1300);
                o.start();
                loops.add(o);
            }
        }
        badge.setAlpha(0f);
        badge.animate().alpha(1f).setStartDelay(1250).setDuration(400).start();

        View[] tileViews = {(View) tvTime.getParent(), (View) tvMist.getParent(), (View) tvHint.getParent()};
        for (int i = 0; i < 3; i++) {
            View t = tileViews[i];
            t.setAlpha(0f);
            t.setTranslationY(24 * d);
            t.animate().alpha(1f).translationY(0f).setStartDelay(380 + i * 90L).setDuration(380)
                    .setInterpolator(new DecelerateInterpolator()).start();
        }

        ValueAnimator count = ValueAnimator.ofFloat(0f, 1f);
        count.setDuration(1100);
        count.setStartDelay(450);
        count.setInterpolator(new DecelerateInterpolator(1.5f));
        count.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
            @Override
            public void onAnimationUpdate(ValueAnimator va) {
                float f = (float) va.getAnimatedValue();
                tvTime.setText(MainActivity.formatTime(Math.round(elapsed * f)));
                tvMist.setText(String.valueOf(Math.round(mistakes * f)));
                tvHint.setText(String.valueOf(Math.round(hints * f)));
            }
        });
        tvTime.setText(MainActivity.formatTime(0));
        tvMist.setText("0");
        tvHint.setText("0");
        count.start();
        loops.add(count);

        dialog.show();
        return dialog;
    }

    // ---------------------------------------------------------------- fin de partida

    public interface LoseCallback {
        void onRetry();

        void onShowSolution();

        void onMenu();
    }

    public static Dialog showGameOver(final Activity a, final SoundManager sm, String difficulty, long elapsed,
                                      int progress, int hints, final LoseCallback cb) {
        final float d = a.getResources().getDisplayMetrics().density;
        final List<ValueAnimator> loops = new ArrayList<>();
        Typeface black = Typeface.create("sans-serif-black", Typeface.NORMAL);
        Typeface medium = Typeface.create("sans-serif-medium", Typeface.NORMAL);

        final Dialog dialog = new Dialog(a);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
        dialog.setCancelable(false);

        FrameLayout wrapper = new FrameLayout(a);
        wrapper.setPadding(px(d, 22), px(d, 24), px(d, 22), px(d, 24));
        final LinearLayout card = new LinearLayout(a);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackground(rounded(Color.WHITE, 30 * d));
        card.setClipToOutline(true);
        card.setElevation(16 * d);
        wrapper.addView(card, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.CENTER));

        // Cabecera
        LinearLayout header = new LinearLayout(a);
        header.setOrientation(LinearLayout.VERTICAL);
        header.setGravity(Gravity.CENTER_HORIZONTAL);
        header.setPadding(px(d, 20), px(d, 26), px(d, 20), px(d, 22));
        header.setBackground(new GradientDrawable(GradientDrawable.Orientation.TL_BR,
                new int[]{0xFFE53935, 0xFFB71C1C, 0xFF6A1B9A}));
        card.addView(header, matchWrap());

        final TextView heart = text(a, "💔", 60, Color.WHITE, Typeface.DEFAULT);
        header.addView(heart, wrap());
        TextView title = text(a, "Juego terminado", 25, Color.WHITE, black);
        LinearLayout.LayoutParams tlp = wrap();
        tlp.topMargin = px(d, 4);
        header.addView(title, tlp);
        TextView sub = text(a, "Has llegado a " + MainActivity.MAX_MISTAKES + " errores", 15, 0xDDFFFFFF, medium);
        header.addView(sub, wrap());

        LinearLayout lives = new LinearLayout(a);
        lives.setOrientation(LinearLayout.HORIZONTAL);
        lives.setGravity(Gravity.CENTER);
        final TextView[] crosses = new TextView[MainActivity.MAX_MISTAKES];
        for (int i = 0; i < crosses.length; i++) {
            TextView x = text(a, "✕", 22, Color.WHITE, Typeface.DEFAULT_BOLD);
            x.setGravity(Gravity.CENTER);
            GradientDrawable circle = new GradientDrawable();
            circle.setShape(GradientDrawable.OVAL);
            circle.setColor(0x33FFFFFF);
            x.setBackground(circle);
            x.setScaleX(0f);
            x.setScaleY(0f);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(px(d, 36), px(d, 36));
            lp.setMargins(px(d, 4), 0, px(d, 4), 0);
            lives.addView(x, lp);
            crosses[i] = x;
        }
        LinearLayout.LayoutParams llp = wrap();
        llp.topMargin = px(d, 12);
        header.addView(lives, llp);

        TextView chip = text(a, "NIVEL " + difficulty.toUpperCase(Locale.ROOT), 12, Color.WHITE, medium);
        chip.setLetterSpacing(0.15f);
        chip.setPadding(px(d, 14), px(d, 5), px(d, 14), px(d, 5));
        chip.setBackground(rounded(0x33FFFFFF, 50 * d));
        LinearLayout.LayoutParams clp = wrap();
        clp.topMargin = px(d, 12);
        header.addView(chip, clp);

        // Cuerpo
        LinearLayout body = new LinearLayout(a);
        body.setOrientation(LinearLayout.VERTICAL);
        body.setPadding(px(d, 18), px(d, 18), px(d, 18), px(d, 18));
        card.addView(body, matchWrap());

        LinearLayout tiles = new LinearLayout(a);
        tiles.setOrientation(LinearLayout.HORIZONTAL);
        TextView tvTime = addTile(a, tiles, d, "⏱", "Tiempo", black, medium);
        TextView tvProg = addTile(a, tiles, d, "📊", "Progreso", black, medium);
        TextView tvHint = addTile(a, tiles, d, "💡", "Pistas", black, medium);
        tvTime.setText(MainActivity.formatTime(elapsed));
        tvProg.setText(progress + "%");
        tvHint.setText(String.valueOf(hints));
        body.addView(tiles, matchWrap());

        TextView msg = text(a, progress >= 80 ? "¡Estuviste muy cerca! Inténtalo otra vez."
                : "¡No te rindas! Cada partida te hace mejor.", 14, 0xFF5C6BC0, medium);
        msg.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams mlp = matchWrap();
        mlp.topMargin = px(d, 14);
        body.addView(msg, mlp);

        TextView btnRetry = text(a, "↻  Reintentar este sudoku", 17, Color.WHITE, black);
        btnRetry.setGravity(Gravity.CENTER);
        btnRetry.setPadding(0, px(d, 15), 0, px(d, 15));
        GradientDrawable rg = new GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT,
                new int[]{0xFF3D5AFE, 0xFF7C4DFF});
        rg.setCornerRadius(50 * d);
        btnRetry.setBackground(MainActivity.ripple(rg, 50 * d));
        btnRetry.setElevation(4 * d);
        LinearLayout.LayoutParams rlp = matchWrap();
        rlp.topMargin = px(d, 18);
        body.addView(btnRetry, rlp);

        LinearLayout row = new LinearLayout(a);
        row.setOrientation(LinearLayout.HORIZONTAL);
        TextView btnSol = text(a, "👁  Ver solución", 15, 0xFF3D5AFE, black);
        btnSol.setGravity(Gravity.CENTER);
        btnSol.setPadding(0, px(d, 12), 0, px(d, 12));
        GradientDrawable sg = rounded(Color.WHITE, 50 * d);
        sg.setStroke(px(d, 2), 0xFF3D5AFE);
        btnSol.setBackground(MainActivity.ripple(sg, 50 * d));
        TextView btnMenu = text(a, "☰  Menú", 15, 0xFF5C6BC0, black);
        btnMenu.setGravity(Gravity.CENTER);
        btnMenu.setPadding(0, px(d, 12), 0, px(d, 12));
        btnMenu.setBackground(MainActivity.ripple(rounded(0xFFEEF0FA, 50 * d), 50 * d));
        LinearLayout.LayoutParams l1 = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        l1.rightMargin = px(d, 6);
        LinearLayout.LayoutParams l2 = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        l2.leftMargin = px(d, 6);
        row.addView(btnSol, l1);
        row.addView(btnMenu, l2);
        LinearLayout.LayoutParams rowLp = matchWrap();
        rowLp.topMargin = px(d, 10);
        body.addView(row, rowLp);

        MainActivity.addPressEffect(btnRetry);
        MainActivity.addPressEffect(btnSol);
        MainActivity.addPressEffect(btnMenu);
        btnRetry.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                dialog.dismiss();
                cb.onRetry();
            }
        });
        btnSol.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                sm.play(SoundManager.BUTTON);
                dialog.dismiss();
                cb.onShowSolution();
            }
        });
        btnMenu.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                sm.play(SoundManager.BUTTON);
                dialog.dismiss();
                cb.onMenu();
            }
        });

        dialog.setContentView(wrapper);
        Window w = dialog.getWindow();
        if (w != null) {
            w.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            w.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            w.setDimAmount(0.6f);
        }
        dialog.setOnDismissListener(new DialogInterface.OnDismissListener() {
            @Override
            public void onDismiss(DialogInterface di) {
                for (ValueAnimator va : loops) va.cancel();
            }
        });

        // Animaciones: caída de la tarjeta, corazón que late y cruces que aparecen una a una
        card.setAlpha(0f);
        card.setTranslationY(-60 * d);
        card.animate().alpha(1f).translationY(0f).setDuration(520)
                .setInterpolator(new OvershootInterpolator(1.1f)).start();

        heart.setScaleX(0f);
        heart.setScaleY(0f);
        heart.animate().scaleX(1f).scaleY(1f).setStartDelay(200).setDuration(500)
                .setInterpolator(new OvershootInterpolator(3f))
                .withEndAction(new Runnable() {
                    @Override
                    public void run() {
                        ObjectAnimator sx = ObjectAnimator.ofFloat(heart, "scaleX", 1f, 0.9f);
                        ObjectAnimator sy = ObjectAnimator.ofFloat(heart, "scaleY", 1f, 0.9f);
                        for (ObjectAnimator o : new ObjectAnimator[]{sx, sy}) {
                            o.setDuration(900);
                            o.setRepeatCount(ValueAnimator.INFINITE);
                            o.setRepeatMode(ValueAnimator.REVERSE);
                            o.setInterpolator(new AccelerateDecelerateInterpolator());
                            o.start();
                            loops.add(o);
                        }
                    }
                }).start();

        for (int i = 0; i < crosses.length; i++) {
            final TextView x = crosses[i];
            x.animate().scaleX(1f).scaleY(1f).setStartDelay(450 + i * 120L).setDuration(300)
                    .setInterpolator(new OvershootInterpolator(4f))
                    .withStartAction(new Runnable() {
                        @Override
                        public void run() {
                            GradientDrawable c = new GradientDrawable();
                            c.setShape(GradientDrawable.OVAL);
                            c.setColor(0xFFFF5252);
                            x.setBackground(c);
                            sm.play(SoundManager.TAP, 0.6f);
                        }
                    }).start();
        }

        dialog.show();
        return dialog;
    }

    // ---------------------------------------------------------------- utilidades

    private static TextView addTile(Activity a, LinearLayout parent, float d, String icon, String label,
                                    Typeface black, Typeface medium) {
        LinearLayout tile = new LinearLayout(a);
        tile.setOrientation(LinearLayout.VERTICAL);
        tile.setGravity(Gravity.CENTER);
        tile.setPadding(px(d, 4), px(d, 12), px(d, 4), px(d, 12));
        tile.setBackground(rounded(0xFFF3F5FB, 18 * d));
        TextView ic = text(a, icon, 18, Color.BLACK, Typeface.DEFAULT);
        TextView value = text(a, "", 22, 0xFF1A237E, black);
        TextView lb = text(a, label, 12, 0xFF7986CB, medium);
        tile.addView(ic, wrap());
        tile.addView(value, wrap());
        tile.addView(lb, wrap());
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        lp.setMargins(px(d, 4), 0, px(d, 4), 0);
        parent.addView(tile, lp);
        return value;
    }

    private static TextView text(Activity a, String s, float sp, int color, Typeface tf) {
        TextView t = new TextView(a);
        t.setText(s);
        t.setTextSize(sp);
        t.setTextColor(color);
        t.setTypeface(tf);
        return t;
    }

    static GradientDrawable rounded(int color, float radius) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(color);
        g.setCornerRadius(radius);
        return g;
    }

    private static int px(float density, float dp) {
        return Math.round(dp * density);
    }

    private static LinearLayout.LayoutParams wrap() {
        return new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
    }

    private static LinearLayout.LayoutParams matchWrap() {
        return new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
    }
}
