package com.jarvis.ai.domain.tools

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.hardware.camera2.CameraManager
import android.media.AudioManager
import android.os.BatteryManager
import android.os.Build
import android.provider.AlarmClock
import android.provider.MediaStore
import android.provider.Settings
import androidx.core.content.getSystemService
import com.jarvis.ai.data.store.JarvisStore
import com.jarvis.ai.platform.ReminderReceiver
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Battery level and charging state. No permission needed. */
class BatteryStatusTool(private val context: Context) : JarvisTool {
    override val name = "battery_status"
    override val description = "Read the phone's battery level and charging state."
    override val inputSchema = objectSchema(emptyList())

    override suspend fun execute(args: JSONObject): String {
        val manager = context.getSystemService<BatteryManager>()
            ?: return "ERROR: Battery information is not available on this phone."
        val level = manager.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)
        val charging = manager.isCharging
        if (level !in 0..100) return "ERROR: Could not read the battery level."
        return if (charging) "Battery is $level% and the phone is charging." else "Battery is $level% and not charging."
    }
}

/** Current date and time on the phone. */
class DateTimeTool : JarvisTool {
    override val name = "get_datetime"
    override val description = "Get the current date, day and time on the phone."
    override val inputSchema = objectSchema(emptyList())

    override suspend fun execute(args: JSONObject): String {
        val formatter = SimpleDateFormat("EEEE, d MMMM yyyy, h:mm a", Locale.getDefault())
        return "Now: ${formatter.format(Date())}"
    }
}

/** Opens an installed app by its name, for example YouTube or WhatsApp. */
class OpenAppTool(private val context: Context) : JarvisTool {
    override val name = "open_app"
    override val description =
        "Open an app installed on the phone by its common name (for example YouTube, WhatsApp, Chrome, Camera, Settings, Gallery, Maps, Instagram)."
    override val inputSchema = objectSchema(
        listOf("app_name"),
        "app_name" to stringProp("App name as a person would say it"),
    )

    override suspend fun execute(args: JSONObject): String {
        val query = args.optString("app_name").trim().lowercase()
        if (query.isEmpty()) return "ERROR: No app name was given."

        val aliases = mapOf(
            "yt" to "youtube",
            "wa" to "whatsapp",
            "insta" to "instagram",
            "fb" to "facebook",
            "gmap" to "maps",
            "google maps" to "maps",
            "navigate" to "maps",
            "gpay" to "google pay",
            "google pay" to "gpay",
            "photos" to "photos",
            "gallery" to "photos",
            "browser" to "chrome",
            "play store" to "play store",
            "playstore" to "play store",
            "clock" to "clock",
            "alarm" to "clock",
        )
        val wanted = aliases[query] ?: query

        val pm = context.packageManager
        val launcher = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val apps = pm.queryIntentActivities(launcher, 0)
        val match = apps.firstOrNull { info ->
            val label = info.loadLabel(pm).toString().lowercase()
            label == wanted || label.contains(wanted) || info.activityInfo.packageName.lowercase().contains(wanted)
        } ?: return "ERROR: No app named \"${args.optString("app_name")}\" was found on this phone."

        val launch = Intent(Intent.ACTION_MAIN)
            .addCategory(Intent.CATEGORY_LAUNCHER)
            .setClassName(match.activityInfo.packageName, match.activityInfo.name)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return try {
            context.startActivity(launch)
            "Opened ${match.loadLabel(pm)}."
        } catch (e: Exception) {
            "ERROR: Could not open the app: ${e.message ?: "unknown reason"}"
        }
    }
}

/** Opens a website in the default browser. Only http and https links are allowed. */
class OpenWebsiteTool(private val context: Context) : JarvisTool {
    override val name = "open_website"
    override val description = "Open a website (http or https link) in the phone's browser."
    override val inputSchema = objectSchema(
        listOf("url"),
        "url" to stringProp("Full website address, for example https://www.youtube.com"),
    )

