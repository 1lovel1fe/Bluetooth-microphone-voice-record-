package nl.headsetmic.app;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Intent;
import android.content.pm.ServiceInfo;
import android.media.AudioAttributes;
import android.media.AudioDeviceCallback;
import android.media.AudioDeviceInfo;
import android.media.AudioFormat;
import android.media.AudioManager;
import android.media.AudioRecordingConfiguration;
import android.media.AudioTrack;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/**
 * Draait alleen zolang een Bluetooth-headset verbonden is.
 * Zodra een andere app gaat opnemen, zet hij de headset-microfoon aan (en houdt die open met onhoorbare stilte);
 * als de opname stopt, schakelt hij terug naar de normale (stereo) muziekstand.
 */
public class MicService extends Service {
    static final String ACTION_STOP = "nl.headsetmic.STOP";
    static final String ACTION_DISABLE = "nl.headsetmic.DISABLE";
    private static final long RELEASE_DELAY_MS = 2500;

    static volatile boolean running = false;
    static volatile boolean routed = false;
    static final List<String> log = new ArrayList<>();

    private AudioManager am;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private AudioManager.AudioRecordingCallback recCb;
    private AudioDeviceCallback devCb;
    private volatile boolean silenceRunning = false;
    private boolean recording = false;
    private int reapplies = 0;
    private android.media.AudioFocusRequest focusReq;

    static synchronized void addLog(String s) {
        String t = new SimpleDateFormat("HH:mm:ss", Locale.ROOT).format(new Date());
        log.add(0, t + "  " + s);
        while (log.size() > 300) log.remove(log.size() - 1);
    }

    @Override public IBinder onBind(Intent i) { return null; }

    @Override public void onCreate() {
        super.onCreate();
        am = getSystemService(AudioManager.class);
    }

    @Override public int onStartCommand(Intent intent, int flags, int startId) {
        String a = intent == null ? null : intent.getAction();
        if (!running) {
            // startForeground moet altijd direct na startForegroundService.
            startForeground(1, notification(), ServiceInfo.FOREGROUND_SERVICE_TYPE_CONNECTED_DEVICE);
        }
        if (ACTION_DISABLE.equals(a)) { Prefs.setEnabled(this, false); return START_NOT_STICKY; }
        if (ACTION_STOP.equals(a) || !Prefs.enabled(this)) { shutdown("uitgezet"); return START_NOT_STICKY; }
        if (!running) begin();
        return START_STICKY;
    }

    private void begin() {
        running = true;
        addLog("Dienst gestart, wacht op headset/opname");
        recCb = new AudioManager.AudioRecordingCallback() {
            @Override public void onRecordingConfigChanged(List<AudioRecordingConfiguration> configs) { onRecordingChanged(configs); }
        };
        am.registerAudioRecordingCallback(recCb, handler);
        devCb = new AudioDeviceCallback() {
            @Override public void onAudioDevicesRemoved(AudioDeviceInfo[] removed) { handler.postDelayed(MicService.this::checkHeadset, 1500); }
            @Override public void onAudioDevicesAdded(AudioDeviceInfo[] added) { updateNotification(); Prefs.refreshTile(MicService.this); }
        };
        am.registerAudioDeviceCallback(devCb, handler);
        // Vlak na het verbinden is de headset soms nog niet zichtbaar: geef hem even de tijd.
        handler.postDelayed(this::checkHeadset, 6000);
        updateNotification();
        Prefs.refreshTile(this);
    }

    private void checkHeadset() {
        if (!running) return;
        if (Prefs.headset(this) == null) shutdown("geen Bluetooth-headset verbonden");
        else { updateNotification(); Prefs.refreshTile(this); }
    }

    private final Runnable releaseLater = () -> { if (!recording) releaseRoute("opname gestopt"); };

    private void onRecordingChanged(List<AudioRecordingConfiguration> configs) {
        boolean anyRec = false;
        boolean alreadyBt = false;
        for (AudioRecordingConfiguration c : configs) {
            if (c.isClientSilenced()) continue;
            anyRec = true;
            AudioDeviceInfo d = c.getAudioDevice();
            if (d != null && (d.getType() == AudioDeviceInfo.TYPE_BLUETOOTH_SCO || d.getType() == AudioDeviceInfo.TYPE_BLE_HEADSET)) alreadyBt = true;
            addLog("Opname: bron " + Util.source(c.getClientAudioSource()) + " -> " + Util.dev(d));
        }
        if (configs.isEmpty()) addLog("Geen opname meer");
        recording = anyRec;
        handler.removeCallbacks(releaseLater);
        if (anyRec) {
            if (am.getMode() != AudioManager.MODE_NORMAL) { addLog("Er loopt een gesprek, ik doe niets"); return; }
            if (!routed && alreadyBt) { addLog("App gebruikt al zelf de headset, ik doe niets"); return; }
            if (!routed) applyRoute();
        } else if (routed) {
            handler.postDelayed(releaseLater, RELEASE_DELAY_MS);
        }
    }

    private void applyRoute() {
        AudioDeviceInfo bt = Prefs.headset(this);
        if (bt == null) { addLog("Geen headset gevonden"); return; }
        if (Prefs.pauseMusic(this)) pauseMusic();
        startSilence();
        boolean ok = am.setCommunicationDevice(bt);
        routed = ok;
        reapplies = 0;
        addLog("Headset-mic AAN: " + Util.dev(bt) + " (" + ok + ")");
        updateNotification();
        Prefs.refreshTile(this);
        handler.postDelayed(watchdog, 1500);
    }

