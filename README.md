# Headset Mic: use your Bluetooth headset microphone for WhatsApp voice messages, Signal and Wispr on Android

**Problem:** On Android, your Bluetooth headset microphone works fine for phone calls, but **WhatsApp voice messages, Signal voice notes, Wispr Flow and other apps record with the phone's built-in microphone** instead of your headset.

**Solution:** *Headset Mic* is a tiny free app that fixes this. When a Bluetooth headset is connected and an app starts recording, it switches the recording to your **headset microphone** automatically. When recording stops, your headset goes back to normal stereo music mode.

🇳🇱 [Nederlandse uitleg staat hieronder](#nederlands).

## Download

👉 **[Download HeadsetMic.apk](download/HeadsetMic.apk)** (click *Download raw file*), open it on your phone and allow installing.

Needs Android 12 or newer.

## How it works

- **Only active while a Bluetooth headset is connected.** With no headset connected it does nothing, with no background service and no notification.
- When any app starts recording (WhatsApp, Signal, Wispr, Telegram, …), it routes the microphone to your headset (Bluetooth HFP/SCO).
- **Music pauses** while you record and resumes afterwards. You can turn this off in the app.
- Phone calls and WhatsApp/Signal calls are left alone.
- There's a **Quick Settings tile** to turn it on or off.

**Tip:** wait about one second after pressing record before you start talking. Switching takes a moment.

### Why do other apps not do this?
Android only switches a headset to "call mode" (where the microphone is on) when an app explicitly asks for it. WhatsApp does this for calls but not for voice messages. Older "Bluetooth mic" apps put the phone into call mode, which makes WhatsApp refuse to record ("can't record during a call"). They also lose the connection after a few seconds, because Android drops the headset microphone when the app that requested it is idle.

Headset Mic routes the microphone **without** call mode, keeps the link alive by playing inaudible silence, and only does so while something is actually recording.

### Limitations
- While recording, the headset is in "call quality" (mono). That's a Bluetooth limit, not this app: classic Bluetooth headsets can't do stereo music and microphone at the same time.
- The first fraction of a second of a recording may still come from the phone microphone.

Tested on a Pixel 9 Pro with GrapheneOS (Android 17). Results on other phones are welcome: open an [issue](../../issues). Use the *Copy report* button in the app and paste it there.

## Privacy

No internet permission and no tracking. The app never records or stores audio itself. It only tells Android which microphone to use.

---

## Nederlands

**Probleem:** je Bluetooth-headset werkt prima bij bellen, maar **WhatsApp-spraakberichten, Signal en Wispr nemen op met de microfoon van je telefoon** in plaats van je headset.

**Oplossing:** *Headset Mic* schakelt automatisch naar de microfoon van je headset zodra een app begint op te nemen. Dat gebeurt alleen als er een Bluetooth-headset verbonden is. Muziek pauzeert tijdens het opnemen en gaat daarna vanzelf verder.

1. **[Download HeadsetMic.apk](download/HeadsetMic.apk)** (klik op *Download raw file*).
2. Open het bestand op je telefoon en sta installeren toe.
3. Open de app één keer en geef toestemming voor *Apparaten in de buurt* en *Meldingen*.
4. Klaar. Wacht na het indrukken van opnemen ongeveer een seconde met praten.

Werkt het niet op jouw telefoon? Tik in de app op *Kopieer rapport* en plak het in een [issue](../../issues).

## Building

```bash
./build.sh
```

The script downloads the Android build tools if needed and builds with plain `aapt2`/`javac`/`d8`, without Gradle. Every push is also built automatically by GitHub Actions.

## License

MIT
