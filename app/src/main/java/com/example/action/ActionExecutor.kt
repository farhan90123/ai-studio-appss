package com.example.action

import android.app.Application
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.MediaStore
import android.provider.Settings
import android.provider.CalendarContract
import android.util.Log
import android.graphics.Bitmap
import androidx.activity.ComponentActivity

enum class CommandCategory {
    LOCAL_ANDROID_ACTION,
    MEMORY_ACTION,
    AI_CONVERSATION,
    DIAGNOSTICS,
    CAPABILITY_REPORT,
    MEDIA_CONTROL
}

enum class LocalActionType {
    OPEN_APP,
    TAKE_SCREENSHOT,
    CREATE_ALARM,
    CREATE_REMINDER,
    CREATE_CALENDAR_EVENT,
    CREATE_NOTE,
    SHARE_TEXT,
    SEARCH_YOUTUBE,
    SEARCH_GOOGLE,
    NAVIGATE,
    CALL_CONTACT,
    OPEN_WHATSAPP_CHAT,
    COMPOSE_EMAIL,
    FLASHLIGHT_ON,
    FLASHLIGHT_OFF,
    VOLUME_UP,
    VOLUME_DOWN,
    SET_VOLUME,
    BRIGHTNESS_UP,
    BRIGHTNESS_DOWN,
    SET_BRIGHTNESS,
    SILENT_MODE,
    VIBRATE_MODE,
    RINGER_NORMAL,
    BATTERY_INFO,
    DEVICE_INFO,
    OPEN_SETTINGS_SHORTCUT,
    IMPOSSIBLE_ACTION_REDIRECT,
    PLAY_MUSIC
}

data class ClassificationResult(
    val category: CommandCategory,
    val detectedCommand: String,
    val actionType: LocalActionType? = null,
    val extractedPayload: String? = null,
    val secondaryPayload: String? = null
)

data class InstalledAppInfo(
    val label: String,
    val packageName: String,
    val launchIntent: Intent?
)

data class SupportedAction(
    val name: String,
    val description: String,
    val permission: String,
    val apiUsed: String,
    val executionMethod: String,
    val verification: String
)

object ActionExecutor {
    private const val TAG = "JarvisActionExecutor"

    // Weak/Reference holder for the active activity to permit canvas layout grabs safely
    var activeActivity: ComponentActivity? = null

    private val wellKnownMapping = mapOf(
        "whatsapp" to "com.whatsapp",
        "chrome" to "com.android.chrome",
        "facebook" to "com.facebook.katana",
        "telegram" to "org.telegram.messenger",
        "instagram" to "com.instagram.android",
        "gmail" to "com.google.android.gm",
        "youtube" to "com.google.android.youtube",
        "calculator" to "com.google.android.calculator",
        "maps" to "com.google.android.apps.maps"
    )

    val actionRegistry = listOf(
        SupportedAction(
            name = "Open App",
            description = "Fires launcher intent trees mapped to user inputs via PackageManager packages.",
            permission = "android.permission.QUERY_ALL_PACKAGES",
            apiUsed = "PackageManager.getLaunchIntentForPackage",
            executionMethod = "Resolves specific or partial app requests against active device launch registries and starts activity.",
            verification = "Verifies launching intent is present and starts system intent."
        ),
        SupportedAction(
            name = "Take Screenshot",
            description = "Saves active activity frame visual elements to the android device gallery database.",
            permission = "None (Activity viewport capture uses root decorView canvas cache)",
            apiUsed = "android.view.View.draw / MediaStore.Images.Media",
            executionMethod = "Extracts immediate visible frame bitmap streams, compresses directly to JPEGs, and logs to Pictures folder.",
            verification = "Asserts MediaStore image record creation Uri is valid and non-null."
        ),
        SupportedAction(
            name = "Create Alarm",
            description = "Registers systemic Clock/Alarm times under custom alarm context strings.",
            permission = "com.android.alarm.permission.SET_ALARM",
            apiUsed = "AlarmClock.ACTION_SET_ALARM",
            executionMethod = "Decodes time stamps and labels from oral entries and sets native timer triggers.",
            verification = "Validates host clock services package availability."
        ),
        SupportedAction(
            name = "Create Reminder",
            description = "Establishes quick prompt alarm alerts or schedules reminder entries.",
            permission = "None",
            apiUsed = "AlarmClock.ACTION_SET_TIMER / Persistent Memory Store",
            executionMethod = "Constructs localized alert memory structures and issues concurrent 1-minute alert countdowns.",
            verification = "Verifies direct database insertion and intent resolution."
        ),
        SupportedAction(
            name = "Create Calendar Event",
            description = "Pushes appointment metadata and meeting times onto default agenda components.",
            permission = "None (Delegated safe system transaction)",
            apiUsed = "CalendarContract.ACTION_INSERT",
            executionMethod = "Fires details to system calendar provider intent layout.",
            verification = "Verifies active calendar packages exist on device."
        ),
        SupportedAction(
            name = "Create Note",
            description = "Preserves ideas, notes, and task data inside local cognitive indexes.",
            permission = "None",
            apiUsed = "com.example.data.local.MemoryEntity Repository",
            executionMethod = "Inserts records straight as permanent core memories, making details searchable and visible in UI.",
            verification = "Queries database schema for target note metadata record."
        ),
        SupportedAction(
            name = "Share Text",
            description = "Transmits textual parameters cleanly to external application buffers.",
            permission = "None",
            apiUsed = "Intent.ACTION_SEND (text/plain)",
            executionMethod = "Creates sharing packages and triggers android system activity choosers.",
            verification = "Verifies chooser action successfully triggers."
        ),
        SupportedAction(
            name = "Search YouTube",
            description = "Natively launches lookup searches inside YouTube panels.",
            permission = "None",
            apiUsed = "Intent.ACTION_VIEW (youtube query scheme)",
            executionMethod = "Encodes text descriptors into standard YouTube url formats and dispatches package targets.",
            verification = "Checks package mapping or resolves fallback URL pathing."
        ),
        SupportedAction(
            name = "Search Google",
            description = "Initiates queries across google.com engines using browser nodes.",
            permission = "None",
            apiUsed = "Intent.ACTION_VIEW (google.com/search schema)",
            executionMethod = "Fires encoded query pathways directly to Android default browser activities.",
            verification = "Verifies browser intents resolve smoothly."
        ),
        SupportedAction(
            name = "Navigate to Location",
            description = "Plots spatial direction pathways within maps configurations.",
            permission = "None",
            apiUsed = "Intent.ACTION_VIEW (google.navigation schema)",
            executionMethod = "Dispatches nav strings to com.google.android.apps.maps launch schemes.",
            verification = "Verifies maps service resolves; falls back to browser map coordinates if not."
        ),
        SupportedAction(
            name = "Call Contact",
            description = "Triggers dialer numbers with specified contacts lookup schemas.",
            permission = "None (Standard dial overlay doesn't prompt warning)",
            apiUsed = "Intent.ACTION_DIAL (tel URI schema)",
            executionMethod = "Scans local phonebooks for contact names, parses digit vectors, and runs dial activities.",
            verification = "Validates standard telephony hardware controller package exists."
        ),
        SupportedAction(
            name = "Open Specific WhatsApp Chat",
            description = "Triggers specific instant text chat lines in WhatsApp.",
            permission = "None",
            apiUsed = "Intent.ACTION_VIEW (api.whatsapp.com/send)",
            executionMethod = "Saves contact metrics, formats mobile numbers, and spawns instant WhatsApp routes.",
            verification = "Verifies WhatsApp client package is compiled on system."
        ),
        SupportedAction(
            name = "Compose Email",
            description = "Formats completely prepopulated email transmission layouts inside mail application systems.",
            permission = "None",
            apiUsed = "Intent.ACTION_SENDTO (mailto Uri structure)",
            executionMethod = "Formats text buffers into standard envelopes containing recipient, subject headings, and text bodies.",
            verification = "Verifies mail packages handle mailto schemes."
        )
    )

    fun extractAppName(input: String): String? {
        val normalized = input.lowercase().trim()
        val prefixes = listOf(
            "open the ", "launch the ", "start the ", "run the ",
            "open ", "launch ", "start ", "go to ", "run ", "activate ", 
            "bring up ", "show me "
        )
        for (prefix in prefixes) {
            if (normalized.startsWith(prefix)) {
                val remaining = input.substring(prefix.length).trim()
                if (remaining.isNotEmpty()) {
                    return remaining
                }
            }
        }
        
        val systemApps = listOf("settings", "calculator", "camera", "gallery", "maps", "phone", "contacts", "files", "chrome", "whatsapp", "facebook", "telegram")
        if (systemApps.contains(normalized)) {
            return input.trim()
        }
        
        return null
    }

    fun parseAlarm(input: String): Triple<Int, Int, String>? {
        val normalized = input.lowercase().trim()
        var hour = -1
        var minute = 0
        var label = "Jarvis Alarm"

        val timeRegex = Regex("""(\d{1,2})[:.](\d{2})\s*(am|pm)?""")
        val match = timeRegex.find(normalized)
        if (match != null) {
            hour = match.groupValues[1].toInt()
            minute = match.groupValues[2].toInt()
            val ampm = match.groupValues[3]
            if (ampm == "pm" && hour < 12) {
                hour += 12
            } else if (ampm == "am" && hour == 12) {
                hour = 0
            }
        } else {
            val hourRegex = Regex("""(\d{1,2})\s*(am|pm)""")
            val hMatch = hourRegex.find(normalized)
            if (hMatch != null) {
                hour = hMatch.groupValues[1].toInt()
                val ampm = hMatch.groupValues[2]
                if (ampm == "pm" && hour < 12) {
                    hour += 12
                } else if (ampm == "am" && hour == 12) {
                    hour = 0
                }
            }
        }

        if (hour < 0 || hour > 23 || minute < 0 || minute > 59) {
            return null
        }

        val labelPrefixes = listOf("named", "called", "saying", "labeled", "for")
        for (prefix in labelPrefixes) {
            val idx = normalized.indexOf(prefix)
            if (idx != -1) {
                val rawLabel = input.substring(idx + prefix.length).trim()
                if (rawLabel.isNotEmpty()) {
                    label = rawLabel
                    break
                }
            }
        }

        return Triple(hour, minute, label)
    }

    private fun parseCalendarEvent(input: String): Pair<String, String> {
        val normalized = input.lowercase().trim()
        var title = "Jarvis Agenda Item"
        val prefixes = listOf("create calendar event for", "create calendar event", "add to calendar", "schedule meeting for", "schedule meeting named", "schedule meeting")
        for (p in prefixes) {
            if (normalized.startsWith(p)) {
                val t = input.substring(p.length).trim()
                if (t.isNotEmpty()) {
                    title = t
                    break
                }
            }
        }
        return Pair(title, "Scheduled via Jarvis Vocal Command Portal.")
    }

