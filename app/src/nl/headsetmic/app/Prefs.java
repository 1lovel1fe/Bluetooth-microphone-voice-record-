package nl.headsetmic.app;

import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.media.AudioDeviceInfo;
import android.media.AudioManager;
import android.service.quicksettings.TileService;

final class Prefs {
    static boolean enabled(Context c) {
        return c.getSharedPreferences("p", 0).getBoolean("enabled", true);
    }

    static void setEnabled(Context c, boolean on) {
        c.getSharedPreferences("p", 0).edit().putBoolean("enabled", on).apply();
        MicService.addLog(on ? "Automatische modus AAN gezet" : "Automatische modus UIT gezet");
        if (on) startIfHeadset(c); else stop(c);
        refreshTile(c);
    }

    static boolean pauseMusic(Context c) {
        return c.getSharedPreferences("p", 0).getBoolean("pauseMusic", true);
    }

    static void setPauseMusic(Context c, boolean on) {
        c.getSharedPreferences("p", 0).edit().putBoolean("pauseMusic", on).apply();
        MicService.addLog(on ? "Muziek pauzeren AAN" : "Muziek pauzeren UIT");
    }

    static AudioDeviceInfo headset(Context c) {
        AudioManager am = c.getSystemService(AudioManager.class);
        for (AudioDeviceInfo d : am.getAvailableCommunicationDevices()) {
            if (d.getType() == AudioDeviceInfo.TYPE_BLUETOOTH_SCO || d.getType() == AudioDeviceInfo.TYPE_BLE_HEADSET) return d;
        }
        return null;
    }

    /** Start de achtergronddienst alleen als de modus aan staat (de dienst controleert zelf nog of er een headset is). */
    static void startIfHeadset(Context c) {
        if (!enabled(c)) return;
        try {
            c.startForegroundService(new Intent(c, MicService.class));
        } catch (Exception e) {
            MicService.addLog("Kon dienst niet starten: " + e.getClass().getSimpleName() + " " + e.getMessage());
        }
    }

    static void stop(Context c) {
        try {
            c.startService(new Intent(c, MicService.class).setAction(MicService.ACTION_STOP));
        } catch (Exception ignored) {
            // Dienst draaide niet; niets te doen.
        }
    }

    static void refreshTile(Context c) {
        try { TileService.requestListeningState(c, new ComponentName(c, MicTile.class)); } catch (Exception ignored) {}
    }
}