    override suspend fun execute(args: JSONObject): String {
        var raw = args.optString("url").trim()
        if (raw.isEmpty()) return "ERROR: No website address was given."
        if (!raw.startsWith("http://") && !raw.startsWith("https://")) raw = "https://$raw"
        val uri = try {
            android.net.Uri.parse(raw)
        } catch (_: Exception) {
            return "ERROR: That website address is not valid."
        }
        val host = uri.host.orEmpty()
        if (!host.contains('.') || uri.scheme !in listOf("http", "https")) {
            return "ERROR: That website address is not valid."
        }
        return try {
            val intent = Intent(Intent.ACTION_VIEW, uri).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(intent)
            "Opened $raw in the browser."
        } catch (e: Exception) {
            "ERROR: Could not open the browser: ${e.message ?: "no browser found"}"
        }
    }
}

/** Opens a phone Settings panel. */
class OpenSettingsTool(private val context: Context) : JarvisTool {
    override val name = "open_settings"
    override val description =
        "Open a phone settings panel. panel can be: wifi, bluetooth, location, sound, display, battery, apps, data, cast, airplane or main."
    override val inputSchema = objectSchema(
        listOf("panel"),
        "panel" to stringProp("One of: wifi, bluetooth, location, sound, display, battery, apps, data, cast, airplane, main"),
    )

    override suspend fun execute(args: JSONObject): String {
        val panel = args.optString("panel").trim().lowercase()
        val action = when (panel) {
            "wifi" -> Settings.ACTION_WIFI_SETTINGS
            "bluetooth" -> Settings.ACTION_BLUETOOTH_SETTINGS
            "location", "gps" -> Settings.ACTION_LOCATION_SOURCE_SETTINGS
            "sound", "volume" -> Settings.ACTION_SOUND_SETTINGS
            "display" -> Settings.ACTION_DISPLAY_SETTINGS
            "battery" -> Settings.ACTION_BATTERY_SAVER_SETTINGS
            "apps" -> Settings.ACTION_APPLICATION_SETTINGS
            "data", "internet" -> Settings.ACTION_DATA_ROAMING_SETTINGS
            "cast" -> Settings.ACTION_CAST_SETTINGS
            "airplane" -> Settings.ACTION_AIRPLANE_MODE_SETTINGS
            "main", "settings" -> Settings.ACTION_SETTINGS
            else -> return "ERROR: Unknown settings panel \"$panel\"."
        }
        return try {
            context.startActivity(Intent(action).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            "Opened the $panel settings panel. The user has to change the setting there."
        } catch (e: Exception) {
            "ERROR: Could not open settings: ${e.message ?: "unknown reason"}"
        }
    }
}

/** Opens the camera app. The user takes the picture in the camera app. */
class OpenCameraTool(private val context: Context) : JarvisTool {
    override val name = "open_camera"
    override val description = "Open the phone's camera app."
    override val inputSchema = objectSchema(emptyList())

    override suspend fun execute(args: JSONObject): String {
        return try {
            context.startActivity(
                Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            )
            "Camera opened."
        } catch (_: Exception) {
            try {
                context.startActivity(
                    Intent(MediaStore.ACTION_IMAGE_CAPTURE).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                )
                "Camera opened."
            } catch (e: Exception) {
                "ERROR: Could not open the camera: ${e.message ?: "unknown reason"}"
            }
        }
    }
}

/** Switches the torch (flashlight) on or off. */
class TorchTool(private val context: Context) : JarvisTool {
    override val name = "torch"
    override val description = "Switch the phone's torch (flashlight) on or off."
    override val inputSchema = objectSchema(
        listOf("on"),
        "on" to boolProp("true to switch the torch on, false to switch it off"),
    )

