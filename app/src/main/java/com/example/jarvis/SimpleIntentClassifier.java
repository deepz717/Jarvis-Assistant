package com.example.jarvis;

import android.util.Log;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class SimpleIntentClassifier {

    public static class Result {
        public final String intent;
        public final float confidence;
        public final String slot;

        public Result(String intent, float confidence, String slot) {
            this.intent = intent;
            this.confidence = confidence;
            this.slot = slot;
        }
    }

    // Precompile patterns for performance
    private static final Pattern P_WHATSAPP = Pattern.compile("\\b(whatsapp|what'?s app|whats app)\\b");
    private static final Pattern P_CHROME = Pattern.compile("\\b(google\\s+)?chrome\\b");
    private static final Pattern P_CALC = Pattern.compile("\\b(calculator|calc)\\b");
    private static final Pattern P_CAMERA = Pattern.compile("\\b(camera|take (?:photo|picture))\\b");
    private static final Pattern P_CONTACTS = Pattern.compile("\\b(contacts|contact list|phone book)\\b");
    private static final Pattern P_CALLLOG = Pattern.compile("\\b(call log|call history|recent calls)\\b");
    private static final Pattern P_SETTINGS = Pattern.compile("\\b(settings|system settings)\\b");
    private static final Pattern P_WIFI_SETTINGS = Pattern.compile("\\b(wifi|wi-?fi|wireless)\\b");
    private static final Pattern P_BT_SETTINGS = Pattern.compile("\\b(bluetooth|bt)\\b");
    private static final Pattern P_LOC_SETTINGS = Pattern.compile("\\b(location|gps|location services)\\b");
    private static final Pattern P_PLAY_MUSIC = Pattern.compile("\\b(play music|start music|music player|spotify)\\b");
    private static final Pattern P_TIME = Pattern.compile("\\b((what'?s?|what is) the )?time\\b|\\bcurrent time\\b");
    private static final Pattern P_DATE = Pattern.compile("\\b(today'?s )?date\\b|\\bcurrent date\\b|\\bwhat date\\b");
    private static final Pattern P_WEATHER = Pattern.compile("\\b(weather|forecast|temperature)\\b");
    private static final Pattern P_CAL_EVENT = Pattern.compile("\\b(add )?event\\b|\\bcalendar\\b|\\bschedule\\b");
    private static final Pattern P_FLASH_ON = Pattern.compile("\\b(flash(?:light)? on|turn on (?:the )?flash(?:light)?|torch on|flash on)\\b");
    private static final Pattern P_FLASH_OFF = Pattern.compile("\\b(flash(?:light)? off|turn off (?:the )?flash(?:light)?|torch off|flash off)\\b");
    private static final Pattern P_BATTERY = Pattern.compile("\\b(battery( level)?|power level)\\b");
    private static final Pattern P_WIFI_STATUS = Pattern.compile("\\b(wi-?fi status|wi-?fi connection|internet connection)\\b");
    private static final Pattern P_MUTE = Pattern.compile("\\b(mute|silent mode|do not disturb)\\b");
    private static final Pattern P_UNMUTE = Pattern.compile("\\b(unmute|sound on|normal mode)\\b");
    private static final Pattern P_WALLPAPER = Pattern.compile("\\b(wallpaper|change wallpaper|background)\\b");
    private static final Pattern P_HELP = Pattern.compile("\\b(help|commands|what can you do)\\b");
    private static final Pattern P_JOKE = Pattern.compile("\\b(joke|tell joke|funny)\\b");
    private static final Pattern P_STOP = Pattern.compile("\\b(stop|exit|quit|shutdown)\\b");
    private static final Pattern P_YOUTUBE = Pattern.compile("\\b(youtube|video|watch video)\\b");

    // Dynamic slots (tightened)
    private static final Pattern P_CALL = Pattern.compile("\\bcall\\s+(?!calculator\\b|calendar\\b)([\\p{L} .'-]+)$");
    private static final Pattern P_MESSAGE = Pattern.compile("\\b(?:message|text|sms|send(?:\\s+message|\\s+text)?)\\s+([\\p{L}0-9 .,'-]+)$");
    private static final Pattern P_NAVIGATE = Pattern.compile("\\b(?:navigate|directions|route to|drive to|go to)\\s+(.+)$");
    private static final Pattern P_OPEN_URL = Pattern.compile("\\b(?:open|browse|go to|visit)\\s+((?:https?://)?[\\w.-]+\\.[a-z]{2,}(?:/\\S*)?)(?:\\s+(?:website|site))?$");
    private static final Pattern P_CALC_EXPR = Pattern.compile("\\b(calculate|math|add|subtract|multiply|divide|plus|minus|times)\\b\\s+(.+)$");
    private static final Pattern P_TIMER = Pattern.compile("\\b(?:timer|set timer|countdown)\\b(?:\\s+for)?\\s+(\\d+)\\b");

    public Result classify(String command) {
        command = command.toLowerCase().trim();
        Log.d("JarvisAssistant", "Classifying command: " + command);

        if (P_WHATSAPP.matcher(command).find()) return new Result("open_whatsapp", 0.95f, null);
        if (P_CHROME.matcher(command).find()) return new Result("open_chrome", 0.95f, null);
        if (P_CALC.matcher(command).find()) return new Result("open_calculator", 0.9f, null);
        if (P_CAMERA.matcher(command).find()) return new Result("open_camera", 0.9f, null);
        if (P_CONTACTS.matcher(command).find()) return new Result("open_contacts", 0.85f, null);
        if (P_CALLLOG.matcher(command).find()) return new Result("open_calllog", 0.85f, null);
        if (P_SETTINGS.matcher(command).find()) return new Result("open_settings", 0.85f, null);
        if (P_WIFI_SETTINGS.matcher(command).find()) return new Result("open_wifi_settings", 0.9f, null);
        if (P_BT_SETTINGS.matcher(command).find()) return new Result("open_bluetooth_settings", 0.9f, null);
        if (P_LOC_SETTINGS.matcher(command).find()) return new Result("open_location_settings", 0.9f, null);

        Matcher m = P_CALL.matcher(command);
        if (m.find()) return new Result("call_contact", 0.85f, m.group(1).trim());

        m = P_MESSAGE.matcher(command);
        if (m.find()) return new Result("message_contact", 0.85f, m.group(1).trim());

        m = P_OPEN_URL.matcher(command);
        if (m.find()) return new Result("open_website", 0.85f, m.group(1).trim());

        if (P_PLAY_MUSIC.matcher(command).find()) return new Result("play_music", 0.85f, null);
        if (P_TIME.matcher(command).find()) return new Result("query_time", 0.95f, null);
        if (P_DATE.matcher(command).find()) return new Result("query_date", 0.95f, null);
        if (P_WEATHER.matcher(command).find()) return new Result("query_weather", 0.9f, null);

        if (P_CAL_EVENT.matcher(command).find())
            return new Result("add_calendar_event", 0.85f, command.replaceFirst("^(add )?event\\b", "").trim());

        m = P_CALC_EXPR.matcher(command);
        if (m.find()) return new Result("do_calculation", 0.9f, m.group(2).trim());

        if (P_FLASH_ON.matcher(command).find()) return new Result("flashlight_on", 0.95f, null);
        if (P_FLASH_OFF.matcher(command).find()) return new Result("flashlight_off", 0.95f, null);
        if (P_BATTERY.matcher(command).find()) return new Result("battery_status", 0.9f, null);
        if (P_WIFI_STATUS.matcher(command).find()) return new Result("wifi_status", 0.9f, null);
        if (P_MUTE.matcher(command).find()) return new Result("mute_phone", 0.85f, null);
        if (P_UNMUTE.matcher(command).find()) return new Result("unmute_phone", 0.85f, null);

        m = P_TIMER.matcher(command);
        if (m.find()) return new Result("set_timer", 0.9f, m.group(1).trim());

        if (P_WALLPAPER.matcher(command).find()) return new Result("change_wallpaper", 0.85f, null);
        if (P_HELP.matcher(command).find()) return new Result("help", 0.9f, null);
        if (P_JOKE.matcher(command).find()) return new Result("say_joke", 0.9f, null);
        if (P_STOP.matcher(command).find()) return new Result("stop", 0.9f, null);

        m = P_NAVIGATE.matcher(command);
        if (m.find()) return new Result("navigate_to", 0.85f, m.group(1).trim());

        if (P_YOUTUBE.matcher(command).find()) return new Result("open_youtube", 0.9f, null);

        if (command.startsWith("open ")) {
            String appName = command.substring(5).trim();
            if (!appName.isEmpty()) return new Result("open_app", 0.75f, appName);
        }
        m = Pattern.compile("^open\\s+(.+)$").matcher(command);
        if (m.find()) return new Result("open_app", 0.75f, m.group(1).trim());

        return new Result("unknown", 0.0f, null);
    }
}
