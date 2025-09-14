package com.example.jarvis;

import android.Manifest;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.hardware.camera2.CameraAccessException;
import android.hardware.camera2.CameraCharacteristics;
import android.hardware.camera2.CameraManager;
import android.net.Uri;
import android.os.BatteryManager;
import android.os.Build;
import android.os.Bundle;
import android.provider.AlarmClock;
import android.provider.CalendarContract;
import android.provider.ContactsContract;
import android.provider.MediaStore;
import android.provider.Settings;
import android.speech.RecognitionListener;
import android.speech.RecognizerIntent;
import android.speech.SpeechRecognizer;
import android.speech.tts.TextToSpeech;
import android.text.TextUtils;
import android.widget.Button;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;

import java.util.ArrayList;
import java.util.Locale;
import java.util.Random;

public class MainActivity extends AppCompatActivity {
    private TextView statusText;
    private Button btnStart, btnStop;
    private SpeechRecognizer speechRecognizer;
    private Intent speechIntent;
    private TextToSpeech tts;
    private SimpleIntentClassifier classifier;

    // Camera2 torch
    private CameraManager cameraManager;
    @Nullable private String torchCameraId;

    private final ActivityResultLauncher<String> micPermission =
            registerForActivityResult(
                    new ActivityResultContracts.RequestPermission(),
                    granted -> {
                        if (granted) initSpeechRecognizer();
                        else Toast.makeText(this, "Mic permission required", Toast.LENGTH_LONG).show();
                    }
            );

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        statusText = findViewById(R.id.statusText);
        btnStart = findViewById(R.id.btnStart);
        btnStop  = findViewById(R.id.btnStop);

        classifier = new SimpleIntentClassifier();

        tts = new TextToSpeech(this, status -> {
            if (status == TextToSpeech.SUCCESS) {
                tts.setLanguage(Locale.US);
                tts.setSpeechRate(0.9f);
            }
        });

        btnStart.setOnClickListener(v -> startListening());
        btnStop.setOnClickListener (v -> stopListening());

