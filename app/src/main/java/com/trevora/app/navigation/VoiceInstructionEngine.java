package com.trevora.app.navigation;

import android.content.Context;
import android.content.SharedPreferences;
import android.media.AudioAttributes;
import android.media.AudioFocusRequest;
import android.media.AudioManager;
import android.os.Build;
import android.os.Bundle;
import android.speech.tts.TextToSpeech;
import android.telephony.PhoneStateListener;
import android.telephony.TelephonyManager;
import android.util.Log;

import java.util.Locale;

/**
 * TextToSpeech voice instruction engine for Trevora turn-by-turn navigation.
 * Features:
 * - Spoken upcoming turns, distance to next turn, remaining distance/ETA, arrival, rerouting.
 * - Automatic muting during incoming and active phone calls via AudioManager and TelephonyManager.
 * - Full user configuration: Voice ON/OFF, Speech Speed Rate (0.5x to 2.0x), Language (US, UK, IN, Hindi), and Speech Volume.
 * - Settings persistence via SharedPreferences.
 */
public class VoiceInstructionEngine implements TextToSpeech.OnInitListener {

    private static final String TAG = "VoiceInstructionEngine";
    private static final String PREF_NAME = "trevora_voice_settings";
    private static final String KEY_VOICE_ENABLED = "key_voice_enabled";
    private static final String KEY_SPEECH_RATE = "key_speech_rate";
    private static final String KEY_LANGUAGE = "key_language";
    private static final String KEY_VOLUME = "key_volume";

    private final Context context;
    private TextToSpeech tts;
    private AudioManager audioManager;
    private TelephonyManager telephonyManager;
    private PhoneStateListener phoneStateListener;

    private boolean isInitialized = false;
    private boolean isMuted = false;
    private boolean isCallMuted = false;

    private float speechRate = 1.0f;
    private float volumeLevel = 1.0f;
    private Locale currentLocale = Locale.US;

    private AudioManager.OnAudioFocusChangeListener audioFocusChangeListener;
    private AudioFocusRequest audioFocusRequest;

    public VoiceInstructionEngine(Context context) {
        this.context = context.getApplicationContext();
        this.audioManager = (AudioManager) this.context.getSystemService(Context.AUDIO_SERVICE);
        this.telephonyManager = (TelephonyManager) this.context.getSystemService(Context.TELEPHONY_SERVICE);

        loadPreferences();
        setupPhoneCallListener();
        setupAudioFocusListener();

        this.tts = new TextToSpeech(this.context, this);
    }

    @Override
    public void onInit(int status) {
        if (status == TextToSpeech.SUCCESS) {
            applyLanguageSettings();
            tts.setSpeechRate(speechRate);
            isInitialized = true;
            Log.i(TAG, "Voice Instruction Engine Initialized Successfully");
        } else {
            Log.e(TAG, "TTS Initialization failed with status: " + status);
        }
    }

    private void applyLanguageSettings() {
        if (tts == null) return;
        int result = tts.setLanguage(currentLocale);
        if (result == TextToSpeech.LANG_MISSING_DATA || result == TextToSpeech.LANG_NOT_SUPPORTED) {
            Log.w(TAG, "Locale " + currentLocale + " missing or not supported, falling back to Locale.US");
            tts.setLanguage(Locale.US);
        }
    }

    private void setupPhoneCallListener() {
        try {
            phoneStateListener = new PhoneStateListener() {
                @Override
                public void onCallStateChanged(int state, String phoneNumber) {
                    if (state == TelephonyManager.CALL_STATE_RINGING || state == TelephonyManager.CALL_STATE_OFFHOOK) {
                        isCallMuted = true;
                        if (tts != null) tts.stop();
                        Log.i(TAG, "Phone call active: Auto-muted navigation voice guidance");
                    } else if (state == TelephonyManager.CALL_STATE_IDLE) {
                        isCallMuted = false;
                        Log.i(TAG, "Phone call ended: Resumed navigation voice guidance");
                    }
                }
            };
            if (telephonyManager != null) {
                telephonyManager.listen(phoneStateListener, PhoneStateListener.LISTEN_CALL_STATE);
            }
        } catch (Exception e) {
            Log.w(TAG, "Could not register phone state listener", e);
        }
    }

    private void setupAudioFocusListener() {
        audioFocusChangeListener = focusChange -> {
            if (focusChange == AudioManager.AUDIOFOCUS_LOSS || focusChange == AudioManager.AUDIOFOCUS_LOSS_TRANSIENT) {
                isCallMuted = true;
                if (tts != null) tts.stop();
            } else if (focusChange == AudioManager.AUDIOFOCUS_GAIN) {
                isCallMuted = false;
            }
        };
    }

    public void speak(String text) {
        if (isMuted || isCallMuted || !isInitialized || tts == null || text == null || text.trim().isEmpty()) {
            return;
        }

        requestTemporaryAudioFocus();

        Bundle params = new Bundle();
        params.putFloat(TextToSpeech.Engine.KEY_PARAM_VOLUME, volumeLevel);
        tts.speak(text, TextToSpeech.QUEUE_ADD, params, "NavGuidance_" + System.currentTimeMillis());
    }