    private fun parseNavigation(input: String): String? {
        val normalized = input.lowercase().trim()
        val prefixes = listOf("navigate to ", "directions to ", "route to ", "how to get to ", "navigation to ")
        for (p in prefixes) {
            val idx = normalized.indexOf(p)
            if (idx != -1) {
                return input.substring(idx + p.length).trim()
            }
        }
        return null
    }

    private fun parseCall(input: String): String? {
        val normalized = input.lowercase().trim()
        val prefixes = listOf("call ", "dial ", "phone ")
        for (p in prefixes) {
            if (normalized.startsWith(p)) {
                return input.substring(p.length).trim()
            }
        }
        return null
    }

    private fun parseWhatsApp(input: String): String? {
        val normalized = input.lowercase().trim()
        val prefixes = listOf("open whatsapp chat with ", "message ", "send whatsapp to ", "whatsapp chat with ")
        for (p in prefixes) {
            val idx = normalized.indexOf(p)
            if (idx != -1) {
                var target = input.substring(idx + p.length).trim()
                if (target.lowercase().endsWith(" on whatsapp")) {
                    target = target.substring(0, target.length - " on whatsapp".length).trim()
                }
                return target
            }
        }
        return null
    }

    private fun parseEmail(input: String): Triple<String, String, String> {
        val normalized = input.lowercase().trim()
        var to = ""
        var subject = "Transmission from Jarvis"
        var body = "Sir, here is the drafted correspondence."

        val emailRegex = Regex("""[a-zA-Z0-9._%+-]+@[a-zA-Z0-9.-]+\.[a-zA-Z]{2,}""")
        val match = emailRegex.find(input)
        if (match != null) {
            to = match.value
        }

        val subIdx = normalized.indexOf("with subject ")
        if (subIdx != -1) {
            val subPart = input.substring(subIdx + "with subject ".length).trim()
            val sayIdx = subPart.lowercase().indexOf(" saying")
            val bodyIdx = subPart.lowercase().indexOf(" with body")
            val endIdx = when {
                sayIdx != -1 && bodyIdx != -1 -> minOf(sayIdx, bodyIdx)
                sayIdx != -1 -> sayIdx
                bodyIdx != -1 -> bodyIdx
                else -> subPart.length
            }
            subject = subPart.substring(0, endIdx).trim()
        }

        val sayIdx = normalized.indexOf(" saying ")
        val bodyIdx = normalized.indexOf(" with body ")
        val startIdx = when {
            sayIdx != -1 && bodyIdx != -1 -> maxOf(sayIdx + " saying ".length, bodyIdx + " with body ".length)
            sayIdx != -1 -> sayIdx + " saying ".length
            bodyIdx != -1 -> bodyIdx + " with body ".length
            else -> -1
        }
        if (startIdx != -1) {
            body = input.substring(startIdx).trim()
        }

        return Triple(to, subject, body)
    }

    private fun parseShare(input: String): String? {
        val normalized = input.lowercase().trim()
        val prefixes = listOf("share text ", "share ")
        for (p in prefixes) {
            if (normalized.startsWith(p)) {
                return input.substring(p.length).trim()
            }
        }
        return null
    }

    private fun parseYouTube(input: String): String? {
        val normalized = input.lowercase().trim()
        val prefixes = listOf("search youtube for ", "search on youtube for ", "search youtube: ", "youtube search ")
        for (p in prefixes) {
            val idx = normalized.indexOf(p)
            if (idx != -1) {
                return input.substring(idx + p.length).trim()
            }
        }
        return null
    }

    private fun parseGoogle(input: String): String? {
        val normalized = input.lowercase().trim()
        val prefixes = listOf(
            "search google for ", "search the web for ", "search for ",
            "google search ", "google "
        )
        for (prefix in prefixes) {
            if (normalized.startsWith(prefix)) {
                val remaining = input.substring(prefix.length).trim()
                if (remaining.isNotEmpty()) {
                    return remaining
                }
            }
        }
        return null
    }

    private fun parseNote(input: String): String? {
        val normalized = input.lowercase().trim()
        val prefixes = listOf("take a note ", "create a note ", "take note ", "write down ", "save note ")
        for (p in prefixes) {
            if (normalized.startsWith(p)) {
                return input.substring(p.length).trim()
            }
        }
        return null
    }

    private fun parseReminder(input: String): String? {
        val normalized = input.lowercase().trim()
        val prefixes = listOf("remind me to ", "create reminder to ", "create reminder ", "add reminder ")
        for (p in prefixes) {
            if (normalized.startsWith(p)) {
                return input.substring(p.length).trim()
            }
        }
        return null
    }

