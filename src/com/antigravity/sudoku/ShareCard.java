package com.antigravity.sudoku;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;

import java.io.File;
import java.io.FileOutputStream;

/**
 * Dibuja la imagen del resultado que se comparte (1080x1440): degradado, estrellas,
 * tablero resuelto en miniatura y estadísticas.
 */
public final class ShareCard {

    private ShareCard() {
    }

    public static File render(Context ctx, int[] puzzle, int[] solution, String difficulty,
                              String time, int mistakes, int hints, int stars, boolean record) throws Exception {
        final int W = 1080, H = 1440;
        Bitmap bmp = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(bmp);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);

        // Fondo degradado con círculos decorativos
        p.setShader(new LinearGradient(0, 0, W, H, new int[]{0xFF3D5AFE, 0xFF651FFF, 0xFF8E24AA},
                null, Shader.TileMode.CLAMP));
        c.drawRect(0, 0, W, H, p);
        p.setShader(null);
        p.setColor(0x14FFFFFF);
        c.drawCircle(W * 0.92f, H * 0.08f, 260, p);
        c.drawCircle(W * 0.05f, H * 0.42f, 180, p);
        c.drawCircle(W * 0.85f, H * 0.95f, 300, p);

        Typeface black = Typeface.create("sans-serif-black", Typeface.NORMAL);
        Typeface medium = Typeface.create("sans-serif-medium", Typeface.NORMAL);

        // Cabecera
        p.setTextAlign(Paint.Align.CENTER);
        p.setColor(0xFFFFFFFF);
        p.setTypeface(black);
        p.setTextSize(64);
        p.setLetterSpacing(0.25f);
        c.drawText("SUDOKU", W / 2f, 130, p);
        p.setLetterSpacing(0f);
        p.setTypeface(medium);
        p.setTextSize(44);
        p.setColor(0xDDFFFFFF);
        c.drawText((record ? "🏆 ¡Nuevo récord! · " : "¡Completado! · ") + "Nivel " + difficulty, W / 2f, 205, p);

        // Estrellas
        p.setTypeface(Typeface.DEFAULT_BOLD);
        p.setTextSize(110);
        for (int i = 0; i < 3; i++) {
            p.setColor(i < stars ? 0xFFFFD54F : 0x40FFFFFF);
            c.drawText("★", W / 2f + (i - 1) * 130, 345, p);
        }

        // Tarjeta blanca
        RectF card = new RectF(70, 400, W - 70, H - 150);
        p.setColor(0x33000000);
        c.drawRoundRect(new RectF(card.left, card.top + 14, card.right, card.bottom + 14), 56, 56, p);
        p.setColor(0xFFFFFFFF);
        c.drawRoundRect(card, 56, 56, p);

        // Tablero resuelto
        float bs = 690, bx = (W - bs) / 2f, by = card.top + 55, cs = bs / 9f;
        p.setColor(0xFFF3F5FB);
        c.drawRect(bx, by, bx + bs, by + bs, p);
        for (int i = 0; i < 81; i++) {
            int r = i / 9, col = i % 9;
            float x = bx + col * cs, y = by + r * cs;
            if (puzzle[i] == 0) {
                p.setColor(0xFFE8EAF6);
                c.drawRect(x, y, x + cs, y + cs, p);
            }
            p.setTextSize(cs * 0.58f);
            p.setTypeface(puzzle[i] != 0 ? Typeface.DEFAULT_BOLD : Typeface.DEFAULT);
            p.setColor(puzzle[i] != 0 ? 0xFF212121 : 0xFF3D5AFE);
            float ty = y + cs / 2f - (p.descent() + p.ascent()) / 2f;
            c.drawText(String.valueOf(solution[i]), x + cs / 2f, ty, p);
        }
        p.setStyle(Paint.Style.STROKE);
        for (int k = 0; k <= 9; k++) {
            p.setColor(k % 3 == 0 ? 0xFF283593 : 0xFFC5CAE9);
            p.setStrokeWidth(k % 3 == 0 ? 5 : 2);
            float o = k * cs;
            c.drawLine(bx, by + o, bx + bs, by + o, p);
            c.drawLine(bx + o, by, bx + o, by + bs, p);
        }
        p.setStyle(Paint.Style.FILL);

        // Estadísticas
        String[] labels = {"Tiempo", "Errores", "Pistas"};
        String[] values = {time, String.valueOf(mistakes), String.valueOf(hints)};
        float tileW = 270, gap = 30, ty0 = by + bs + 45, tileH = 170;
        float tx0 = (W - (3 * tileW + 2 * gap)) / 2f;
        for (int i = 0; i < 3; i++) {
            float x = tx0 + i * (tileW + gap);
            p.setColor(0xFFF3F5FB);
            c.drawRoundRect(new RectF(x, ty0, x + tileW, ty0 + tileH), 36, 36, p);
            p.setColor(0xFF1A237E);
            p.setTypeface(black);
            p.setTextSize(64);
            c.drawText(values[i], x + tileW / 2f, ty0 + 92, p);
            p.setColor(0xFF7986CB);
            p.setTypeface(medium);
            p.setTextSize(34);
            c.drawText(labels[i], x + tileW / 2f, ty0 + 142, p);
        }

        // Pie
        p.setColor(0xFFFFFFFF);
        p.setTypeface(medium);
        p.setTextSize(46);
        c.drawText("¿Puedes superar mi tiempo? 🧩", W / 2f, H - 62, p);

        File out = new File(ShareProvider.dir(ctx), "resultado.png");
        FileOutputStream fos = new FileOutputStream(out);
        try {
            bmp.compress(Bitmap.CompressFormat.PNG, 100, fos);
        } finally {
            fos.close();
            bmp.recycle();
        }
        return out;
    }
}