    private void requestTemporaryAudioFocus() {
        if (audioManager == null) return;
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                AudioAttributes playbackAttributes = new AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_ASSISTANCE_NAVIGATION_GUIDANCE)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                        .build();
                audioFocusRequest = new AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK)
                        .setAudioAttributes(playbackAttributes)
                        .setAcceptsDelayedFocusGain(false)
                        .setOnAudioFocusChangeListener(audioFocusChangeListener)
                        .build();
                audioManager.requestAudioFocus(audioFocusRequest);
            } else {
                audioManager.requestAudioFocus(audioFocusChangeListener, AudioManager.STREAM_NOTIFICATION, AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK);
            }
        } catch (Exception ignored) {}
    }

    public void announceTurn(String instruction, double distanceMeters) {
        if (instruction == null || instruction.isEmpty()) return;
        if (distanceMeters < 30) {
            speak("Turn now: " + instruction);
        } else {
            speak(String.format(Locale.US, "In %d meters, %s", Math.round(distanceMeters), instruction));
        }
    }

    public void announceNextTurnDistance(double distanceMeters) {
        if (distanceMeters > 50) {
            speak(String.format(Locale.US, "In %d meters, prepare to turn", Math.round(distanceMeters)));
        }
    }

    public void announceDistanceAndEta(double distanceKm, int etaMinutes) {
        String distStr = String.format(Locale.US, "%.1f kilometers", distanceKm);
        String etaStr = etaMinutes >= 60 ? (etaMinutes / 60) + " hours " + (etaMinutes % 60) + " minutes" : etaMinutes + " minutes";
        speak(String.format(Locale.US, "Remaining distance is %s. Estimated travel time is %s.", distStr, etaStr));
    }

    public void announceArrival(String destinationName) {
        speak("You have arrived at your destination: " + (destinationName != null ? destinationName : "Target Location"));
    }

    public void announceRerouting(String destinationName) {
        speak("Off route. Recalculating route to " + (destinationName != null ? destinationName : "destination"));
    }

    public void toggleMute() {
        setMuted(!isMuted);
    }

    public void setMuted(boolean muted) {
        this.isMuted = muted;
        if (isMuted && tts != null) {
            tts.stop();
        }
        savePreferences();
    }

    public boolean isMuted() {
        return isMuted;
    }

    public void setSpeechRate(float rate) {
        this.speechRate = Math.max(0.5f, Math.min(2.0f, rate));
        if (tts != null && isInitialized) {
            tts.setSpeechRate(this.speechRate);
        }
        savePreferences();
    }

    public float getSpeechRate() {
        return speechRate;
    }

    public void setLanguage(Locale locale) {
        if (locale != null) {
            this.currentLocale = locale;
            if (tts != null && isInitialized) {
                applyLanguageSettings();
            }
            savePreferences();
        }
    }

    public Locale getLanguage() {
        return currentLocale;
    }

    public void setVolume(float volume) {
        this.volumeLevel = Math.max(0.0f, Math.min(1.0f, volume));
        savePreferences();
    }

    public float getVolume() {
        return volumeLevel;
    }

    private void loadPreferences() {
        SharedPreferences sp = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE);
        isMuted = !sp.getBoolean(KEY_VOICE_ENABLED, true);
        speechRate = sp.getFloat(KEY_SPEECH_RATE, 1.0f);
        volumeLevel = sp.getFloat(KEY_VOLUME, 1.0f);
        String langCode = sp.getString(KEY_LANGUAGE, "en_US");

        if ("en_GB".equals(langCode)) {
            currentLocale = Locale.UK;
        } else if ("en_IN".equals(langCode)) {
            currentLocale = new Locale("en", "IN");
        } else if ("hi_IN".equals(langCode)) {
            currentLocale = new Locale("hi", "IN");
        } else {
            currentLocale = Locale.US;
        }
    }

    private void savePreferences() {
        String langCode = "en_US";
        if (Locale.UK.equals(currentLocale)) {
            langCode = "en_GB";
        } else if ("IN".equalsIgnoreCase(currentLocale.getCountry())) {
            if ("hi".equalsIgnoreCase(currentLocale.getLanguage())) {
                langCode = "hi_IN";
            } else {
                langCode = "en_IN";
            }
        }

        context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
                .edit()
                .putBoolean(KEY_VOICE_ENABLED, !isMuted)
                .putFloat(KEY_SPEECH_RATE, speechRate)
                .putFloat(KEY_VOLUME, volumeLevel)
                .putString(KEY_LANGUAGE, langCode)
                .apply();
    }

    public void shutdown() {
        if (telephonyManager != null && phoneStateListener != null) {
            try {
                telephonyManager.listen(phoneStateListener, PhoneStateListener.LISTEN_NONE);
            } catch (Exception ignored) {}
        }

        if (audioManager != null && audioFocusChangeListener != null) {
            try {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && audioFocusRequest != null) {
                    audioManager.abandonAudioFocusRequest(audioFocusRequest);
                } else {
                    audioManager.abandonAudioFocus(audioFocusChangeListener);
                }
            } catch (Exception ignored) {}
        }

        if (tts != null) {
            tts.stop();
            tts.shutdown();
            tts = null;
        }
        isInitialized = false;
    }
}

