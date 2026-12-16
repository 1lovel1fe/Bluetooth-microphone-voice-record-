package nl.headsetmic.app;

import android.bluetooth.BluetoothProfile;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/** Start de dienst als een headset verbindt, stopt hem als hij verbreekt. */
public class HeadsetReceiver extends BroadcastReceiver {
    @Override public void onReceive(Context c, Intent i) {
        String a = i.getAction();
        if (Intent.ACTION_MY_PACKAGE_REPLACED.equals(a)) { Prefs.startIfHeadset(c); return; }
        int state = i.getIntExtra(BluetoothProfile.EXTRA_STATE, -1);
        if (state == BluetoothProfile.STATE_CONNECTED) {
            MicService.addLog("Headset verbonden");
            Prefs.startIfHeadset(c);
        } else if (state == BluetoothProfile.STATE_DISCONNECTED) {
            MicService.addLog("Headset verbroken");
            Prefs.stop(c);
        }
        Prefs.refreshTile(c);
    }
}