    /** Als Android de headset-mic tijdens een opname toch loslaat, zet hem opnieuw aan. */
    private final Runnable watchdog = new Runnable() {
        @Override public void run() {
            if (!routed) return;
            AudioDeviceInfo cur = am.getCommunicationDevice();
            boolean onBt = cur != null && (cur.getType() == AudioDeviceInfo.TYPE_BLUETOOTH_SCO || cur.getType() == AudioDeviceInfo.TYPE_BLE_HEADSET);
            if (!onBt && recording && reapplies < 10 && am.getMode() == AudioManager.MODE_NORMAL) {
                reapplies++;
                AudioDeviceInfo bt = Prefs.headset(MicService.this);
                if (bt != null) {
                    boolean ok = am.setCommunicationDevice(bt);
                    addLog("Headset-mic was weggevallen, opnieuw aangezet (#" + reapplies + ", " + ok + ")");
                }
            }
            handler.postDelayed(this, 1500);
        }
    };

    /** Vraagt tijdelijk audiofocus: muziek-apps pauzeren dan, en gaan verder als we de focus teruggeven. */
    private void pauseMusic() {
        if (focusReq != null) return;
        focusReq = new android.media.AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT)
            .setAudioAttributes(new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_VOICE_COMMUNICATION)
                .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build())
            .setOnAudioFocusChangeListener(f -> { }, handler)
            .build();
        int r = am.requestAudioFocus(focusReq);
        addLog("Muziek pauzeren: " + (r == AudioManager.AUDIOFOCUS_REQUEST_GRANTED ? "ok" : "geweigerd (" + r + ")"));
    }

    private void resumeMusic() {
        if (focusReq == null) return;
        am.abandonAudioFocusRequest(focusReq);
        focusReq = null;
    }

    private void releaseRoute(String why) {
        handler.removeCallbacks(watchdog);
        silenceRunning = false;
        resumeMusic();
        if (!routed) return;
        try { am.clearCommunicationDevice(); } catch (Exception ignored) {}
        routed = false;
        addLog("Headset-mic UIT (" + why + "), terug naar muziekstand");
        updateNotification();
        Prefs.refreshTile(this);
    }

    private void startSilence() {
        if (silenceRunning) return;
        silenceRunning = true;
        new Thread(() -> {
            AudioTrack t = null;
            try {
                int rate = 16000;
                int buf = AudioTrack.getMinBufferSize(rate, AudioFormat.CHANNEL_OUT_MONO, AudioFormat.ENCODING_PCM_16BIT);
                t = new AudioTrack.Builder()
                    .setAudioAttributes(new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_VOICE_COMMUNICATION)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build())
                    .setAudioFormat(new AudioFormat.Builder().setSampleRate(rate)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO).setEncoding(AudioFormat.ENCODING_PCM_16BIT).build())
                    .setBufferSizeInBytes(buf * 2).setTransferMode(AudioTrack.MODE_STREAM).build();
                t.play();
                short[] zeros = new short[buf / 2];
                while (silenceRunning) t.write(zeros, 0, zeros.length);
            } catch (Exception e) {
                addLog("Stilte-afspelen fout: " + e);
            } finally {
                if (t != null) { try { t.stop(); } catch (Exception ignored) {} t.release(); }
            }
        }).start();
    }

    private void shutdown(String why) {
        releaseRoute(why);
        if (running) addLog("Dienst gestopt (" + why + ")");
        running = false;
        handler.removeCallbacksAndMessages(null);
        if (recCb != null) { am.unregisterAudioRecordingCallback(recCb); recCb = null; }
        if (devCb != null) { am.unregisterAudioDeviceCallback(devCb); devCb = null; }
        stopForeground(STOP_FOREGROUND_REMOVE);
        stopSelf();
        Prefs.refreshTile(this);
    }

    private void updateNotification() {
        if (!running) return;
        getSystemService(NotificationManager.class).notify(1, notification());
    }

    private Notification notification() {
        NotificationManager nm = getSystemService(NotificationManager.class);
        nm.createNotificationChannel(new NotificationChannel("route", "Headset Mic", NotificationManager.IMPORTANCE_LOW));
        PendingIntent open = PendingIntent.getActivity(this, 0, new Intent(this, MainActivity.class), PendingIntent.FLAG_IMMUTABLE);
        PendingIntent off = PendingIntent.getService(this, 1, new Intent(this, MicService.class).setAction(ACTION_DISABLE), PendingIntent.FLAG_IMMUTABLE);
        AudioDeviceInfo h = Prefs.headset(this);
        String name = h == null ? "headset" : String.valueOf(h.getProductName());
        return new Notification.Builder(this, "route")
            .setSmallIcon(android.R.drawable.stat_sys_data_bluetooth)
            .setContentTitle(routed ? "🎙 Headset-mic actief" : "Headset Mic: klaar")
            .setContentText(routed ? "Opname gaat via " + name : "Schakelt automatisch als een app opneemt (" + name + ")")
            .setContentIntent(open)
            .addAction(new Notification.Action.Builder(null, "Uitzetten", off).build())
            .setOngoing(true)
            .build();
    }

    @Override public void onDestroy() {
        if (running) shutdown("afgesloten");
        super.onDestroy();
    }
}
