package com.antigravity.sudoku;

import android.content.Context;
import android.media.AudioAttributes;
import android.media.MediaPlayer;
import android.media.SoundPool;
import android.os.Build;
import android.os.VibrationEffect;
import android.os.Vibrator;

/**
 * Efectos de sonido (SoundPool), música de fondo en bucle (MediaPlayer) y vibración.
 */
public class SoundManager {

    public static final int TAP = 0, BUTTON = 1, NOTE = 2, PLACE = 3, ERROR = 4, ERASE = 5,
            UNDO = 6, HINT = 7, COMPLETE = 8, WIN = 9, NEWGAME = 10, GAMEOVER = 11;

    private static final int[] RES = {
            R.raw.tap, R.raw.button, R.raw.note, R.raw.place, R.raw.error, R.raw.erase,
            R.raw.undo, R.raw.hint, R.raw.complete, R.raw.win, R.raw.newgame, R.raw.gameover
    };
    private static final float[] VOLUME = {
            0.55f, 0.6f, 0.7f, 0.85f, 0.8f, 0.7f, 0.7f, 0.85f, 0.9f, 1f, 0.85f, 1f
    };
    /** Escala pentatónica (en semitonos) para que cada número suene con su propia nota. */
    private static final int[] PENTATONIC = {-5, -3, 0, 2, 4, 7, 9, 12, 14};

    private static final float MUSIC_VOLUME = 0.32f;

    private final Context ctx;
    private final SoundPool pool;
    private final int[] ids = new int[RES.length];
    private final Vibrator vibrator;
    private MediaPlayer music;
    private float musicFade = 0f;

    public boolean soundOn = true;
    public boolean musicOn = true;
    public boolean vibrationOn = true;

    public SoundManager(Context context) {
        ctx = context.getApplicationContext();
        AudioAttributes attrs = new AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_GAME)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build();
        pool = new SoundPool.Builder().setMaxStreams(10).setAudioAttributes(attrs).build();
        for (int i = 0; i < RES.length; i++) ids[i] = pool.load(ctx, RES[i], 1);
        vibrator = (Vibrator) ctx.getSystemService(Context.VIBRATOR_SERVICE);
    }

    public void play(int sound) {
        play(sound, 1f);
    }

    public void play(int sound, float rate) {
        if (!soundOn) return;
        float v = VOLUME[sound];
        pool.play(ids[sound], v, v, 1, 0, Math.max(0.5f, Math.min(2f, rate)));
    }

    /** Toca el sonido de colocar con un tono distinto según el número (1-9). */
    public void playNumber(int n) {
        float rate = (float) Math.pow(2, PENTATONIC[Math.max(0, Math.min(8, n - 1))] / 12.0);
        play(PLACE, rate);
    }

    // ------------------------------------------------------------ música

    public void startMusic() {
        if (!musicOn) return;
        try {
            if (music == null) {
                music = MediaPlayer.create(ctx, R.raw.music);
                if (music == null) return;
                music.setLooping(true);
                musicFade = 0f;
            }
            music.setVolume(0f, 0f);
            if (!music.isPlaying()) music.start();
            fadeIn();
        } catch (Exception ignored) {
        }
    }

    private void fadeIn() {
        final MediaPlayer mp = music;
        if (mp == null) return;
        musicFade = 0f;
        final android.os.Handler h = new android.os.Handler(android.os.Looper.getMainLooper());
        h.post(new Runnable() {
            @Override
            public void run() {
                if (mp != music) return;
                musicFade = Math.min(1f, musicFade + 0.05f);
                float v = MUSIC_VOLUME * musicFade * musicFade;
                try {
                    mp.setVolume(v, v);
                } catch (Exception ignored) {
                    return;
                }
                if (musicFade < 1f) h.postDelayed(this, 60);
            }
        });
    }

    public void pauseMusic() {
        try {
            if (music != null && music.isPlaying()) music.pause();
        } catch (Exception ignored) {
        }
    }

    public void stopMusic() {
        if (music != null) {
            try {
                music.release();
            } catch (Exception ignored) {
            }
            music = null;
        }
    }

    public void release() {
        stopMusic();
        pool.release();
    }

    // ------------------------------------------------------------ vibración

    public void vibrate(long ms, int amplitude) {
        if (!vibrationOn || vibrator == null || !vibrator.hasVibrator()) return;
        try {
            if (Build.VERSION.SDK_INT >= 26) {
                vibrator.vibrate(VibrationEffect.createOneShot(ms, amplitude));
            } else {
                vibrator.vibrate(ms);
            }
        } catch (Exception ignored) {
        }
    }

    public void vibratePattern(long[] timings, int[] amplitudes) {
        if (!vibrationOn || vibrator == null || !vibrator.hasVibrator()) return;
        try {
            if (Build.VERSION.SDK_INT >= 26) {
                vibrator.vibrate(VibrationEffect.createWaveform(timings, amplitudes, -1));
            } else {
                vibrator.vibrate(timings, -1);
            }
        } catch (Exception ignored) {
        }
    }
}
