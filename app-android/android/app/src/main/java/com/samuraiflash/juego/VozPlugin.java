package com.samuraiflash.juego;

import android.content.Context;
import android.media.AudioDeviceInfo;
import android.media.AudioManager;
import android.os.Build;
import android.speech.tts.TextToSpeech;
import android.speech.tts.UtteranceProgressListener;
import android.speech.tts.Voice;
import com.getcapacitor.JSArray;
import com.getcapacitor.JSObject;
import com.getcapacitor.Plugin;
import com.getcapacitor.PluginCall;
import com.getcapacitor.PluginMethod;
import com.getcapacitor.annotation.CapacitorPlugin;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

// Voz del teléfono (Text-to-Speech de Android) para los diálogos del modo historia
@CapacitorPlugin(name = "Voz")
public class VozPlugin extends Plugin {
    private TextToSpeech tts;
    private boolean listo = false;
    private final Map<String, PluginCall> pendientes = new HashMap<>();
    private int n = 0;
    private Voice base = null;
    private Voice baseEn = null;
    private boolean enProbado = false;

    @Override
    public void load() {
        tts = new TextToSpeech(getContext(), status -> {
            if (status != TextToSpeech.SUCCESS) return;
            Locale[] prefs = { new Locale("es", "US"), new Locale("es", "MX"), new Locale("es", "ES"), new Locale("es") };
            for (Locale l : prefs) {
                int r = tts.setLanguage(l);
                if (r != TextToSpeech.LANG_MISSING_DATA && r != TextToSpeech.LANG_NOT_SUPPORTED) break;
            }
            tts.setOnUtteranceProgressListener(new UtteranceProgressListener() {
                @Override public void onStart(String id) {}
                @Override public void onDone(String id) { fin(id); }
                @Override public void onError(String id) { fin(id); }
                @Override public void onStop(String id, boolean interrupted) { fin(id); }
            });
            try { base = tts.getVoice(); } catch (Exception e) {}
            listo = true;
        });
    }

    private void fin(String id) {
        PluginCall c;
        synchronized (pendientes) { c = pendientes.remove(id); }
        if (c != null) c.resolve();
    }

    // ¿corre en Google Play Juegos para PC? (el juego cambia "toca" por "haz clic / pulsa ESPACIO")
    @PluginMethod
    public void esPC(PluginCall call) {
        JSObject r = new JSObject();
        boolean pc = false;
        try { pc = getContext().getPackageManager().hasSystemFeature("com.google.android.play.feature.HPE_EXPERIENCE"); } catch (Exception e) {}
        r.put("pc", pc);
        call.resolve(r);
    }

    @PluginMethod
    public void disponible(PluginCall call) {
        JSObject r = new JSObject();
        r.put("ok", listo);
        call.resolve(r);
    }

    // chat de voz: que salga por el altavoz (no por el auricular de llamadas)
    @PluginMethod
    public void altavoz(PluginCall call) {
        boolean on = Boolean.TRUE.equals(call.getBoolean("on", true));
        try {
            AudioManager am = (AudioManager) getContext().getSystemService(Context.AUDIO_SERVICE);
            if (on) {
                am.setMode(AudioManager.MODE_IN_COMMUNICATION);
                if (Build.VERSION.SDK_INT >= 31) {
                    for (AudioDeviceInfo d : am.getAvailableCommunicationDevices()) {
                        if (d.getType() == AudioDeviceInfo.TYPE_BUILTIN_SPEAKER) { am.setCommunicationDevice(d); break; }
                    }
                } else am.setSpeakerphoneOn(true);
            } else {
                if (Build.VERSION.SDK_INT >= 31) am.clearCommunicationDevice(); else am.setSpeakerphoneOn(false);
                am.setMode(AudioManager.MODE_NORMAL);
            }
        } catch (Exception e) {}
        call.resolve();
    }

    @PluginMethod
    public void hablar(PluginCall call) {
        if (!listo) { call.resolve(); return; }
        String txt = call.getString("texto", "");
        float pitch = call.getFloat("tono", 1f);
        float rate = call.getFloat("velocidad", 1f);
        float vol = Math.max(0f, Math.min(1f, call.getFloat("volumen", 1f)));
        String voz = call.getString("voz", "");
        try {
            Voice elegida = null;
            if (voz != null && !voz.isEmpty() && tts.getVoices() != null) {
                for (Voice v : tts.getVoices()) if (v.getName().equals(voz)) { elegida = v; break; }
            }
            // juego en inglés: voz inglesa del teléfono
            if (elegida == null && "en".equals(call.getString("idioma", "es"))) {
                if (!enProbado) {
                    enProbado = true;
                    int r = tts.setLanguage(Locale.US);
                    if (r == TextToSpeech.LANG_MISSING_DATA || r == TextToSpeech.LANG_NOT_SUPPORTED) r = tts.setLanguage(Locale.ENGLISH);
                    if (r != TextToSpeech.LANG_MISSING_DATA && r != TextToSpeech.LANG_NOT_SUPPORTED) { try { baseEn = tts.getVoice(); } catch (Exception e) {} }
                }
                elegida = baseEn;
            }
            if (elegida == null) elegida = base;
            if (elegida != null && !elegida.equals(tts.getVoice())) tts.setVoice(elegida);
        } catch (Exception e) {}
        tts.setPitch(Math.max(0.45f, pitch));
        tts.setSpeechRate(rate);
        String id = "v" + (n++);
        synchronized (pendientes) { pendientes.put(id, call); }
        android.os.Bundle params = new android.os.Bundle();
        params.putFloat(TextToSpeech.Engine.KEY_PARAM_VOLUME, vol);
        tts.speak(txt, TextToSpeech.QUEUE_FLUSH, params, id);
    }

    // voces en español instaladas en el teléfono (para elegir narrador y personajes)
    @PluginMethod
    public void voces(PluginCall call) {
        JSArray arr = new JSArray();
        try {
            if (listo && tts.getVoices() != null) {
                for (Voice v : tts.getVoices()) {
                    if (v.getLocale() == null || !"es".equals(v.getLocale().getLanguage())) continue;
                    if (v.getFeatures() != null && v.getFeatures().contains(TextToSpeech.Engine.KEY_FEATURE_NOT_INSTALLED)) continue;
                    JSObject o = new JSObject();
                    o.put("nombre", v.getName());
                    o.put("pais", v.getLocale().getCountry());
                    o.put("red", v.isNetworkConnectionRequired());
                    arr.put(o);
                }
            }
        } catch (Exception e) {}
        JSObject r = new JSObject();
        r.put("voces", arr);
        call.resolve(r);
    }

    @PluginMethod
    public void callar(PluginCall call) {
        if (tts != null) tts.stop();
        call.resolve();
    }

    // al salir del juego (botón de inicio, otra app) la voz se calla
    @Override
    protected void handleOnPause() {
        if (tts != null) tts.stop();
    }

    @Override
    protected void handleOnDestroy() {
        if (tts != null) { tts.stop(); tts.shutdown(); }
    }
}