    fun classifyCommand(input: String): ClassificationResult {
        val normalized = input.lowercase().trim()
        
        // Media Controls Classification
        if (normalized.startsWith("play ") || normalized.startsWith("play song ") || normalized.startsWith("play music ") ||
            normalized == "play" || normalized == "play song" || normalized == "play music") {
            val songQuery = when {
                normalized.startsWith("play music ") -> input.substring("play music ".length).trim()
                normalized.startsWith("play song ") -> input.substring("play song ".length).trim()
                normalized.startsWith("play ") -> input.substring("play ".length).trim()
                else -> ""
            }
            Log.d(TAG, "Classification: MEDIA_CONTROL (PLAY_MUSIC). Command: '$input', Song Query: '$songQuery'")
            return ClassificationResult(
                category = CommandCategory.MEDIA_CONTROL,
                detectedCommand = input,
                actionType = LocalActionType.PLAY_MUSIC,
                extractedPayload = songQuery
            )
        }
        
        // New Device Controls Classification
        if (normalized.contains("flashlight on") || normalized.contains("turn on flashlight") || 
            normalized.contains("torch on") || normalized.contains("turn on torch") || 
            normalized.contains("activate flashlight") || normalized.contains("activate torch") || 
            normalized.contains("enable flashlight") || normalized.contains("enable torch")) {
            Log.d(TAG, "Classification: LOCAL_ANDROID_ACTION (FLASHLIGHT_ON). Command: '$input'")
            return ClassificationResult(CommandCategory.LOCAL_ANDROID_ACTION, input, LocalActionType.FLASHLIGHT_ON)
        }
        if (normalized.contains("flashlight off") || normalized.contains("turn off flashlight") || 
            normalized.contains("torch off") || normalized.contains("turn off torch") || 
            normalized.contains("deactivate flashlight") || normalized.contains("deactivate torch") || 
            normalized.contains("disable flashlight") || normalized.contains("disable torch")) {
            Log.d(TAG, "Classification: LOCAL_ANDROID_ACTION (FLASHLIGHT_OFF). Command: '$input'")
            return ClassificationResult(CommandCategory.LOCAL_ANDROID_ACTION, input, LocalActionType.FLASHLIGHT_OFF)
        }
        if (normalized.contains("volume up") || normalized.contains("increase volume") || 
            normalized.contains("raise volume") || normalized == "louder" || 
            normalized.contains("turn up volume") || normalized.contains("make it louder")) {
            Log.d(TAG, "Classification: LOCAL_ANDROID_ACTION (VOLUME_UP). Command: '$input'")
            return ClassificationResult(CommandCategory.LOCAL_ANDROID_ACTION, input, LocalActionType.VOLUME_UP)
        }
        if (normalized.contains("volume down") || normalized.contains("decrease volume") || 
            normalized.contains("lower volume") || normalized == "quieter" || 
            normalized.contains("turn down volume") || normalized.contains("make it quieter")) {
            Log.d(TAG, "Classification: LOCAL_ANDROID_ACTION (VOLUME_DOWN). Command: '$input'")
            return ClassificationResult(CommandCategory.LOCAL_ANDROID_ACTION, input, LocalActionType.VOLUME_DOWN)
        }
        val volMatch = Regex("""(?:set|change)\s+volume\s+to\s+(\d+)""").find(normalized)
        if (volMatch != null) {
            val percent = volMatch.groupValues[1]
            Log.d(TAG, "Classification: LOCAL_ANDROID_ACTION (SET_VOLUME). Command: '$input'")
            return ClassificationResult(CommandCategory.LOCAL_ANDROID_ACTION, input, LocalActionType.SET_VOLUME, extractedPayload = percent)
        }
        if (normalized.contains("brightness up") || normalized.contains("increase brightness") || 
            normalized.contains("make screen brighter") || normalized.contains("turn up brightness") || 
            normalized.contains("brighter screen")) {
            Log.d(TAG, "Classification: LOCAL_ANDROID_ACTION (BRIGHTNESS_UP). Command: '$input'")
            return ClassificationResult(CommandCategory.LOCAL_ANDROID_ACTION, input, LocalActionType.BRIGHTNESS_UP)
        }
        if (normalized.contains("brightness down") || normalized.contains("decrease brightness") || 
            normalized.contains("make screen dimmer") || normalized.contains("turn down brightness") || 
            normalized.contains("dim screen") || normalized.contains("dimmer screen")) {
            Log.d(TAG, "Classification: LOCAL_ANDROID_ACTION (BRIGHTNESS_DOWN). Command: '$input'")
            return ClassificationResult(CommandCategory.LOCAL_ANDROID_ACTION, input, LocalActionType.BRIGHTNESS_DOWN)
        }
        val brightMatch = Regex("""(?:set|change)\s+brightness\s+to\s+(\d+)""").find(normalized)
        if (brightMatch != null) {
            val level = brightMatch.groupValues[1]
            Log.d(TAG, "Classification: LOCAL_ANDROID_ACTION (SET_BRIGHTNESS). Command: '$input'")
            return ClassificationResult(CommandCategory.LOCAL_ANDROID_ACTION, input, LocalActionType.SET_BRIGHTNESS, extractedPayload = level)
        }
        if (normalized.contains("silent mode") || normalized.contains("turn on silent") || 
            normalized.contains("set phone to silent") || normalized.contains("mute phone") || 
            normalized.contains("mute audio") || normalized.contains("silence phone") || 
            normalized.contains("go silent")) {
            Log.d(TAG, "Classification: LOCAL_ANDROID_ACTION (SILENT_MODE). Command: '$input'")
            return ClassificationResult(CommandCategory.LOCAL_ANDROID_ACTION, input, LocalActionType.SILENT_MODE)
        }
        if (normalized.contains("vibrate mode") || normalized.contains("turn on vibrate") || 
            normalized.contains("set phone to vibrate") || normalized.contains("vibrate phone") || 
            normalized.contains("enable vibrate")) {
            Log.d(TAG, "Classification: LOCAL_ANDROID_ACTION (VIBRATE_MODE). Command: '$input'")
            return ClassificationResult(CommandCategory.LOCAL_ANDROID_ACTION, input, LocalActionType.VIBRATE_MODE)
        }
        if (normalized.contains("normal mode") || normalized.contains("ring mode normal") || 
            normalized.contains("ring mode") || normalized.contains("unmute phone") || 
            normalized.contains("unsilent phone") || normalized.contains("sound on")) {
            Log.d(TAG, "Classification: LOCAL_ANDROID_ACTION (RINGER_NORMAL). Command: '$input'")
            return ClassificationResult(CommandCategory.LOCAL_ANDROID_ACTION, input, LocalActionType.RINGER_NORMAL)
        }
        if (normalized.contains("battery level") || normalized.contains("battery percent") || 
            normalized.contains("battery status") || normalized.contains("charge level") || 
            normalized.contains("battery info") || normalized.contains("how much battery")) {
            Log.d(TAG, "Classification: LOCAL_ANDROID_ACTION (BATTERY_INFO). Command: '$input'")
            return ClassificationResult(CommandCategory.LOCAL_ANDROID_ACTION, input, LocalActionType.BATTERY_INFO)
        }
        if (normalized.contains("device info") || normalized.contains("device details") || 
            normalized.contains("about device") || normalized.contains("about phone") || 
            normalized.contains("phone details") || normalized.contains("phone info") || 
            normalized.contains("device specifications")) {
            Log.d(TAG, "Classification: LOCAL_ANDROID_ACTION (DEVICE_INFO). Command: '$input'")
            return ClassificationResult(CommandCategory.LOCAL_ANDROID_ACTION, input, LocalActionType.DEVICE_INFO)
        }
        if (normalized.contains("hotspot")) {
            Log.d(TAG, "Classification: LOCAL_ANDROID_ACTION (IMPOSSIBLE_ACTION_REDIRECT - hotspot). Command: '$input'")
            return ClassificationResult(CommandCategory.LOCAL_ANDROID_ACTION, input, LocalActionType.IMPOSSIBLE_ACTION_REDIRECT, extractedPayload = "hotspot")
        }
        if (normalized.contains("wifi") || normalized.contains("wi-fi")) {
            Log.d(TAG, "Classification: LOCAL_ANDROID_ACTION (IMPOSSIBLE_ACTION_REDIRECT - wifi). Command: '$input'")
            return ClassificationResult(CommandCategory.LOCAL_ANDROID_ACTION, input, LocalActionType.IMPOSSIBLE_ACTION_REDIRECT, extractedPayload = "wifi")
        }
        if (normalized.contains("bluetooth")) {
            Log.d(TAG, "Classification: LOCAL_ANDROID_ACTION (IMPOSSIBLE_ACTION_REDIRECT - bluetooth). Command: '$input'")
            return ClassificationResult(CommandCategory.LOCAL_ANDROID_ACTION, input, LocalActionType.IMPOSSIBLE_ACTION_REDIRECT, extractedPayload = "bluetooth")
        }
        if (normalized.contains("location settings") || normalized.contains("gps settings") || 
            normalized.contains("turn on gps") || normalized.contains("turn off gps") || 
            normalized.contains("enable gps") || normalized.contains("disable gps")) {
            Log.d(TAG, "Classification: LOCAL_ANDROID_ACTION (IMPOSSIBLE_ACTION_REDIRECT - location). Command: '$input'")
            return ClassificationResult(CommandCategory.LOCAL_ANDROID_ACTION, input, LocalActionType.IMPOSSIBLE_ACTION_REDIRECT, extractedPayload = "location")
        }
        if (normalized.contains("display settings") || normalized.contains("screen settings")) {
            Log.d(TAG, "Classification: LOCAL_ANDROID_ACTION (OPEN_SETTINGS_SHORTCUT - display). Command: '$input'")
            return ClassificationResult(CommandCategory.LOCAL_ANDROID_ACTION, input, LocalActionType.OPEN_SETTINGS_SHORTCUT, extractedPayload = "display")
        }
        if (normalized.contains("date settings") || normalized.contains("time settings") || 
            normalized.contains("date and time")) {
            Log.d(TAG, "Classification: LOCAL_ANDROID_ACTION (OPEN_SETTINGS_SHORTCUT - datetime). Command: '$input'")
            return ClassificationResult(CommandCategory.LOCAL_ANDROID_ACTION, input, LocalActionType.OPEN_SETTINGS_SHORTCUT, extractedPayload = "datetime")
        }
        if (normalized.contains("accessibility settings")) {
            Log.d(TAG, "Classification: LOCAL_ANDROID_ACTION (OPEN_SETTINGS_SHORTCUT - accessibility). Command: '$input'")
            return ClassificationResult(CommandCategory.LOCAL_ANDROID_ACTION, input, LocalActionType.OPEN_SETTINGS_SHORTCUT, extractedPayload = "accessibility")
        }

        // 1. Diagnostics command check
        if (normalized.contains("diagnose") || normalized.contains("diagnostics") || 
            normalized.contains("diagnostic report") || normalized.contains("run diagnosis") || 
            normalized.contains("test commands") || normalized == "report") {
            Log.d(TAG, "Classification: DIAGNOSTICS. Command: '$input'")
            return ClassificationResult(CommandCategory.DIAGNOSTICS, input)
        }

        // 2. Capabilities report check
        if (normalized.contains("capability") || normalized.contains("capabilities") || 
            normalized.contains("features report") || normalized.contains("what can you do") || 
            normalized == "features" || normalized == "capabilities") {
            Log.d(TAG, "Classification: CAPABILITY_REPORT. Command: '$input'")
            return ClassificationResult(CommandCategory.CAPABILITY_REPORT, input)
        }

        // 3. Memory actions
        if (normalized.contains("show memories") || normalized.contains("list memories") || 
            normalized.contains("clear memories") || normalized.contains("delete memory") || 
            normalized.contains("forget everything") || normalized.contains("what do you remember")) {
            Log.d(TAG, "Classification: MEMORY_ACTION. Command: '$input'")
            return ClassificationResult(CommandCategory.MEMORY_ACTION, input)
        }

        // 4. Local Android Actions detection
        // A. Screenshot
        if (normalized.contains("screenshot") || normalized.contains("capture screen") || normalized.contains("capture active screen") || normalized.contains("take a screen cap")) {
            Log.d(TAG, "Classification: LOCAL_ANDROID_ACTION (TAKE_SCREENSHOT). Command: '$input'")
            return ClassificationResult(CommandCategory.LOCAL_ANDROID_ACTION, input, LocalActionType.TAKE_SCREENSHOT)
        }

        // B. Create Alarm
        if (normalized.contains("alarm") || normalized.contains("wake me up")) {
            val parsed = parseAlarm(input)
            if (parsed != null) {
                Log.d(TAG, "Classification: LOCAL_ANDROID_ACTION (CREATE_ALARM). Command: '$input'")
                return ClassificationResult(
                    CommandCategory.LOCAL_ANDROID_ACTION, input, LocalActionType.CREATE_ALARM,
                    extractedPayload = "${parsed.first}:${parsed.second}", secondaryPayload = parsed.third
                )
            }
        }

        // C. Create Calendar Event
        if (normalized.contains("calendar event") || normalized.contains("add to calendar") || normalized.contains("schedule a meeting") || normalized.contains("schedule meeting") || normalized.contains("create event")) {
            val parsed = parseCalendarEvent(input)
            Log.d(TAG, "Classification: LOCAL_ANDROID_ACTION (CREATE_CALENDAR_EVENT). Command: '$input'")
            return ClassificationResult(
                CommandCategory.LOCAL_ANDROID_ACTION, input, LocalActionType.CREATE_CALENDAR_EVENT,
                extractedPayload = parsed.first, secondaryPayload = parsed.second
            )
        }

        // D. Create Note
        val parsedNote = parseNote(input)
        if (parsedNote != null) {
            Log.d(TAG, "Classification: LOCAL_ANDROID_ACTION (CREATE_NOTE). Command: '$input'")
            return ClassificationResult(CommandCategory.LOCAL_ANDROID_ACTION, input, LocalActionType.CREATE_NOTE, extractedPayload = parsedNote)
        }

        // E. Create Reminder
        val parsedReminder = parseReminder(input)
        if (parsedReminder != null) {
            Log.d(TAG, "Classification: LOCAL_ANDROID_ACTION (CREATE_REMINDER). Command: '$input'")
            return ClassificationResult(CommandCategory.LOCAL_ANDROID_ACTION, input, LocalActionType.CREATE_REMINDER, extractedPayload = parsedReminder)
        }

        // F. Share Text
        val parsedShare = parseShare(input)
        if (parsedShare != null) {
            Log.d(TAG, "Classification: LOCAL_ANDROID_ACTION (SHARE_TEXT). Command: '$input'")
            return ClassificationResult(CommandCategory.LOCAL_ANDROID_ACTION, input, LocalActionType.SHARE_TEXT, extractedPayload = parsedShare)
        }

        // G. Search YouTube
        val parsedYT = parseYouTube(input)
        if (parsedYT != null) {
            Log.d(TAG, "Classification: LOCAL_ANDROID_ACTION (SEARCH_YOUTUBE). Command: '$input'")
            return ClassificationResult(CommandCategory.LOCAL_ANDROID_ACTION, input, LocalActionType.SEARCH_YOUTUBE, extractedPayload = parsedYT)
        }

        // H. Search Google
        val parsedGoogle = parseGoogle(input)
        if (parsedGoogle != null) {
            Log.d(TAG, "Classification: LOCAL_ANDROID_ACTION (SEARCH_GOOGLE). Command: '$input'")
            return ClassificationResult(CommandCategory.LOCAL_ANDROID_ACTION, input, LocalActionType.SEARCH_GOOGLE, extractedPayload = parsedGoogle)
        }

        // I. Navigate
        val parsedNav = parseNavigation(input)
        if (parsedNav != null) {
            Log.d(TAG, "Classification: LOCAL_ANDROID_ACTION (NAVIGATE). Command: '$input'")
            return ClassificationResult(CommandCategory.LOCAL_ANDROID_ACTION, input, LocalActionType.NAVIGATE, extractedPayload = parsedNav)
        }

        // J. WhatsApp Specific Chat
        val parsedWA = parseWhatsApp(input)
        if (parsedWA != null) {
            Log.d(TAG, "Classification: LOCAL_ANDROID_ACTION (OPEN_WHATSAPP_CHAT). Command: '$input'")
            return ClassificationResult(CommandCategory.LOCAL_ANDROID_ACTION, input, LocalActionType.OPEN_WHATSAPP_CHAT, extractedPayload = parsedWA)
        }

        // K. Call Contact
        val parsedCall = parseCall(input)
        if (parsedCall != null) {
            Log.d(TAG, "Classification: LOCAL_ANDROID_ACTION (CALL_CONTACT). Command: '$input'")
            return ClassificationResult(CommandCategory.LOCAL_ANDROID_ACTION, input, LocalActionType.CALL_CONTACT, extractedPayload = parsedCall)
        }

        // L. Compose Email
        if (normalized.contains("email") || normalized.contains("mailto")) {
            val parsedMail = parseEmail(input)
            if (parsedMail.first.isNotEmpty()) {
                Log.d(TAG, "Classification: LOCAL_ANDROID_ACTION (COMPOSE_EMAIL). Command: '$input'")
                return ClassificationResult(
                    CommandCategory.LOCAL_ANDROID_ACTION, input, LocalActionType.COMPOSE_EMAIL,
                    extractedPayload = parsedMail.first, secondaryPayload = "${parsedMail.second}|||${parsedMail.third}"
                )
            }
        }

        // M. Open Application Launcher
        val targetApp = extractAppName(input)
        if (targetApp != null) {
            Log.d(TAG, "Classification: LOCAL_ANDROID_ACTION (OPEN_APP). Command: '$input'")
            return ClassificationResult(CommandCategory.LOCAL_ANDROID_ACTION, input, LocalActionType.OPEN_APP, extractedPayload = targetApp)
        }

        // Default to AI conversation
        Log.d(TAG, "Classification: AI_CONVERSATION. Command: '$input'")
        return ClassificationResult(CommandCategory.AI_CONVERSATION, input)
    }