    override suspend fun execute(args: JSONObject): String {
        val on = args.optBoolean("on", false)
        return try {
            val manager = context.getSystemService<CameraManager>()
                ?: return "ERROR: Torch is not available on this phone."
            val id = manager.cameraIdList.firstOrNull { camId ->
                val chars = manager.getCameraCharacteristics(camId)
                    .get(android.hardware.camera2.CameraCharacteristics.FLASH_INFO_AVAILABLE)
                chars == true
            } ?: return "ERROR: This phone has no flash."
            manager.setTorchMode(id, on)
            if (on) "Torch is on." else "Torch is off."
        } catch (e: Exception) {
            "ERROR: Could not switch the torch: ${e.message ?: "camera is in use"}"
        }
    }
}

/** Sets the media volume (0 to 100). */
class VolumeTool(private val context: Context) : JarvisTool {
    override val name = "set_volume"
    override val description = "Set the phone's media volume to a percentage between 0 and 100."
    override val inputSchema = objectSchema(
        listOf("percent"),
        "percent" to intProp("Volume from 0 to 100"),
    )

    override suspend fun execute(args: JSONObject): String {
        val percent = args.optInt("percent", -1)
        if (percent !in 0..100) return "ERROR: Volume percent must be between 0 and 100."
        return try {
            val audio = context.getSystemService<AudioManager>()
                ?: return "ERROR: Audio control is not available."
            val max = audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
            val target = (max * percent / 100f).toInt().coerceIn(0, max)
            audio.setStreamVolume(AudioManager.STREAM_MUSIC, target, 0)
            "Media volume is now about $percent%."
        } catch (e: Exception) {
            "ERROR: Could not change the volume: ${e.message ?: "not allowed right now"}"
        }
    }
}

/** Opens the alarm app with a new alarm ready to save. */
class SetAlarmTool(private val context: Context) : JarvisTool {
    override val name = "set_alarm"
    override val description =
        "Create an alarm using the phone's alarm app. Use 24-hour hour and minute. Call get_datetime first if you need today's time."
    override val inputSchema = objectSchema(
        listOf("hour", "minute"),
        "hour" to intProp("Hour in 24-hour time, 0 to 23"),
        "minute" to intProp("Minute, 0 to 59"),
        "label" to stringProp("Optional short label for the alarm"),
    )

    override suspend fun execute(args: JSONObject): String {
        val hour = args.optInt("hour", -1)
        val minute = args.optInt("minute", -1)
        if (hour !in 0..23 || minute !in 0..59) return "ERROR: Give hour (0-23) and minute (0-59)."
        val label = args.optString("label").ifBlank { "JARVIS alarm" }
        return try {
            val intent = Intent(AlarmClock.ACTION_SET_ALARM)
                .putExtra(AlarmClock.EXTRA_HOUR, hour)
                .putExtra(AlarmClock.EXTRA_MINUTES, minute)
                .putExtra(AlarmClock.EXTRA_MESSAGE, label)
                .putExtra(AlarmClock.EXTRA_SKIP_UI, false)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(intent)
            val pretty = String.format(Locale.getDefault(), "%02d:%02d", hour, minute)
            "Alarm screen opened for $pretty with label \"$label\". The user confirms it in the alarm app."
        } catch (e: Exception) {
            "ERROR: Could not set the alarm: ${e.message ?: "no alarm app found"}"
        }
    }
}

/** Opens the clock app with a countdown timer ready. */
class SetTimerTool(private val context: Context) : JarvisTool {
    override val name = "set_timer"
    override val description = "Start a countdown timer in the phone's clock app."
    override val inputSchema = objectSchema(
        listOf("seconds"),
        "seconds" to intProp("Timer length in seconds"),
        "label" to stringProp("Optional short label"),
    )

