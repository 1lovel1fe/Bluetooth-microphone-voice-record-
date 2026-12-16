package nl.headsetmic.app;

import android.Manifest;
import android.app.Activity;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.pm.PackageManager;
import android.graphics.Typeface;
import android.media.AudioDeviceInfo;
import android.media.AudioManager;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

public class MainActivity extends Activity {
    private AudioManager am;
    private TextView state;
    private Button toggle, musicToggle;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable tick = new Runnable() {
        @Override public void run() { render(); handler.postDelayed(this, 1000); }
    };

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        am = getSystemService(AudioManager.class);
        int p = (int) (16 * getResources().getDisplayMetrics().density);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(p, p * 3, p, p);

        TextView title = new TextView(this);
        title.setText("Headset Mic");
        title.setTextSize(24);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        root.addView(title);

        state = new TextView(this);
        state.setTextSize(18);
        state.setPadding(0, p, 0, p);
        root.addView(state);

        toggle = new Button(this);
        toggle.setAllCaps(false);
        toggle.setTextSize(18);
        toggle.setOnClickListener(v -> { Prefs.setEnabled(this, !Prefs.enabled(this)); handler.postDelayed(this::render, 500); });
        root.addView(toggle);

        musicToggle = new Button(this);
        musicToggle.setAllCaps(false);
        musicToggle.setOnClickListener(v -> { Prefs.setPauseMusic(this, !Prefs.pauseMusic(this)); render(); });
        root.addView(musicToggle);

        TextView help = new TextView(this);
        help.setTextSize(15);
        help.setPadding(0, p, 0, p);
        help.setText("Hoe het werkt:\n"
            + "• Alleen als je Bluetooth-headset verbonden is, kijkt de app mee.\n"
            + "• Begint een app op te nemen (WhatsApp, Signal, Wispr…), dan schakelt hij naar de microfoon van je headset.\n"
            + "• Muziek pauzeert tijdens het opnemen en gaat daarna vanzelf verder.\n"
            + "• Na de opname gaat je headset terug naar de muziekstand (stereo).\n"
            + "• Tip: wacht na het indrukken van opnemen ongeveer een seconde met praten, het omschakelen duurt even.\n"
            + "• Tijdens een gewoon gesprek of WhatsApp-gesprek doet de app niets.\n\n"
            + "Snelinstellingen-tegel: veeg 2× omlaag, tik op het potlood en sleep \"Headset Mic\" erbij.");
        root.addView(help);

        Button copy = new Button(this);
        copy.setAllCaps(false);
        copy.setText("📋 Kopieer rapport (voor als er iets niet werkt)");
        copy.setOnClickListener(v -> copyReport());
        root.addView(copy);

        ScrollView sv = new ScrollView(this);
        sv.addView(root);
        setContentView(sv);

        List<String> need = new ArrayList<>();
        for (String perm : new String[]{Manifest.permission.BLUETOOTH_CONNECT, Manifest.permission.POST_NOTIFICATIONS})
            if (checkSelfPermission(perm) != PackageManager.PERMISSION_GRANTED) need.add(perm);
        if (!need.isEmpty()) requestPermissions(need.toArray(new String[0]), 1);
        else Prefs.startIfHeadset(this);
    }

    @Override public void onRequestPermissionsResult(int code, String[] perms, int[] res) {
        Prefs.startIfHeadset(this);
    }

    private void render() {
        boolean on = Prefs.enabled(this);
        AudioDeviceInfo h = Prefs.headset(this);
        String s;
        if (checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT) != PackageManager.PERMISSION_GRANTED)
            s = "⚠ Geef de app toestemming voor \"Apparaten in de buurt\" (Instellingen → Apps → Headset Mic → Rechten).";
        else if (!on) s = "⏸ Uit";
        else if (h == null) s = "💤 Geen Bluetooth-headset verbonden. De app doet niets.";
        else if (MicService.routed) s = "🎙 Headset-mic actief (" + h.getProductName() + ")";
        else if (MicService.running) s = "✅ Klaar. Headset: " + h.getProductName() + ". Schakelt automatisch bij opnemen.";
        else s = "⏳ Headset gevonden, bezig met starten…";
        state.setText(s);
        toggle.setText(on ? "Automatische modus uitzetten" : "Automatische modus aanzetten");
        musicToggle.setText(Prefs.pauseMusic(this) ? "🎵 Muziek pauzeren tijdens opnemen: AAN" : "🎵 Muziek pauzeren tijdens opnemen: UIT");
    }

    private void copyReport() {
        StringBuilder sb = new StringBuilder();
        String ver;
        try { ver = getPackageManager().getPackageInfo(getPackageName(), 0).versionName; } catch (Exception e) { ver = "?"; }
        sb.append("HEADSET MIC RAPPORT (v").append(ver).append(")\n");
        sb.append("Toestel: ").append(Build.MANUFACTURER).append(' ').append(Build.MODEL)
          .append(", Android ").append(Build.VERSION.RELEASE).append(" (SDK ").append(Build.VERSION.SDK_INT).append("), build ").append(Build.DISPLAY).append('\n');
        sb.append("Modus aan: ").append(Prefs.enabled(this)).append(", dienst draait: ").append(MicService.running)
          .append(", mic actief: ").append(MicService.routed).append('\n');
        sb.append("Audiomodus: ").append(Util.mode(am.getMode())).append(", communicatie-apparaat: ").append(Util.dev(am.getCommunicationDevice())).append('\n');
        sb.append("Microfoons:\n");
        for (AudioDeviceInfo d : am.getDevices(AudioManager.GET_DEVICES_INPUTS))
            sb.append("  - ").append(Util.dev(d)).append(" samplerates=").append(Arrays.toString(d.getSampleRates())).append('\n');
        sb.append("\n-- Logboek (oudste boven) --\n");
        List<String> lines;
        synchronized (MicService.class) { lines = new ArrayList<>(MicService.log); }
        for (int i = lines.size() - 1; i >= 0; i--) sb.append(lines.get(i)).append('\n');
        getSystemService(ClipboardManager.class).setPrimaryClip(ClipData.newPlainText("Headset Mic rapport", sb.toString()));
        Toast.makeText(this, "Rapport gekopieerd. Plak het in de chat.", Toast.LENGTH_LONG).show();
    }

    @Override protected void onResume() { super.onResume(); handler.post(tick); }
    @Override protected void onPause() { super.onPause(); handler.removeCallbacks(tick); }
}