        // Init SpeechRecognizer permission
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO)
                == PackageManager.PERMISSION_GRANTED) {
            initSpeechRecognizer();
        } else {
            micPermission.launch(Manifest.permission.RECORD_AUDIO);
        }

        // Init Camera2 torch
        cameraManager = (CameraManager) getSystemService(CAMERA_SERVICE);
        try {
            for (String id : cameraManager.getCameraIdList()) {
                CameraCharacteristics cc = cameraManager.getCameraCharacteristics(id);
                Boolean hasFlash = cc.get(CameraCharacteristics.FLASH_INFO_AVAILABLE);
                if (Boolean.TRUE.equals(hasFlash)) {
                    torchCameraId = id;
                    break;
                }
            }
        } catch (CameraAccessException e) {
            torchCameraId = null;
        }
    }

    private void initSpeechRecognizer() {
        speechRecognizer = SpeechRecognizer.createSpeechRecognizer(this);
        speechRecognizer.setRecognitionListener(new RecognitionListener() {
            @Override public void onReadyForSpeech(Bundle params) {
                runOnUiThread(() -> statusText.setText("Listening…"));
            }
            @Override public void onResults(Bundle results) {
                ArrayList<String> matches =
                        results.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION);
                String text = (matches!=null && !matches.isEmpty()) ? matches.get(0) : "";
                runOnUiThread(() -> statusText.setText("Heard: " + text));

                String lower = text.toLowerCase(Locale.getDefault()).trim();
                if (!lower.startsWith("jarvis ")) {
                    statusText.append("\n(Waiting for \"Jarvis\" wake word)");
                    speak("Say Jarvis before a command");
                    return;
                }
                String command = lower.substring("jarvis ".length()).trim();

                SimpleIntentClassifier.Result r = classifier.classify(command);
                runOnUiThread(() -> statusText.append("\nIntent: " + r.intent + (r.slot != null ? (" | slot: " + r.slot) : "")));
                handleIntent(r.intent, r.slot != null ? r.slot : command);
            }
            @Override public void onPartialResults(Bundle partialResults) {}
            @Override public void onError(int error) {
                runOnUiThread(() -> statusText.setText("Error: " + error));
            }
            @Override public void onEvent(int eventType, Bundle params) {}
            @Override public void onBeginningOfSpeech() {}
            @Override public void onBufferReceived(byte[] buffer) {}
            @Override public void onEndOfSpeech() {}
            @Override public void onRmsChanged(float rmsdB) {}
        });

        speechIntent = new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH);
        speechIntent.putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                RecognizerIntent.LANGUAGE_MODEL_FREE_FORM);
        speechIntent.putExtra(RecognizerIntent.EXTRA_LANGUAGE,
                Locale.getDefault());
    }

    private void startListening() {
        if (speechRecognizer != null) {
            speechRecognizer.startListening(speechIntent);
            statusText.setText("Listening…");
            speak("I'm listening");
        }
    }
    private void stopListening() {
        if (speechRecognizer != null) {
            speechRecognizer.stopListening();
            statusText.setText("Stopped");
            speak("Goodbye");
        }
    }

    private void handleIntent(String intent, String text) {
        switch (intent) {
            case "open_whatsapp":      launchApp("com.whatsapp", "WhatsApp"); break;
            case "open_chrome":        launchApp("com.android.chrome", "Chrome"); break;
            case "open_calculator":    tryCalculatorLaunch(); break;
            case "open_camera":        tryCameraLaunch(); break;
            case "open_contacts":      openContacts(); break;
            case "open_calllog":       openCallLog(); break;
            case "open_settings":      openSettings(); break;
            case "open_wifi_settings": openSettingsAction(Settings.ACTION_WIFI_SETTINGS, "Opening WiFi settings"); break;
            case "open_bluetooth_settings": openSettingsAction(Settings.ACTION_BLUETOOTH_SETTINGS, "Opening Bluetooth settings"); break;
            case "open_location_settings": openSettingsAction(Settings.ACTION_LOCATION_SOURCE_SETTINGS, "Opening Location settings"); break;
            case "call_contact":       callDynamic(text); break;
            case "message_contact":    messageDynamic(text); break;
            case "open_website":       openWebsite(text); break;
            case "play_music":         tryMusicLaunch(); break;
            case "query_time":         speakTime(); break;
            case "query_date":         speakDate(); break;
            case "query_weather":      openWebOrSay("https://www.weather.com", "Opening weather website"); break;
            case "add_calendar_event": addCalendarEvent(text); break;
            case "do_calculation":     doCalculation(text); break;
            case "flashlight_on":      toggleFlashlight(true); break;
            case "flashlight_off":     toggleFlashlight(false); break;
            case "battery_status":     checkBattery(); break;
            case "wifi_status":        checkWifi(); break;
            case "mute_phone":         mutePhone(true); break;
            case "unmute_phone":       mutePhone(false); break;
            case "set_timer":          setTimer(text); break;
            case "change_wallpaper":   openImplicit(new Intent(Intent.ACTION_SET_WALLPAPER), "Opening wallpaper picker", "No wallpaper picker available"); break;
            case "help":               speakHelp(); break;
            case "say_joke":           sayJoke(); break;
            case "stop":               stopListening(); break;
            case "open_youtube":       launchApp("com.google.android.youtube", "YouTube"); break;
            default:                   speak("Command not recognized"); break;
        }
    }

    // Launch app by package, returns success
    private boolean launchApp(String pkg, String label) {
        Intent intent = getPackageManager().getLaunchIntentForPackage(pkg);
        if (intent != null) {
            startActivity(intent);
            speak("Opening " + label);
            return true;
        } else {
            speak(label + " is not installed on this device");
            return false;
        }
    }

    private void tryCalculatorLaunch() {
        String[] pkgs = {
                "com.android.calculator2",
                "com.google.android.calculator",
                "com.sec.android.app.popupcalculator"
        };
        for (String pkg : pkgs) {
            if (launchApp(pkg, "Calculator")) return;
        }
        speak("No calculator app found");
    }

    private void tryMusicLaunch() {
        String[] pkgs = {
                "com.spotify.music",
                "com.google.android.music",
                "com.android.music"
        };
        for (String pkg : pkgs) {
            if (launchApp(pkg, "Music")) return;
        }
        Intent musicIntent = new Intent(MediaStore.INTENT_ACTION_MUSIC_PLAYER);
        openImplicit(musicIntent, "Opening music player", "No music player found");
    }

    private void tryCameraLaunch() {
        Intent intent = new Intent(MediaStore.ACTION_IMAGE_CAPTURE);
        openImplicit(intent, "Opening camera", "No camera app available");
    }

    private void openImplicit(Intent intent, String okMsg, String failMsg) {
        if (intent.resolveActivity(getPackageManager()) != null) {
            startActivity(intent);
            speak(okMsg);
        } else {
            speak(failMsg);
        }
    }

    private void openWebOrSay(String url, String okMsg) {
        Intent i = new Intent(Intent.ACTION_VIEW, Uri.parse(url));
        openImplicit(i, okMsg, "No browser available");
    }

    private void callDynamic(String who) {
        // If looks like a number (digits, +, spaces), call directly; else inform lookup not implemented yet.
        String cleaned = who.replaceAll("[^0-9+]", "");
        if (!TextUtils.isEmpty(cleaned) && cleaned.matches("^\\+?\\d{6,}$")) {
            callContact(cleaned);
            return;
        }
        speak("Contact lookup by name not implemented yet");
    }

    private void callContact(String number) {
        Intent intent = new Intent(Intent.ACTION_CALL, Uri.parse("tel:" + number));
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.CALL_PHONE) ==
                PackageManager.PERMISSION_GRANTED) {
            startActivity(intent);
            speak("Calling now");
        } else {
            speak("Call permission needed");
        }
    }

    private void messageDynamic(String message) {
        // Simple demo: try WhatsApp prefilled link if installed, else SMS view
        if (!TextUtils.isEmpty(message)) {
            // WhatsApp deep link without picking contact (just text)
            try {
                Intent i = new Intent(Intent.ACTION_VIEW, Uri.parse("https://wa.me/?text=" + Uri.encode(message)));
                if (i.resolveActivity(getPackageManager()) != null) {
                    startActivity(i);
                    speak("Composing WhatsApp message");
                    return;
                }
            } catch (Exception ignored) {}
            // SMS compose fallback
            Intent sms = new Intent(Intent.ACTION_VIEW, Uri.parse("sms:"));
            sms.putExtra("sms_body", message);
            openImplicit(sms, "Composing SMS", "No messaging app found");
        } else {
            speak("Please say the message text");
        }
    }

    private void openContacts() {
        openImplicit(new Intent(Intent.ACTION_VIEW, ContactsContract.Contacts.CONTENT_URI),
                "Opening contacts", "Contacts app not available");
    }
    private void openCallLog() {
        openImplicit(new Intent(Intent.ACTION_VIEW, Uri.parse("content://call_log/calls")),
                "Opening call log", "Call log not available");
    }
    private void openSettings() {
        openImplicit(new Intent(Settings.ACTION_SETTINGS), "Opening settings", "Settings not available");
    }
    private void openSettingsAction(String action, String okMsg) {
        openImplicit(new Intent(action), okMsg, "Settings screen not available");
    }

    private void speakTime() {
        String time = new java.text.SimpleDateFormat("HH:mm", Locale.getDefault())
                .format(new java.util.Date());
        speak("The time is " + time.replace(":", " "));
    }
    private void speakDate() {
        String date = new java.text.SimpleDateFormat("EEEE, MMM d, yyyy", Locale.getDefault())
                .format(new java.util.Date());
        speak("Today is " + date);
    }
    private void addCalendarEvent(String desc) {
        Intent intent = new Intent(Intent.ACTION_INSERT)
                .setData(CalendarContract.Events.CONTENT_URI)
                .putExtra(CalendarContract.Events.TITLE, "New event")
                .putExtra(CalendarContract.Events.DESCRIPTION, desc == null ? "" : desc);
        openImplicit(intent, "Opening calendar to add event", "No calendar app found");
    }

    private void doCalculation(String expr) {
        if (expr == null) {
            speak("Could not calculate");
            return;
        }

        String e = expr.trim();
        try {
            // Very simple keyword-based parser: supports "a plus b", "a minus b", "a times b", "a divide b"
            if (e.contains(" plus ")) {
                String[] p = e.split("\\s*plus\\s*");
                int a = Integer.parseInt(p[0].trim());
                int b = Integer.parseInt(p[1].trim());
                speak("Result is " + (a + b));
            } else if (e.contains(" minus ")) {
                String[] p = e.split("\\s*minus\\s*");
                int a = Integer.parseInt(p[0].trim());
                int b = Integer.parseInt(p[1].trim());
                speak("Result is " + (a - b));
            } else if (e.contains(" times ")) {
                String[] p = e.split("\\s*times\\s*");
                int a = Integer.parseInt(p[0].trim());
                int b = Integer.parseInt(p[1].trim());
                speak("Result is " + (a * b));
            } else if (e.contains(" divide ")) {
                String[] p = e.split("\\s*divide\\s*");
                int a = Integer.parseInt(p[0].trim());
                int b = Integer.parseInt(p[1].trim());
                if (b == 0) {
                    speak("Cannot divide by zero");
                } else {
                    speak("Result is " + (a / b));
                }
            } else {
                speak("Try: calculate 25 plus 13");
            }
        } catch (Exception ex) {
            speak("Could not calculate");
        }
    }

    private void toggleFlashlight(boolean on) {
        if (cameraManager == null || torchCameraId == null) {
            speak("No flashlight available");
            return;
        }
        try {
            // On Android 13+ you can optionally use turnOnTorchWithStrengthLevel(torchCameraId, level)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                cameraManager.setTorchMode(torchCameraId, on);
                speak(on ? "Flashlight on" : "Flashlight off");
            } else {
                speak("Flashlight not supported on this Android version");
            }
        } catch (CameraAccessException e) {
            speak("Unable to control flashlight");
        }
    }

    private void checkBattery() {
        BatteryManager bm = (BatteryManager) getSystemService(BATTERY_SERVICE);
        int level = bm != null ? bm.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY) : -1;
        if (level >= 0) speak("Battery is " + level + " percent");
        else speak("Battery level not available");
    }

    private void checkWifi() {
        // For a real implementation, use ConnectivityManager and NetworkCapabilities
        speak("WiFi status feature coming soon");
    }

    private void mutePhone(boolean mute) {
        // Real code needs AudioManager and policy; left as demo.
        speak(mute ? "Muted" : "Unmuted");
    }

    private void setTimer(String text) {
        // Accept minutes as digits in slot, clamp 1..720 and skip UI if supported
        int minutes;
        try {
            minutes = Math.max(1, Math.min(720, Integer.parseInt(text.replaceAll("[^0-9]", ""))));
        } catch (Exception e) {
            speak("Say a duration, like set timer for ten minutes");
            return;
        }
        Intent intent = new Intent(AlarmClock.ACTION_SET_TIMER)
                .putExtra(AlarmClock.EXTRA_LENGTH, minutes * 60)
                .putExtra(AlarmClock.EXTRA_MESSAGE, "Timer")
                .putExtra(AlarmClock.EXTRA_SKIP_UI, true);
        openImplicit(intent, "Setting a " + minutes + " minute timer", "No clock app available for timers");
    }

    private void speakHelp() {
        String help = "I can open apps, make calls, play music, check time, weather, battery, calculator, camera, contacts, calendar and more. Say Jarvis before any command.";
        speak(help);
    }

    private void sayJoke() {
        String[] jokes = {
                "Why do Java developers wear glasses? Because they don't see sharp.",
                "Knock knock! Who's there? Banana. Banana who? Jarvis never gets boring.",
                "I tried to catch some fog yesterday. I mist.",
        };
        speak(jokes[new Random().nextInt(jokes.length)]);
    }

    private void speak(String msg) {
        if (tts != null) tts.speak(msg, TextToSpeech.QUEUE_FLUSH, null, null);
    }

    private void openWebsite(String url) {
        if (url == null || url.isEmpty()) {
            speak("Please say the website");
            return;
        }
        String s = url.trim();
        if (!s.matches("^(?i)https?://.*")) s = "https://" + s;
        Intent i = new Intent(Intent.ACTION_VIEW, Uri.parse(s));
        openImplicit(i, "Opening website", "No browser available");
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (speechRecognizer != null) speechRecognizer.destroy();
        if (tts != null) tts.shutdown();
    }
}
