package nl.headsetmic.app;

import android.media.AudioDeviceInfo;
import android.media.AudioManager;
import android.media.MediaRecorder;

final class Util {
    static String devType(int t) {
        switch (t) {
            case AudioDeviceInfo.TYPE_BUILTIN_MIC: return "ingebouwde mic";
            case AudioDeviceInfo.TYPE_BLUETOOTH_SCO: return "BLUETOOTH HEADSET (SCO)";
            case AudioDeviceInfo.TYPE_BLE_HEADSET: return "BLUETOOTH LE HEADSET";
            case AudioDeviceInfo.TYPE_BLUETOOTH_A2DP: return "Bluetooth A2DP (alleen geluid)";
            case AudioDeviceInfo.TYPE_BUILTIN_EARPIECE: return "oortje telefoon";
            case AudioDeviceInfo.TYPE_BUILTIN_SPEAKER: return "luidspreker";
            case AudioDeviceInfo.TYPE_WIRED_HEADSET: return "bedrade headset";
            case AudioDeviceInfo.TYPE_USB_HEADSET: return "USB headset";
            case AudioDeviceInfo.TYPE_TELEPHONY: return "telefonie";
            default: return "type " + t;
        }
    }

    static String dev(AudioDeviceInfo d) {
        if (d == null) return "geen";
        return devType(d.getType()) + " [" + d.getProductName() + "]";
    }

    static String mode(int m) {
        switch (m) {
            case AudioManager.MODE_NORMAL: return "NORMAAL";
            case AudioManager.MODE_RINGTONE: return "BELTOON";
            case AudioManager.MODE_IN_CALL: return "IN GESPREK";
            case AudioManager.MODE_IN_COMMUNICATION: return "IN COMMUNICATIE (VoIP)";
            case AudioManager.MODE_CALL_SCREENING: return "CALL SCREENING";
            default: return "modus " + m;
        }
    }

    static String source(int s) {
        switch (s) {
            case MediaRecorder.AudioSource.MIC: return "MIC";
            case MediaRecorder.AudioSource.VOICE_COMMUNICATION: return "VOICE_COMMUNICATION";
            case MediaRecorder.AudioSource.VOICE_RECOGNITION: return "VOICE_RECOGNITION";
            case MediaRecorder.AudioSource.CAMCORDER: return "CAMCORDER";
            case MediaRecorder.AudioSource.UNPROCESSED: return "UNPROCESSED";
            case MediaRecorder.AudioSource.DEFAULT: return "DEFAULT";
            default: return "bron " + s;
        }
    }
}
