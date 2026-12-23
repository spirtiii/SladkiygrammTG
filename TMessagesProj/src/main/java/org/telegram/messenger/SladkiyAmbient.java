package org.telegram.messenger;

import android.content.Context;
import android.content.res.AssetFileDescriptor;
import android.media.AudioAttributes;
import android.media.AudioFormat;
import android.media.AudioManager;
import android.media.AudioPlaybackConfiguration;
import android.media.AudioRecordingConfiguration;
import android.media.AudioTrack;
import android.media.MediaRecorder;
import android.os.Build;
import android.os.SystemClock;

import org.telegram.messenger.voip.VoIPService;

/**
 * SladkiyGram: тихий звук темы в открытом чате: дождь, волны, костёр. Записи из набора FSD50K (CC0), петли в assets/sladkiy_sounds.
 * Чужой звук не перебивает: пока что-то играет, пишется голос или идёт звонок, молчит. Близнец в вебе — ambient.ts.
 */
public final class SladkiyAmbient {

    public static final String KEY = "ambient", KEY_VOLUME = "ambientVolume";
    public static final String[] VOLUME_NAMES = {"Едва слышно", "Тихо", "Громче"};
    private static final float[] VOLUMES = {0.22f, 0.5f, 1f};
    private static final int CHECK = 700, PREVIEW = 6000;

    public static boolean enabled() {
        return SladkiyFeatures.bool(KEY, false);
    }

    public static int volume() {
        return Math.max(0, Math.min(VOLUMES.length - 1, SladkiyFeatures.integer(KEY_VOLUME, 1)));
    }

    private static Object chat; // открытый чат
    private static long previewUntil;
    private static boolean checking;
    private static Player player;

    /** Чат открыт. */
    public static void enter(Object screen) {
        chat = screen;
        check();
    }

    public static void leave(Object screen) {
        if (chat == screen) chat = null;
        check();
    }

    /** В настройках: дать послушать. */
    public static void preview() {
        previewUntil = SystemClock.elapsedRealtime() + PREVIEW;
        check();
    }

    private static final Runnable again = () -> {
        checking = false;
        check();
    };

    private static void check() {
        boolean asked = SystemClock.elapsedRealtime() < previewUntil;
        SladkiyThemes.Sweet theme = enabled() && (asked || !LiteMode.isPowerSaverApplied()) ? SladkiyThemes.current() : null;
        boolean here = !ApplicationLoader.mainInterfacePaused && (chat != null || asked);
        String wanted = theme != null && here && quiet() ? theme.art : null;
        if (wanted != null && player == null) {
            player = new Player();
            player.start();
        }
        if (player != null) {
            player.gain = VOLUMES[volume()];
            player.wanted = wanted;
            if (!player.isAlive()) player = null;
        }
        if (!checking && (theme != null && here || player != null)) { // пока чат открыт, поглядываем, не заиграло ли что-нибудь
            checking = true;
            AndroidUtilities.runOnUIThread(again, CHECK);
        }
    }

    /** Больше ничего не звучит и не пишется. */
    private static boolean quiet() {
        MediaController media = MediaController.getInstance();
        if (VoIPService.getSharedInstance() != null || media.isRecordingAudio()) return false;
        if (media.getPlayingMessageObject() != null && !media.isMessagePaused()) return false;
        try {
            AudioManager audio = (AudioManager) ApplicationLoader.applicationContext.getSystemService(Context.AUDIO_SERVICE);
            if (audio.getRingerMode() == AudioManager.RINGER_MODE_SILENT || audio.getMode() != AudioManager.MODE_NORMAL) return false;
            boolean ours = player != null && player.sounding;
            if (Build.VERSION.SDK_INT >= 26) {
                int others = ours ? -1 : 0;
                for (AudioPlaybackConfiguration c : audio.getActivePlaybackConfigurations()) {
                    int usage = c.getAudioAttributes().getUsage();
                    if (usage == AudioAttributes.USAGE_MEDIA || usage == AudioAttributes.USAGE_GAME || usage == AudioAttributes.USAGE_UNKNOWN) others++;
                }
                if (others > 0) return false;
            } else if (!ours && audio.isMusicActive()) {
                return false;
            }
            if (Build.VERSION.SDK_INT >= 24) { // кружок, видео, диктофон
                for (AudioRecordingConfiguration c : audio.getActiveRecordingConfigurations()) {
                    if (c.getClientAudioSource() != MediaRecorder.AudioSource.VOICE_RECOGNITION) return false;
                }
            }
        } catch (Throwable e) {
            FileLog.e(e);
        }
        return true;
    }

    /** Крутит петлю сам: у MediaPlayer на стыке слышен провал. Громкость и смена темы — плавно. */
    private static class Player extends Thread {
        volatile String wanted;
        volatile float gain;
        volatile boolean sounding;

        Player() {
            super("sgAmbient");
            setPriority(Thread.MIN_PRIORITY + 2);
        }

        @Override
        public void run() {
            AudioTrack track = null;
            String loaded = null;
            SladkiyPcm sound = null;
            float now = 0;
            int at = 0;
            short[] block = new short[2048];
            long idleSince = 0;
            try {
                while (true) {
                    String want = wanted;
                    boolean same = want != null && want.equals(loaded);
                    if (now <= 0 && !same) {
                        if (want == null) {
                            if (sounding) {
                                sounding = false;
                                track.pause();
                                idleSince = SystemClock.elapsedRealtime();
                            } else if (idleSince == 0) {
                                idleSince = SystemClock.elapsedRealtime();
                            }
                            if (SystemClock.elapsedRealtime() - idleSince > 4000) return;
                            Thread.sleep(120);
                            continue;
                        }
                        SladkiyPcm next;
                        try (AssetFileDescriptor fd = ApplicationLoader.applicationContext.getAssets().openFd("sladkiy_sounds/" + want + ".ogg")) {
                            next = SladkiyPcm.decode(fd, 40);
                        }
                        if (next == null) return;
                        if (track != null && sound.rate != next.rate) {
                            track.release();
                            track = null;
                        }
                        sound = next;
                        loaded = want;
                        at = 0;
                        same = true;
                    }
                    if (track == null) {
                        int size = Math.max(AudioTrack.getMinBufferSize(sound.rate, AudioFormat.CHANNEL_OUT_MONO, AudioFormat.ENCODING_PCM_16BIT), sound.rate / 2);
                        track = new AudioTrack(new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build(),
                                new AudioFormat.Builder().setSampleRate(sound.rate).setChannelMask(AudioFormat.CHANNEL_OUT_MONO).setEncoding(AudioFormat.ENCODING_PCM_16BIT).build(),
                                size, AudioTrack.MODE_STREAM, AudioManager.AUDIO_SESSION_ID_GENERATE);
                    }
                    if (!sounding) {
                        sounding = true;
                        track.play();
                    }
                    float target = same ? gain : 0, step = 1f / sound.rate / (target > now ? 1.6f : 0.35f); // появляется неспешно, замолкает быстро
                    for (int i = 0; i < block.length; i++) {
                        now = target > now ? Math.min(target, now + step) : Math.max(target, now - step);
                        block[i] = (short) (sound.data[at] * now * now);
                        if (++at >= sound.data.length) at = 0;
                    }
                    if (track.write(block, 0, block.length) < 0) return;
                }
            } catch (InterruptedException ignore) {
            } catch (Throwable e) {
                FileLog.e(e);
            } finally {
                sounding = false;
                if (track != null) track.release();
            }
        }
    }

    private SladkiyAmbient() {
    }
}