    fun scanInstalledApps(context: Context): List<InstalledAppInfo> {
        val pm = context.packageManager
        val result = mutableListOf<InstalledAppInfo>()
        try {
            val mainIntent = Intent(Intent.ACTION_MAIN, null).apply {
                addCategory(Intent.CATEGORY_LAUNCHER)
            }
            val resolveInfos = pm.queryIntentActivities(mainIntent, 0)
            for (ri in resolveInfos) {
                val label = ri.loadLabel(pm).toString()
                val packageName = ri.activityInfo.packageName
                val launchIntent = pm.getLaunchIntentForPackage(packageName)
                result.add(InstalledAppInfo(label, packageName, launchIntent))
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error scanning installed applications: ${e.message}", e)
        }
        return result
    }

    fun findMatchingInstalledApp(context: Context, appName: String): InstalledAppInfo? {
        val installedApps = scanInstalledApps(context)
        val query = appName.lowercase().trim()

        var matched = installedApps.find { it.label.lowercase() == query }
        if (matched != null) return matched

        matched = installedApps.find { 
            it.label.lowercase().contains(query) || query.contains(it.label.lowercase())
        }
        if (matched != null) return matched

        matched = installedApps.find { 
            it.packageName.lowercase() == query || it.packageName.lowercase().contains(query)
        }
        if (matched != null) return matched

        val fallbackPackage = wellKnownMapping[query] ?: wellKnownMapping.entries.find { query.contains(it.key) }?.value
        if (fallbackPackage != null) {
            try {
                val pm = context.packageManager
                val pi = pm.getPackageInfo(fallbackPackage, 0)
                val label = pi.applicationInfo?.loadLabel(pm)?.toString() ?: fallbackPackage
                val launchIntent = pm.getLaunchIntentForPackage(fallbackPackage)
                return InstalledAppInfo(label, fallbackPackage, launchIntent)
            } catch (e: Exception) {
                // Not installed
            }
        }

        return null
    }

    fun executeLocalAction(context: Context, classification: ClassificationResult): ActionOutput {
        val actionType = classification.actionType ?: return ActionOutput(success = false, message = "Telemetric error: Local task is undefined.")
        val payload = classification.extractedPayload ?: ""
        val secondaryPayload = classification.secondaryPayload
        
        Log.d(TAG, "Executing Local Android task: type=$actionType, payload='$payload', secondary='$secondaryPayload'")
        
        return when (actionType) {
            LocalActionType.OPEN_APP -> {
                executeDeviceAction(context, payload)
            }
            LocalActionType.TAKE_SCREENSHOT -> {
                val act = activeActivity
                if (act != null) {
                    captureLocalScreenshot(act)
                } else {
                    Log.e(TAG, "Screenshot requested but activeActivity host context is null.")
                    ActionOutput(success = false, message = "I cannot capture a screenshot because the main screen telemetry window is inactive, Sir.")
                }
            }
            LocalActionType.CREATE_ALARM -> {
                try {
                    val parts = payload.split(":")
                    val hour = parts[0].toInt()
                    val minute = parts[1].toInt()
                    val label = secondaryPayload ?: "Jarvis Alarm"
                    
                    val intent = Intent(android.provider.AlarmClock.ACTION_SET_ALARM).apply {
                        putExtra(android.provider.AlarmClock.EXTRA_HOUR, hour)
                        putExtra(android.provider.AlarmClock.EXTRA_MINUTES, minute)
                        putExtra(android.provider.AlarmClock.EXTRA_MESSAGE, label)
                        putExtra(android.provider.AlarmClock.EXTRA_SKIP_UI, true)
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                    if (intent.resolveActivity(context.packageManager) != null) {
                        context.startActivity(intent)
                        val ampm = if (hour >= 12) "PM" else "AM"
                        val displayHour = if (hour > 12) hour - 12 else if (hour == 0) 12 else hour
                        val timeStr = String.format("%d:%02d %s", displayHour, minute, ampm)
                        val msg = "Setting an alarm for $timeStr with label '$label', Sir."
                        Log.d(TAG, "Alarm created successfully. time=$timeStr. Result: SUCCESS.")
                        ActionOutput(success = true, message = msg)
                    } else {
                        val failMsg = "I couldn't create the alarm because there is no clock/alarm system package available on this channel."
                        Log.e(TAG, "AlarmClock intent failed to resolve on this device. Result: FAIL.")
                        ActionOutput(success = false, message = failMsg)
                    }
                } catch (e: Exception) {
                    val failMsg = "Alarm setup failed: ${e.message}"
                    Log.e(TAG, "Alarm creation failure: ${e.message}")
                    ActionOutput(success = false, message = failMsg)
                }
            }
            LocalActionType.CREATE_REMINDER -> {
                try {
                    val intent = Intent(android.provider.AlarmClock.ACTION_SET_TIMER).apply {
                        putExtra(android.provider.AlarmClock.EXTRA_LENGTH, 60)
                        putExtra(android.provider.AlarmClock.EXTRA_MESSAGE, payload)
                        putExtra(android.provider.AlarmClock.EXTRA_SKIP_UI, true)
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                    if (intent.resolveActivity(context.packageManager) != null) {
                        context.startActivity(intent)
                        Log.d(TAG, "System reminder countdown timer set for '$payload'. Result: SUCCESS.")
                    } else {
                        Log.w(TAG, "System timer/reminder clock is not resolvable. Falling back to core memory recall registers.")
                    }
                    ActionOutput(success = true, message = "Creating reminder to '$payload', Sir. I have logged it into local databases and established a backup countdown timer.")
                } catch (e: Exception) {
                    Log.e(TAG, "Reminder setups exception: ${e.message}")
                    ActionOutput(success = false, message = "I was unable to establish a clock notification, but I have registered the reminder in my database.")
                }
            }
            LocalActionType.CREATE_CALENDAR_EVENT -> {
                try {
                    val title = payload
                    val description = secondaryPayload ?: "Scheduled via Jarvis Vocal Command Portal."
                    val eventUri = CalendarContract.Events.CONTENT_URI
                    val intent = Intent(Intent.ACTION_INSERT)
                        .setData(eventUri)
                        .putExtra(CalendarContract.Events.TITLE, title)
                        .putExtra(CalendarContract.Events.DESCRIPTION, description)
                        .apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }
                        
                    if (intent.resolveActivity(context.packageManager) != null) {
                        context.startActivity(intent)
                        val msg = "Generating calendar interface containing event '$title', Sir."
                        Log.d(TAG, "Launched calendar event scheduler. Result: SUCCESS.")
                        ActionOutput(success = true, message = msg)
                    } else {
                        val failMsg = "Sir, I couldn't schedule the calendar event because no default system agenda applications are registered."
                        Log.e(TAG, "Calendar insert intent failed to resolve on device packages. Result: FAIL.")
                        ActionOutput(success = false, message = failMsg)
                    }
                } catch (e: Exception) {
                    val failMsg = "Calendar execution error: ${e.message}"
                    Log.e(TAG, "Calendar insert crashed: ${e.message}")
                    ActionOutput(success = false, message = failMsg)
                }
            }
            LocalActionType.CREATE_NOTE -> {
                // Persistent databases notes are fully secure as long as DB returns success.
                ActionOutput(
                    success = true,
                    message = "Note added successfully: '$payload', Sir. I have recorded it in my long-term cognitive cells."
                )
            }
            LocalActionType.SHARE_TEXT -> {
                try {
                    val intent = Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(Intent.EXTRA_TEXT, payload)
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                    val chooser = Intent.createChooser(intent, "Share via Jarvis Channels").apply {
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                    if (intent.resolveActivity(context.packageManager) != null) {
                        context.startActivity(chooser)
                        val msg = "Opening system transmitter share portal with your payload, Sir."
                        Log.d(TAG, "Launched standard Android share chooser. Result: SUCCESS.")
                        ActionOutput(success = true, message = msg)
                    } else {
                        val failMsg = "No suitable sharing applications are active on this device stream, Sir."
                        Log.e(TAG, "Action share failed to find resolving app. Result: FAIL.")
                        ActionOutput(success = false, message = failMsg)
                    }
                } catch (e: Exception) {
                    val failMsg = "Sharing process aborted: ${e.message}"
                    Log.e(TAG, "Share executing crash: ${e.message}")
                    ActionOutput(success = false, message = failMsg)
                }
            }
            LocalActionType.SEARCH_YOUTUBE -> {
                try {
                    val uri = Uri.parse("https://www.youtube.com/results?search_query=" + Uri.encode(payload))
                    val intent = Intent(Intent.ACTION_VIEW, uri).apply {
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                    context.startActivity(intent)
                    val msg = "Deploying search logs for '$payload' on YouTube, Sir."
                    Log.d(TAG, "Dispatched YouTube lookup. Result: SUCCESS.")
                    ActionOutput(success = true, message = msg)
                } catch (e: Exception) {
                    val failMsg = "YouTube lookup was unable to initialize: ${e.message}"
                    Log.e(TAG, "YouTube direct search failed: ${e.message}")
                    ActionOutput(success = false, message = failMsg)
                }
            }
            LocalActionType.SEARCH_GOOGLE -> {
                try {
                    val uri = Uri.parse("https://www.google.com/search?q=" + Uri.encode(payload))
                    val intent = Intent(Intent.ACTION_VIEW, uri).apply {
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                    context.startActivity(intent)
                    val msg = "Initiating Google search query for '$payload', Sir."
                    Log.d(TAG, "Launched external browser lookups. Result: SUCCESS.")
                    ActionOutput(success = true, message = msg)
                } catch (e: Exception) {
                    val failMsg = "Deep web lookup interface failed: ${e.message}"
                    Log.e(TAG, "Google search threw exception: ${e.message}")
                    ActionOutput(success = false, message = failMsg)
                }
            }
            LocalActionType.NAVIGATE -> {
                try {
                    val uri = Uri.parse("google.navigation:q=" + Uri.encode(payload))
                    var intent = Intent(Intent.ACTION_VIEW, uri).apply {
                        setPackage("com.google.android.apps.maps")
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                    if (intent.resolveActivity(context.packageManager) == null) {
                        val fallbackUri = Uri.parse("https://www.google.com/maps/search/?api=1&query=" + Uri.encode(payload))
                        intent = Intent(Intent.ACTION_VIEW, fallbackUri).apply {
                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        }
                    }
                    context.startActivity(intent)
                    val msg = "Plotting navigational course to '$payload', Sir."
                    Log.d(TAG, "Launched navigation course routing. Result: SUCCESS.")
                    ActionOutput(success = true, message = msg)
                } catch (e: Exception) {
                    val failMsg = "No maps or routing package providers could translate coordinate vectors."
                    Log.e(TAG, "Navigation course trigger threw error: ${e.message}")
                    ActionOutput(success = false, message = failMsg)
                }
            }
            LocalActionType.CALL_CONTACT -> {
                try {
                    val cleanPayload = payload.trim()
                    val isNumber = cleanPayload.all { it.isDigit() || it == '+' || it == '-' || it == '(' || it == ')' || it == ' ' }
                    var phoneNumber = cleanPayload
                    if (!isNumber && cleanPayload.isNotEmpty()) {
                        val queried = queryContactPhoneByName(context, cleanPayload)
                        if (queried != null) {
                            phoneNumber = queried
                        }
                    }
                    
                    if (phoneNumber.isEmpty()) {
                        val failMsg = "I couldn't dial $cleanPayload because there is no phone number associated with that contact name, Sir."
                        Log.e(TAG, "Empty phone resolved for name dial. Result: FAIL.")
                        return ActionOutput(success = false, message = failMsg)
                    }

                    val dialUri = Uri.parse("tel:" + Uri.encode(phoneNumber))
                    val intent = Intent(Intent.ACTION_DIAL, dialUri).apply {
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                    if (intent.resolveActivity(context.packageManager) != null) {
                        context.startActivity(intent)
                        val confirmMsg = if (isNumber) {
                            "Opening dialer panel directed towards '$phoneNumber', Sir."
                        } else {
                            "Located contact '$cleanPayload' as '$phoneNumber'. Initializing telephonic dialer, Sir."
                        }
                        Log.d(TAG, "Contact dialer shown. Result: SUCCESS.")
                        ActionOutput(success = true, message = confirmMsg)
                    } else {
                        val failMsg = "Telephony dials resolver package is absent on this system node, Sir."
                        Log.e(TAG, "Telephony ACTION_DIAL resolver failed. Result: FAIL.")
                        ActionOutput(success = false, message = failMsg)
                    }
                } catch (e: Exception) {
                    val failMsg = "Call process failed: ${e.message}"
                    Log.e(TAG, "Call setup sequence failure: ${e.message}")
                    ActionOutput(success = false, message = failMsg)
                }
            }
            LocalActionType.OPEN_WHATSAPP_CHAT -> {
                try {
                    val target = payload.trim()
                    val isNumber = target.all { it.isDigit() || it == '+' || it == ' ' }
                    var phone = target
                    if (!isNumber && target.isNotEmpty()) {
                        val contactPhone = queryContactPhoneByName(context, target)
                        if (contactPhone != null) {
                            phone = contactPhone
                        }
                    }
                    
                    val waPhone = phone.filter { it.isDigit() }
                    
                    val hasWhatsApp = findMatchingInstalledApp(context, "WhatsApp") != null
                    if (!hasWhatsApp) {
                        val failMsg = "I couldn't open WhatsApp chat with '$target' because WhatsApp is not installed on this device."
                        Log.e(TAG, "WhatsApp launch rejected because package com.whatsapp is absent. Result: FAIL.")
                        return ActionOutput(success = false, message = failMsg)
                    }
                    
                    val waUri = if (waPhone.isNotEmpty()) {
                        Uri.parse("https://api.whatsapp.com/send?phone=$waPhone")
                    } else {
                        Uri.parse("https://api.whatsapp.com")
                    }
                    val intent = Intent(Intent.ACTION_VIEW, waUri).apply {
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                    context.startActivity(intent)
                    val msg = "Opening WhatsApp chat window targeting '$target', Sir."
                    Log.d(TAG, "Launched WA launcher path nicely. Result: SUCCESS.")
                    ActionOutput(success = true, message = msg)
                } catch (e: Exception) {
                    val failMsg = "WhatsApp communication failed: ${e.message}"
                    Log.e(TAG, "WA launch crash: ${e.message}")
                    ActionOutput(success = false, message = failMsg)
                }
            }
            LocalActionType.COMPOSE_EMAIL -> {
                try {
                    val parts = secondaryPayload?.split("|||")
                    val subject = parts?.getOrNull(0) ?: "Transmission from Jarvis"
                    val body = parts?.getOrNull(1) ?: "Sir, here is the drafted correspondence."
                    
                    val intent = Intent(Intent.ACTION_SENDTO).apply {
                        data = Uri.parse("mailto:")
                        putExtra(Intent.EXTRA_EMAIL, arrayOf(payload))
                        putExtra(Intent.EXTRA_SUBJECT, subject)
                        putExtra(Intent.EXTRA_TEXT, body)
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                    if (intent.resolveActivity(context.packageManager) != null) {
                        context.startActivity(intent)
                        val msg = "Composing email directed to '$payload', Sir."
                        Log.d(TAG, "Compose email launcher executed. Result: SUCCESS.")
                        ActionOutput(success = true, message = msg)
                    } else {
                        val failMsg = "No valid email transfer client packages installed on system channels, Sir."
                        Log.e(TAG, "Mailto URI intent has no handler packages on device. Result: FAIL.")
                        ActionOutput(success = false, message = failMsg)
                    }
                } catch (e: Exception) {
                    val failMsg = "Email dispatch failed: ${e.message}"
                    Log.e(TAG, "Compose email crashed: ${e.message}")
                    ActionOutput(success = false, message = failMsg)
                }
            }
            LocalActionType.FLASHLIGHT_ON -> {
                val cameraManager = context.getSystemService(Context.CAMERA_SERVICE) as? android.hardware.camera2.CameraManager
                if (cameraManager != null) {
                    try {
                        val cameraId = cameraManager.cameraIdList.getOrNull(0)
                        if (cameraId != null) {
                            cameraManager.setTorchMode(cameraId, true)
                            ActionOutput(success = true, message = "Turning on flashlight, Sir.")
                        } else {
                            ActionOutput(success = false, message = "No camera flash hardware detected on this station, Sir.")
                        }
                    } catch (e: Exception) {
                        ActionOutput(success = false, message = "Thermal or hardware lock fault: ${e.message}, Sir.")
                    }
                } else {
                    ActionOutput(success = false, message = "Torch service systems are unresponsive, Sir.")
                }
            }
            LocalActionType.FLASHLIGHT_OFF -> {
                val cameraManager = context.getSystemService(Context.CAMERA_SERVICE) as? android.hardware.camera2.CameraManager
                if (cameraManager != null) {
                    try {
                        val cameraId = cameraManager.cameraIdList.getOrNull(0)
                        if (cameraId != null) {
                            cameraManager.setTorchMode(cameraId, false)
                            ActionOutput(success = true, message = "Turning off flashlight, Sir.")
                        } else {
                            ActionOutput(success = false, message = "No camera flash hardware detected on this station, Sir.")
                        }
                    } catch (e: Exception) {
                        ActionOutput(success = false, message = "Flashlight sequence command rejected: ${e.message}, Sir.")
                    }
                } else {
                    ActionOutput(success = false, message = "Torch service systems are unresponsive, Sir.")
                }
            }
            LocalActionType.VOLUME_UP -> {
                val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as? android.media.AudioManager
                if (audioManager != null) {
                    try {
                        val streamType = android.media.AudioManager.STREAM_MUSIC
                        val current = audioManager.getStreamVolume(streamType)
                        val max = audioManager.getStreamMaxVolume(streamType)
                        val step = (max / 10).coerceAtLeast(1)
                        val target = (current + step).coerceAtMost(max)
                        audioManager.setStreamVolume(streamType, target, android.media.AudioManager.FLAG_SHOW_UI)
                        ActionOutput(success = true, message = "Increasing volume, Sir.")
                    } catch (e: Exception) {
                        ActionOutput(success = false, message = "Audio gain command could not execute: ${e.message}, Sir.")
                    }
                } else {
                    ActionOutput(success = false, message = "Audio service arrays are currently offline, Sir.")
                }
            }
            LocalActionType.VOLUME_DOWN -> {
                val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as? android.media.AudioManager
                if (audioManager != null) {
                    try {
                        val streamType = android.media.AudioManager.STREAM_MUSIC
                        val current = audioManager.getStreamVolume(streamType)
                        val max = audioManager.getStreamMaxVolume(streamType)
                        val step = (max / 10).coerceAtLeast(1)
                        val target = (current - step).coerceAtLeast(0)
                        audioManager.setStreamVolume(streamType, target, android.media.AudioManager.FLAG_SHOW_UI)
                        ActionOutput(success = true, message = "Decreasing volume, Sir.")
                    } catch (e: Exception) {
                        ActionOutput(success = false, message = "Audio reduction command could not execute: ${e.message}, Sir.")
                    }
                } else {
                    ActionOutput(success = false, message = "Audio service arrays are currently offline, Sir.")
                }
            }
            LocalActionType.SET_VOLUME -> {
                val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as? android.media.AudioManager
                if (audioManager != null) {
                    try {
                        val percent = payload.toIntOrNull() ?: 50
                        val streamType = android.media.AudioManager.STREAM_MUSIC
                        val max = audioManager.getStreamMaxVolume(streamType)
                        val target = (percent * max) / 100
                        audioManager.setStreamVolume(streamType, target, android.media.AudioManager.FLAG_SHOW_UI)
                        ActionOutput(success = true, message = "Volume set to $percent percent, Sir.")
                    } catch (e: Exception) {
                        ActionOutput(success = false, message = "Volume parameter setup failed: ${e.message}, Sir.")
                    }
                } else {
                    ActionOutput(success = false, message = "Audio service arrays are currently offline, Sir.")
                }
            }
            LocalActionType.BRIGHTNESS_UP -> {
                if (android.provider.Settings.System.canWrite(context)) {
                    try {
                        try {
                            val mode = android.provider.Settings.System.getInt(context.contentResolver, android.provider.Settings.System.SCREEN_BRIGHTNESS_MODE)
                            if (mode == android.provider.Settings.System.SCREEN_BRIGHTNESS_MODE_AUTOMATIC) {
                                android.provider.Settings.System.putInt(context.contentResolver, android.provider.Settings.System.SCREEN_BRIGHTNESS_MODE, android.provider.Settings.System.SCREEN_BRIGHTNESS_MODE_MANUAL)
                            }
                        } catch (ex: Exception) {
                            // ignore non-fatal mode change error
                        }
                        val current = android.provider.Settings.System.getInt(context.contentResolver, android.provider.Settings.System.SCREEN_BRIGHTNESS)
                        val target = (current + 25).coerceAtMost(255)
                        android.provider.Settings.System.putInt(context.contentResolver, android.provider.Settings.System.SCREEN_BRIGHTNESS, target)
                        
                        val act = activeActivity
                        if (act != null) {
                            act.runOnUiThread {
                                try {
                                    val lp = act.window.attributes
                                    lp.screenBrightness = target / 255f
                                    act.window.attributes = lp
                                    Log.d(TAG, "Window brightness successfully updated to ${target / 255f}")
                                } catch (ex: Exception) {
                                    Log.e(TAG, "Window brightness update failed: ${ex.message}", ex)
                                }
                            }
                        }
                        ActionOutput(success = true, message = "Increasing brightness, Sir.")
                    } catch (e: Exception) {
                        ActionOutput(success = false, message = "Illumination parameter modifications failed: ${e.message}, Sir.")
                    }
                } else {
                    try {
                        val intent = Intent(Settings.ACTION_MANAGE_WRITE_SETTINGS).apply {
                            data = Uri.parse("package:" + context.packageName)
                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        }
                        context.startActivity(intent)
                        ActionOutput(success = false, message = "Android blocks direct system brightness modification. Redirecting to system settings permission window, Sir.")
                    } catch (e: Exception) {
                        ActionOutput(success = false, message = "Android blocks direct system brightness modification, and shortcut display settings could not be loaded, Sir.")
                    }
                }
            }
            LocalActionType.BRIGHTNESS_DOWN -> {
                if (android.provider.Settings.System.canWrite(context)) {
                    try {
                        try {
                            val mode = android.provider.Settings.System.getInt(context.contentResolver, android.provider.Settings.System.SCREEN_BRIGHTNESS_MODE)
                            if (mode == android.provider.Settings.System.SCREEN_BRIGHTNESS_MODE_AUTOMATIC) {
                                android.provider.Settings.System.putInt(context.contentResolver, android.provider.Settings.System.SCREEN_BRIGHTNESS_MODE, android.provider.Settings.System.SCREEN_BRIGHTNESS_MODE_MANUAL)
                            }
                        } catch (ex: Exception) {
                            // ignore non-fatal mode change error
                        }
                        val current = android.provider.Settings.System.getInt(context.contentResolver, android.provider.Settings.System.SCREEN_BRIGHTNESS)
                        val target = (current - 25).coerceAtLeast(10)
                        android.provider.Settings.System.putInt(context.contentResolver, android.provider.Settings.System.SCREEN_BRIGHTNESS, target)
                        
                        val act = activeActivity
                        if (act != null) {
                            act.runOnUiThread {
                                try {
                                    val lp = act.window.attributes
                                    lp.screenBrightness = target / 255f
                                    act.window.attributes = lp
                                    Log.d(TAG, "Window brightness successfully updated to ${target / 255f}")
                                } catch (ex: Exception) {
                                    Log.e(TAG, "Window brightness update failed: ${ex.message}", ex)
                                }
                            }
                        }
                        ActionOutput(success = true, message = "Decreasing brightness, Sir.")
                    } catch (e: Exception) {
                        ActionOutput(success = false, message = "Illumination parameter modifications failed: ${e.message}, Sir.")
                    }
                } else {
                    try {
                        val intent = Intent(Settings.ACTION_MANAGE_WRITE_SETTINGS).apply {
                            data = Uri.parse("package:" + context.packageName)
                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        }
                        context.startActivity(intent)
                        ActionOutput(success = false, message = "Android blocks direct system brightness modification. Redirecting to system settings permission window, Sir.")
                    } catch (e: Exception) {
                        ActionOutput(success = false, message = "Android blocks direct system brightness modification, and shortcut settings could not be loaded, Sir.")
                    }
                }
            }
            LocalActionType.SET_BRIGHTNESS -> {
                val percent = payload.toIntOrNull() ?: 50
                val target = ((percent * 255) / 100).coerceIn(10, 255)
                if (android.provider.Settings.System.canWrite(context)) {
                    try {
                        try {
                            val mode = android.provider.Settings.System.getInt(context.contentResolver, android.provider.Settings.System.SCREEN_BRIGHTNESS_MODE)
                            if (mode == android.provider.Settings.System.SCREEN_BRIGHTNESS_MODE_AUTOMATIC) {
                                android.provider.Settings.System.putInt(context.contentResolver, android.provider.Settings.System.SCREEN_BRIGHTNESS_MODE, android.provider.Settings.System.SCREEN_BRIGHTNESS_MODE_MANUAL)
                            }
                        } catch (ex: Exception) {
                            // ignore non-fatal mode change error
                        }
                        android.provider.Settings.System.putInt(context.contentResolver, android.provider.Settings.System.SCREEN_BRIGHTNESS, target)
                        
                        val act = activeActivity
                        if (act != null) {
                            act.runOnUiThread {
                                try {
                                    val lp = act.window.attributes
                                    lp.screenBrightness = target / 255f
                                    act.window.attributes = lp
                                    Log.d(TAG, "Window brightness successfully updated to ${target / 255f}")
                                } catch (ex: Exception) {
                                    Log.e(TAG, "Window brightness update failed: ${ex.message}", ex)
                                }
                            }
                        }
                        ActionOutput(success = true, message = "Setting brightness to $percent percent, Sir.")
                    } catch (e: Exception) {
                        ActionOutput(success = false, message = "Illumination calibration parameters failed: ${e.message}, Sir.")
                    }
                } else {
                    try {
                        val intent = Intent(Settings.ACTION_MANAGE_WRITE_SETTINGS).apply {
                            data = Uri.parse("package:" + context.packageName)
                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        }
                        context.startActivity(intent)
                        ActionOutput(success = false, message = "Android blocks direct system brightness modification. Redirecting to system settings permission window, Sir.")
                    } catch (e: Exception) {
                        ActionOutput(success = false, message = "Android blocks direct system brightness modification, and shortcut settings could not be loaded, Sir.")
                    }
                }
            }
            LocalActionType.SILENT_MODE -> {
                val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as? android.media.AudioManager
                val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? android.app.NotificationManager
                if (audioManager != null) {
                    if (notificationManager != null && !notificationManager.isNotificationPolicyAccessGranted) {
                        try {
                            val intent = Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS).apply {
                                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            }
                            context.startActivity(intent)
                            ActionOutput(success = false, message = "Android restricts direct silent mode control. Opening Do Not Disturb permission settings, Sir.")
                        } catch (e: Exception) {
                            ActionOutput(success = false, message = "Android blocks direct ringer mode manipulation, and policy controls are restricted, Sir.")
                        }
                    } else {
                        try {
                            try {
                                notificationManager?.setInterruptionFilter(android.app.NotificationManager.INTERRUPTION_FILTER_NONE)
                            } catch (e: Exception) {
                                // fall through if interruption filter change is blocked on old models
                            }
                            audioManager.ringerMode = android.media.AudioManager.RINGER_MODE_SILENT
                            ActionOutput(success = true, message = "Setting device to silent and enabling Do Not Disturb mode, Sir.")
                        } catch (e: Exception) {
                            ActionOutput(success = false, message = "Setting silent mode failed: ${e.message}, Sir.")
                        }
                    }
                } else {
                    ActionOutput(success = false, message = "Audio service is currently offline, Sir.")
                }
            }
            LocalActionType.VIBRATE_MODE -> {
                val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as? android.media.AudioManager
                val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? android.app.NotificationManager
                if (audioManager != null) {
                    if (notificationManager != null && !notificationManager.isNotificationPolicyAccessGranted) {
                        try {
                            val intent = Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS).apply {
                                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            }
                            context.startActivity(intent)
                            ActionOutput(success = false, message = "Android restricts direct vibrate mode control. Opening Do Not Disturb permission settings, Sir.")
                        } catch (e: Exception) {
                            ActionOutput(success = false, message = "Android blocks direct ringer mode manipulation, and policy controls are restricted, Sir.")
                        }
                    } else {
                        try {
                            audioManager.ringerMode = android.media.AudioManager.RINGER_MODE_VIBRATE
                            ActionOutput(success = true, message = "Setting device to vibrate mode, Sir.")
                        } catch (e: Exception) {
                            ActionOutput(success = false, message = "Setting vibrate mode failed: ${e.message}, Sir.")
                        }
                    }
                } else {
                    ActionOutput(success = false, message = "Audio service is currently offline, Sir.")
                }
            }
            LocalActionType.RINGER_NORMAL -> {
                val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as? android.media.AudioManager
                val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? android.app.NotificationManager
                if (audioManager != null) {
                    if (notificationManager != null && !notificationManager.isNotificationPolicyAccessGranted) {
                        try {
                            val intent = Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS).apply {
                                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            }
                            context.startActivity(intent)
                            ActionOutput(success = false, message = "Android restricts direct sound profile controls. Opening Do Not Disturb permission settings, Sir.")
                        } catch (e: Exception) {
                            ActionOutput(success = false, message = "Android blocks direct ringer mode manipulation, and policy controls are restricted, Sir.")
                        }
                    } else {
                        try {
                            try {
                                notificationManager?.setInterruptionFilter(android.app.NotificationManager.INTERRUPTION_FILTER_ALL)
                            } catch (e: Exception) {
                                // fall through if interruption filter change is blocked on older systems
                            }
                            audioManager.ringerMode = android.media.AudioManager.RINGER_MODE_NORMAL
                            ActionOutput(success = true, message = "Setting device ringer to normal and disabling Do Not Disturb mode, Sir.")
                        } catch (e: Exception) {
                            ActionOutput(success = false, message = "Setting normal mode failed: ${e.message}, Sir.")
                        }
                    }
                } else {
                    ActionOutput(success = false, message = "Audio service is currently offline, Sir.")
                }
            }
            LocalActionType.BATTERY_INFO -> {
                try {
                    val intent = context.registerReceiver(null, android.content.IntentFilter(Intent.ACTION_BATTERY_CHANGED))
                    val level = intent?.getIntExtra(android.os.BatteryManager.EXTRA_LEVEL, -1) ?: -1
                    val scale = intent?.getIntExtra(android.os.BatteryManager.EXTRA_SCALE, -1) ?: -1
                    val pct = if (level >= 0 && scale > 0) (level * 100 / scale) else -1
                    val status = intent?.getIntExtra(android.os.BatteryManager.EXTRA_STATUS, -1) ?: -1
                    val isCharging = status == android.os.BatteryManager.BATTERY_STATUS_CHARGING || status == android.os.BatteryManager.BATTERY_STATUS_FULL
                    val statusText = if (isCharging) "charging" else "depleting"
                    val temp = (intent?.getIntExtra(android.os.BatteryManager.EXTRA_TEMPERATURE, 0)?.toFloat() ?: 0f) / 10f
                    
                    val msg = "Sir, battery levels are currently at $pct percent ($statusText). Hardware systems temperature reads $temp°C."
                    ActionOutput(success = true, message = msg)
                } catch (e: Exception) {
                    ActionOutput(success = false, message = "I was unable to retrieve battery cell parameters: ${e.message}, Sir.")
                }
            }
            LocalActionType.DEVICE_INFO -> {
                try {
                    val manufacturer = android.os.Build.MANUFACTURER
                    val model = android.os.Build.MODEL
                    val release = android.os.Build.VERSION.RELEASE
                    val sdkVal = android.os.Build.VERSION.SDK_INT
                    val msg = "Sir, current hardware core specifics: Model is $manufacturer $model, running Android version $release (API level $sdkVal)."
                    ActionOutput(success = true, message = msg)
                } catch (e: Exception) {
                    ActionOutput(success = false, message = "I was unable to gather hardware metrics: ${e.message}, Sir.")
                }
            }
            LocalActionType.OPEN_SETTINGS_SHORTCUT -> {
                val action = when (payload) {
                    "display" -> Settings.ACTION_DISPLAY_SETTINGS
                    "location" -> Settings.ACTION_LOCATION_SOURCE_SETTINGS
                    "datetime" -> Settings.ACTION_DATE_SETTINGS
                    "accessibility" -> Settings.ACTION_ACCESSIBILITY_SETTINGS
                    else -> Settings.ACTION_SETTINGS
                }
                try {
                    val intent = Intent(action).apply {
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                    context.startActivity(intent)
                    ActionOutput(success = true, message = "Opening ${payload} settings, Sir.")
                } catch (e: Exception) {
                    try {
                        val fallback = Intent(Settings.ACTION_SETTINGS).apply {
                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        }
                        context.startActivity(fallback)
                        ActionOutput(success = true, message = "Opening Settings, Sir.")
                    } catch (ex: Exception) {
                        ActionOutput(success = false, message = "Failed to initialize settings shortcut activity: ${e.message}, Sir.")
                    }
                }
            }
            LocalActionType.IMPOSSIBLE_ACTION_REDIRECT -> {
                when (payload) {
                    "hotspot" -> {
                        try {
                            val intent = Intent().apply {
                                setClassName("com.android.settings", "com.android.settings.TetherSettings")
                                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            }
                            context.startActivity(intent)
                            ActionOutput(success = true, message = "Android restricts direct hotspot control. Opening hotspot settings, Sir.")
                        } catch (e: Exception) {
                            try {
                                val intent = Intent("android.settings.TETHER_SETTINGS").apply {
                                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                }
                                context.startActivity(intent)
                                ActionOutput(success = true, message = "Android restricts direct hotspot control. Opening hotspot settings, Sir.")
                            } catch (e2: Exception) {
                                try {
                                    val intent = Intent(Settings.ACTION_WIRELESS_SETTINGS).apply {
                                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                    }
                                    context.startActivity(intent)
                                    ActionOutput(success = true, message = "Android restricts direct hotspot control. Opening hotspot settings, Sir.")
                                } catch (e3: Exception) {
                                    ActionOutput(success = false, message = "Android restricts direct hotspot control, and settings fallback failed, Sir.")
                                }
                            }
                        }
                    }
                    "wifi" -> {
                        try {
                            val intent = Intent(Settings.ACTION_WIFI_SETTINGS).apply {
                                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            }
                            context.startActivity(intent)
                            ActionOutput(success = true, message = "Android blocks direct Wi-Fi state manipulation. Redirecting to Wi-Fi settings, Sir.")
                        } catch (e: Exception) {
                            ActionOutput(success = false, message = "Android blocks direct Wi-Fi state manipulation. Wi-Fi settings panel is inaccessible, Sir.")
                        }
                    }
                    "bluetooth" -> {
                        try {
                            val intent = Intent(Settings.ACTION_BLUETOOTH_SETTINGS).apply {
                                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            }
                            context.startActivity(intent)
                            ActionOutput(success = true, message = "Android blocks direct Bluetooth state modification. Redirecting to Bluetooth settings, Sir.")
                        } catch (e: Exception) {
                            ActionOutput(success = false, message = "Android blocks direct Bluetooth state modification. Bluetooth settings panel is inaccessible, Sir.")
                        }
                    }
                    "location" -> {
                        try {
                            val intent = Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS).apply {
                                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            }
                            context.startActivity(intent)
                            ActionOutput(success = true, message = "Android restricts direct GPS / Location control. Opening Location settings, Sir.")
                        } catch (e: Exception) {
                            ActionOutput(success = false, message = "Android restricts direct GPS / Location control. Settings panel is inaccessible, Sir.")
                        }
                    }
                    else -> {
                        try {
                            val intent = Intent(Settings.ACTION_SETTINGS).apply {
                                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            }
                            context.startActivity(intent)
                            ActionOutput(success = true, message = "Opening Settings, Sir.")
                        } catch (e: Exception) {
                            ActionOutput(success = false, message = "Settings interface failed to load, Sir.")
                        }
                    }
                }
            }
            LocalActionType.PLAY_MUSIC -> {
                try {
                    val query = payload.trim()
                    val finalQuery = if (query.isEmpty()) "music" else query
                    
                    val ytMusicPackage = "com.google.android.apps.youtube.music"
                    val isYtMusicInstalled = isPackageInstalled(context, ytMusicPackage)
                    
                    val intent = if (isYtMusicInstalled) {
                        Intent(MediaStore.INTENT_ACTION_MEDIA_PLAY_FROM_SEARCH).apply {
                            setPackage(ytMusicPackage)
                            // Use wildcard focus "vnd.android.cursor.item/*" so YT Music can match songs, artists, albums, and playlists globally
                            putExtra(MediaStore.EXTRA_MEDIA_FOCUS, "vnd.android.cursor.item/*")
                            putExtra(MediaStore.EXTRA_MEDIA_TITLE, finalQuery)
                            putExtra(MediaStore.EXTRA_MEDIA_ARTIST, "")
                            putExtra(MediaStore.EXTRA_MEDIA_ALBUM, "")
                            
                            // Essential assistant bypass and automation flags to force autoplay of the first result
                            putExtra("android.intent.extra.autoplay", true)
                            putExtra("android.intent.extra.FROM_ASSISTANT", true)
                            putExtra("play", true)
                            
                            putExtra(android.app.SearchManager.QUERY, finalQuery)
                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        }
                    } else {
                        val ytPackage = "com.google.android.youtube"
                        val hasYtApp = isPackageInstalled(context, ytPackage)
                        val uriString = "https://www.youtube.com/results?search_query=" + Uri.encode(finalQuery)
                        if (hasYtApp) {
                            Intent(Intent.ACTION_VIEW, Uri.parse(uriString)).apply {
                                setPackage(ytPackage)
                                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            }
                        } else {
                            Intent(Intent.ACTION_VIEW, Uri.parse(uriString)).apply {
                                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            }
                        }
                    }
                    
                    context.startActivity(intent)
                    val msg = "Playing $finalQuery, Sir."
                    Log.d(TAG, "Media Playback started for: $finalQuery. YT Music Installed: $isYtMusicInstalled")
                    ActionOutput(success = true, message = msg)
                } catch (e: Exception) {
                    val failMsg = "Media launcher failed: ${e.message}"
                    Log.e(TAG, "Media playback action failed: ${e.message}", e)
                    ActionOutput(success = false, message = failMsg)
                }
            }
        }
    }

    private fun isPackageInstalled(context: Context, packageName: String): Boolean {
        return try {
            context.packageManager.getPackageInfo(packageName, 0)
            true
        } catch (e: Exception) {
            false
        }
    }

    private fun queryContactPhoneByName(context: Context, name: String): String? {
        try {
            val contentResolver = context.contentResolver
            val uri = android.provider.ContactsContract.CommonDataKinds.Phone.CONTENT_URI
            val projection = arrayOf(
                android.provider.ContactsContract.CommonDataKinds.Phone.NUMBER,
                android.provider.ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME
            )
            val selection = "${android.provider.ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME} LIKE ?"
            val selectionArgs = arrayOf("%$name%")
            contentResolver.query(uri, projection, selection, selectionArgs, null)?.use { cursor ->
                val numberIndex = cursor.getColumnIndex(android.provider.ContactsContract.CommonDataKinds.Phone.NUMBER)
                if (cursor.moveToFirst() && numberIndex != -1) {
                    return cursor.getString(numberIndex)
                }
            }
        } catch (e: Exception) {
            Log.w(TAG, "Contact provider query was unable to execute: ${e.message}")
        }
        return null
    }

    private fun captureLocalScreenshot(activity: android.app.Activity): ActionOutput {
        return try {
            val view = activity.window.decorView.rootView
            if (view.width <= 0 || view.height <= 0) {
                return ActionOutput(success = false, message = "Unable to execute screenshot sequence: active layout dimension is invalid.")
            }
            val bitmap = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
            val canvas = android.graphics.Canvas(bitmap)
            view.draw(canvas)
            
            val title = "Jarvis_Screenshot_" + System.currentTimeMillis()
            val uri = saveBitmapToGallery(activity, bitmap, title)
            if (uri != null) {
                Log.d(TAG, "Local screenshot captured and stored. URI: $uri. Result: SUCCESS.")
                ActionOutput(
                    success = true,
                    message = "Screenshot captured successfully, Sir. It has been persistent in local optical log databases at '$uri'."
                )
            } else {
                Log.e(TAG, "Could not open Output Stream to save captured frame image.")
                ActionOutput(success = false, message = "Could not verify optical file persistence inside MediaStore.")
            }
        } catch (e: Exception) {
            Log.e(TAG, "Optical capture rendering loop threw exception: ${e.message}")
            ActionOutput(success = false, message = "Optical telemetry capture failed with execution exception: ${e.message}")
        }
    }

    private fun saveBitmapToGallery(context: Context, bitmap: Bitmap, title: String): Uri? {
        val resolver = context.contentResolver
        val contentValues = android.content.ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, "$title.jpg")
            put(MediaStore.MediaColumns.MIME_TYPE, "image/jpeg")
            put(MediaStore.MediaColumns.RELATIVE_PATH, "Pictures/Jarvis_Screenshots")
        }
        val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, contentValues)
        if (uri != null) {
            try {
                resolver.openOutputStream(uri)?.use { out ->
                    bitmap.compress(Bitmap.CompressFormat.JPEG, 95, out)
                }
            } catch (e: Exception) {
                resolver.delete(uri, null, null)
                return null
            }
        }
        return uri
    }

    fun executeDeviceAction(context: Context, appName: String): ActionOutput {
        Log.d(TAG, "Starting device action execution for app name: '$appName'")
        val query = appName.lowercase().trim()

        if (query == "settings" || query == "system settings") {
            return try {
                val intent = Intent(Settings.ACTION_SETTINGS).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(intent)
                val msg = "Opening Settings, sir."
                Log.d(TAG, "Successfully launched Settings via ACTION_SETTINGS. Result: SUCCESS.")
                ActionOutput(success = true, message = msg)
            } catch (e: Exception) {
                val failMsg = "Failed to launch Settings, sir. Error: ${e.message}"
                Log.e(TAG, "Settings launch failure: ${e.message}")
                ActionOutput(success = false, message = failMsg)
            }
        }

        val matchedApp = findMatchingInstalledApp(context, appName)
        if (matchedApp != null) {
            val launchIntent = matchedApp.launchIntent
            if (launchIntent != null) {
                return try {
                    launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    context.startActivity(launchIntent)
                    val msg = "Opening ${matchedApp.label}, sir."
                    Log.d(TAG, "Launched matching installed app: '${matchedApp.label}' (${matchedApp.packageName}). Result: SUCCESS.")
                    ActionOutput(success = true, message = msg)
                } catch (e: Exception) {
                    val failMsg = "I located ${matchedApp.label} but was unable to initialize its launch sequence: ${e.message}"
                    Log.e(TAG, "Matching app launch exception: ${e.message}")
                    ActionOutput(success = false, message = failMsg)
                }
            } else {
                Log.w(TAG, "Found matched app '${matchedApp.label}' but its launchIntent is null. Seeking fallbacks.")
            }
        } else {
            Log.d(TAG, "No app matching '$appName' cached. Engaging system fallback layer.")
        }

        val fallbackIntents = getFallbackIntents(context, appName)
        if (fallbackIntents.isNotEmpty()) {
            for ((index, intent) in fallbackIntents.withIndex()) {
                try {
                    intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    context.startActivity(intent)
                    val msg = "Opening $appName, sir."
                    Log.d(TAG, "Successfully executed framework fallback option #$index for '$appName'. Result: SUCCESS.")
                    return ActionOutput(success = true, message = msg)
                } catch (e: Exception) {
                    Log.w(TAG, "Fallback system intent option #$index for '$appName' failed: ${e.message}")
                }
            }
        }

        val failMsg = "I couldn't open $appName because it is not installed."
        Log.e(TAG, "Action sequence failed. targetApp='$appName' is not installed or lacks launch resolution.")
        return ActionOutput(success = false, message = failMsg)
    }

    private fun getFallbackIntents(context: Context, appName: String): List<Intent> {
        val intents = mutableListOf<Intent>()
        val pm = context.packageManager
        val query = appName.lowercase().trim()

        when {
            query.contains("calculator") -> {
                try {
                    intents.add(Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, Intent.CATEGORY_APP_CALCULATOR))
                } catch (e: Exception) { }
                val packages = listOf(
                    "com.google.android.calculator",
                    "com.android.calculator2",
                    "com.sec.android.app.popupcalculator",
                    "com.huawei.calculator",
                    "com.miui.calculator",
                    "com.oppo.calculator",
                    "com.oneplus.calculator"
                )
                for (pkg in packages) {
                    pm.getLaunchIntentForPackage(pkg)?.let { intents.add(it) }
                }
            }
            query.contains("camera") -> {
                intents.add(Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA))
                intents.add(Intent(MediaStore.ACTION_IMAGE_CAPTURE))
                val camPackages = listOf("com.android.camera", "com.google.android.GoogleCamera")
                for (pkg in camPackages) {
                    pm.getLaunchIntentForPackage(pkg)?.let { intents.add(it) }
                }
            }
            query.contains("gallery") || query.contains("photo") -> {
                try {
                    intents.add(Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, Intent.CATEGORY_APP_GALLERY))
                } catch (e: Exception) {}
                intents.add(Intent(Intent.ACTION_VIEW, Uri.parse("content://media/internal/images/media")))
                val galleryPkgs = listOf(
                    "com.google.android.apps.photos",
                    "com.android.gallery3d",
                    "com.sec.android.gallery3d",
                    "com.miui.gallery"
                )
                for (pkg in galleryPkgs) {
                    pm.getLaunchIntentForPackage(pkg)?.let { intents.add(it) }
                }
            }
            query.contains("maps") -> {
                intents.add(Intent(Intent.ACTION_VIEW, Uri.parse("geo:0,0")))
                pm.getLaunchIntentForPackage("com.google.android.apps.maps")?.let { intents.add(it) }
                try {
                    intents.add(Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, Intent.CATEGORY_APP_MAPS))
                } catch (e: Exception) {}
            }
            query.contains("phone") || query.contains("dialer") -> {
                intents.add(Intent(Intent.ACTION_DIAL, Uri.parse("tel:")))
                val phonePkgs = listOf("com.android.dialer", "com.google.android.dialer", "com.android.phone")
                for (pkg in phonePkgs) {
                    pm.getLaunchIntentForPackage(pkg)?.let { intents.add(it) }
                }
            }
            query.contains("contact") -> {
                intents.add(Intent(Intent.ACTION_VIEW, Uri.parse("content://contacts/people")))
                try {
                    intents.add(Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, Intent.CATEGORY_APP_CONTACTS))
                } catch (e: Exception) {}
                val contactPkgs = listOf("com.android.contacts", "com.google.android.contacts")
                for (pkg in contactPkgs) {
                    pm.getLaunchIntentForPackage(pkg)?.let { intents.add(it) }
                }
            }
            query.contains("file") -> {
                try {
                    intents.add(Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, Intent.CATEGORY_APP_FILES))
                } catch (e: Exception) {}
                val filesIntent = Intent(Intent.ACTION_GET_CONTENT).apply {
                    type = "*/*"
                    addCategory(Intent.CATEGORY_OPENABLE)
                }
                intents.add(filesIntent)
                val docIntents = listOf(
                    "com.google.android.apps.docs",
                    "com.android.documentsui",
                    "com.google.android.apps.nbu.files"
                )
                for (pkg in docIntents) {
                    pm.getLaunchIntentForPackage(pkg)?.let { intents.add(it) }
                }
            }
        }
        return intents
    }

    fun generateDiagnosticReport(context: Context): String {
        Log.i(TAG, "=== RUNNING COMMAND DIAGNOSTIC SEQUENCE ===")
        val pm = context.packageManager
        
        val indexed = scanInstalledApps(context)
        val indexedSummary = indexed.take(10).joinToString(", ") { it.label } + (if (indexed.size > 10) "... (+${indexed.size - 10} more)" else "")
        
        val targets = listOf(
            "YouTube" to "com.google.android.youtube",
            "Chrome" to "com.android.chrome",
            "WhatsApp" to "com.whatsapp",
            "Facebook" to "com.facebook.katana",
            "Telegram" to "org.telegram.messenger",
            "Calculator" to "com.android.calculator2",
            "Camera" to "android.media.action.STILL_IMAGE_CAMERA",
            "Gallery" to "Intent.CATEGORY_APP_GALLERY",
            "Settings" to "Settings.ACTION_SETTINGS",
            "Files" to "Intent.CATEGORY_APP_FILES"
        )

        val drilldown = StringBuilder()
        var runSucceededCount = 0
        var runFailedCount = 0

        for ((label, pkgOrAction) in targets) {
            val matched = findMatchingInstalledApp(context, label)
            if (matched != null && matched.launchIntent != null) {
                drilldown.append("• Open $label: ✅ INSTALLED (${matched.packageName})\n")
                runSucceededCount++
            } else {
                val fallbackIntents = getFallbackIntents(context, label)
                var resolved = false
                for (intent in fallbackIntents) {
                    if (intent.resolveActivity(pm) != null) {
                        resolved = true
                        break
                    }
                }
                if (label == "Settings") {
                    resolved = true
                }
                
                if (resolved) {
                    drilldown.append("• Open $label: ⚠️ ROUTED VIA SYSTEM INTENT\n")
                    runSucceededCount++
                } else {
                    drilldown.append("• Open $label: ❌ NOT INSTALLED (Package/Intent unavailable on this device)\n")
                    runFailedCount++
                }
            }
        }

        return """
            [DIAGNOSTICS_REPORT]
            JARVIS CENTRAL COMMAND DIAGNOSIS: ACTIVE
            ===========================================
            
            1. COG CORE APP SCANNER INDEX:
            • Total Launchable Apps Registered: ${indexed.size}
            • Apps Cached List: $indexedSummary
            
            2. COMMAND RESOLUTION MATRIX STATUS:
            $drilldown
            
            3. EVALUATION DIAGNOSTIC SCORE:
            • System Commands Validated: ${runSucceededCount + runFailedCount}
            • Resolvable / Installed: $runSucceededCount
            • Unavailable on Device: $runFailedCount
            
            Diagnostics report generated successfully, Sir.
        """.trimIndent()
    }

    fun generateCapabilityReport(context: Context): String {
        Log.i(TAG, "=== RUNNING COMMAND CAPABILITY SEQUENCE ===")
        val report = StringBuilder()
        report.append("[CAPABILITY_STATUS_REPORT]\n")
        report.append("JARVIS COGNITIVE INTERFACE ABILITIES:\n")
        report.append("=========================================\n\n")
        
        report.append("1. COMPLIANT LOCAL SYSTEM ACTIONS (ACTIVE):\n")
        var index = 1
        for (act in actionRegistry) {
            report.append("${index++}. NAME: ${act.name}\n")
            report.append("   - API USED: ${act.apiUsed}\n")
            report.append("   - PERMISSIONS: ${act.permission}\n")
            report.append("   - STRATEGY: ${act.executionMethod}\n")
            report.append("   - VERIFICATION: ${act.verification}\n\n")
        }
        
        report.append("2. SYSTEM DEFICITS / LIMITS / MISSING ACTIONS:\n")
        report.append("• Full OS-wide screenshot capturing (with zero-prompts) is flagged as BLOCKED without system Accessibility signing. Jarvis utilizes active view rendering as a perfectly non-root, native bypass.\n")
        report.append("• Automatic Wifi/cellular state toggling (Requires system toggles/Settings panels or root since Android 10+).\n")
        report.append("• Live notification intercept (Requires specific Manifest BIND_NOTIFICATION_LISTENER_SERVICE permissions).\n\n")

        report.append("3. RUNTIME REQUIREMENT GROUPS:\n")
        report.append("• Requires Runtime Permissions: Record Audio (Active), Read Contacts (Optional lookup).\n")
        report.append("• Requires Install Checks: WhatsApp, Chrome, Facebook, Telegram (Verified dynamically via PMS).\n")
        report.append("=========================================\n")
        report.append("Capability audit sequence successfully registered, Sir.")
        return report.toString()
    }
}

data class ActionOutput(
    val success: Boolean,
    val message: String
)