    override suspend fun execute(args: JSONObject): String {
        val seconds = args.optInt("seconds", -1)
        if (seconds !in 1..86400) return "ERROR: Give seconds between 1 and 86400."
        return try {
            val intent = Intent(AlarmClock.ACTION_SET_TIMER)
                .putExtra(AlarmClock.EXTRA_LENGTH, seconds)
                .putExtra(AlarmClock.EXTRA_MESSAGE, args.optString("label").ifBlank { "JARVIS timer" })
                .putExtra(AlarmClock.EXTRA_SKIP_UI, false)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(intent)
            "Timer screen opened for $seconds seconds. The user starts it in the clock app."
        } catch (e: Exception) {
            "ERROR: Could not set the timer: ${e.message ?: "no clock app found"}"
        }
    }
}

/** Schedules a notification reminder on this phone. */
class CreateReminderTool(private val context: Context) : JarvisTool {
    override val name = "create_reminder"
    override val description =
        "Show a notification reminder after a number of minutes. Call get_datetime first to turn a clock time into minutes from now."
    override val inputSchema = objectSchema(
        listOf("text", "in_minutes"),
        "text" to stringProp("What to remind the user about"),
        "in_minutes" to intProp("Minutes from now, at least 1"),
    )

    override suspend fun execute(args: JSONObject): String {
        val text = args.optString("text").trim()
        val minutes = args.optInt("in_minutes", -1)
        if (text.isEmpty()) return "ERROR: Reminder text is missing."
        if (minutes !in 1..43200) return "ERROR: in_minutes must be between 1 and 43200."
        return try {
            val manager = context.getSystemService<AlarmManager>()
                ?: return "ERROR: Alarm service is not available."
            val intent = Intent(context, ReminderReceiver::class.java)
                .putExtra(ReminderReceiver.EXTRA_TEXT, text)
            val pending = PendingIntent.getBroadcast(
                context,
                (minutes * 31 + text.hashCode()).and(0x7FFFFFF),
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            val triggerAt = System.currentTimeMillis() + minutes * 60_000L
            manager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pending)
            if (!com.jarvis.ai.core.Permissions.hasNotificationAccess(context)) {
                com.jarvis.ai.core.Permissions.request(android.Manifest.permission.POST_NOTIFICATIONS)
                "Reminder scheduled in $minutes minutes. Note: notification permission is needed for the reminder to show."
            } else {
                "Reminder scheduled: notification in $minutes minutes."
            }
        } catch (e: Exception) {
            "ERROR: Could not schedule the reminder: ${e.message ?: "unknown reason"}"
        }
    }
}

// ---------- Memory tools ----------

class RememberFactTool(private val store: JarvisStore) : JarvisTool {
    override val name = "remember_fact"
    override val description =
        "Save a personal fact about the user for later (name, preferences, family names, routines). Only save facts the user shares."
    override val inputSchema = objectSchema(
        listOf("fact"),
        "fact" to stringProp("Short fact in one sentence, for example: The user's mother's name is Sunita"),
    )

    override suspend fun execute(args: JSONObject): String {
        val fact = args.optString("fact").trim()
        if (fact.isEmpty()) return "ERROR: No fact was given."
        store.remember(fact)
        return "Saved to memory: $fact"
    }
}

class RecallMemoryTool(private val store: JarvisStore) : JarvisTool {
    override val name = "recall_memory"
    override val description = "Read the saved memory facts about the user."
    override val inputSchema = objectSchema(emptyList())

    override suspend fun execute(args: JSONObject): String {
        if (store.memories.isEmpty()) return "Memory is empty."
        return "Saved memory:\n" + store.memories.joinToString("\n") { "- $it" }
    }
}

class ForgetFactTool(private val store: JarvisStore) : JarvisTool {
    override val name = "forget_fact"
    override val description = "Delete saved memory facts that match a keyword."
    override val inputSchema = objectSchema(
        listOf("query"),
        "query" to stringProp("Keyword or phrase to forget"),
    )

    override suspend fun execute(args: JSONObject): String {
        val query = args.optString("query").trim()
        if (query.isEmpty()) return "ERROR: No keyword was given."
        val removed = store.forgetMatching(query)
        return if (removed > 0) "Deleted $removed memory item(s) matching \"$query\"." else "No saved memory matched \"$query\"."
    }
}
