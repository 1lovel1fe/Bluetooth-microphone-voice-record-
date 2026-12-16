package nl.headsetmic.app;

import android.app.PendingIntent;
import android.content.Intent;
import android.service.quicksettings.Tile;
import android.service.quicksettings.TileService;

public class MicTile extends TileService {
    @Override public void onStartListening() { update(); }

    @Override public void onClick() {
        boolean on = !Prefs.enabled(this);
        Prefs.setEnabled(this, on);
        if (on && Prefs.headset(this) != null && !MicService.running) {
            // Starten vanaf de tegel werd geweigerd: open de app kort, die start de dienst wel.
            Intent i = new Intent(this, MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            try {
                startActivityAndCollapse(PendingIntent.getActivity(this, 0, i, PendingIntent.FLAG_IMMUTABLE));
            } catch (Throwable ignored) {}
        }
        update();
    }

    private void update() {
        Tile t = getQsTile();
        if (t == null) return;
        boolean on = Prefs.enabled(this);
        t.setState(on ? Tile.STATE_ACTIVE : Tile.STATE_INACTIVE);
        t.setLabel("Headset Mic");
        t.setSubtitle(!on ? "Uit" : Prefs.headset(this) == null ? "Geen headset" : MicService.routed ? "Mic actief" : "Automatisch");
        t.updateTile();
    }
}
