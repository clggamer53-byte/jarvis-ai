package com.jarvis.ai.domain.tools

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.MediaStore
import com.jarvis.ai.core.Permissions
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** One file found in the phone's media library. */
data class MediaItem(
    val id: Long,
    val name: String,
    val uri: Uri,
    val mime: String,
    val sizeBytes: Long,
    val durationSeconds: Long,
    val dateMillis: Long,
    val kind: String,
)

/** Searches photos, videos and audio on the phone. Needs media permission. */
object MediaLibrary {

    fun search(context: Context, query: String, kind: String, limit: Int = 8): List<MediaItem> {
        if (!Permissions.hasMediaAccess(context)) return emptyList()
        val wanted = kind.lowercase()
        val kinds = when (wanted) {
            "image", "photo", "picture" -> listOf("image")
            "video" -> listOf("video")
            "audio", "music", "song" -> listOf("audio")
            else -> listOf("video", "image", "audio")
        }
        val found = mutableListOf<MediaItem>()
        kinds.forEach { k -> found += queryKind(context, query, k, limit) }
        return found.sortedByDescending { it.dateMillis }.take(limit)
    }

    private fun queryKind(context: Context, query: String, kind: String, limit: Int): List<MediaItem> {
        val out = mutableListOf<MediaItem>()
        val collection: Uri
        val projection: Array<String>
        val selection: String?
        val selectionArgs: Array<String>?
        when (kind) {
            "image" -> {
                collection = MediaStore.Images.Media.EXTERNAL_CONTENT_URI
                projection = arrayOf(
                    MediaStore.Images.Media._ID,
                    MediaStore.Images.Media.DISPLAY_NAME,
                    MediaStore.Images.Media.SIZE,
                    MediaStore.Images.Media.DATE_MODIFIED,
                    MediaStore.Images.Media.MIME_TYPE,
                )
            }

            "video" -> {
                collection = MediaStore.Video.Media.EXTERNAL_CONTENT_URI
                projection = arrayOf(
                    MediaStore.Video.Media._ID,
                    MediaStore.Video.Media.DISPLAY_NAME,
                    MediaStore.Video.Media.SIZE,
                    MediaStore.Video.Media.DATE_MODIFIED,
                    MediaStore.Video.Media.MIME_TYPE,
                    MediaStore.Video.Media.DURATION,
                )
            }

            else -> {
                collection = MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
                projection = arrayOf(
                    MediaStore.Audio.Media._ID,
                    MediaStore.Audio.Media.DISPLAY_NAME,
                    MediaStore.Audio.Media.SIZE,
                    MediaStore.Audio.Media.DATE_MODIFIED,
                    MediaStore.Audio.Media.MIME_TYPE,
                    MediaStore.Audio.Media.DURATION,
                )
            }
        }
        val clean = query.trim()
        if (clean.isNotEmpty()) {
            selection = "${MediaStore.MediaColumns.DISPLAY_NAME} LIKE ?"
            selectionArgs = arrayOf("%$clean%")
        } else {
            selection = null
            selectionArgs = null
        }
        try {
            context.contentResolver.query(
                collection,
                projection,
                selection,
                selectionArgs,
                "${MediaStore.MediaColumns.DATE_MODIFIED} DESC",
            )?.use { cursor ->
                val idCol = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns._ID)
                val nameCol = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns.DISPLAY_NAME)
                val sizeCol = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns.SIZE)
                val dateCol = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns.DATE_MODIFIED)
                val mimeCol = cursor.getColumnIndex(MediaStore.MediaColumns.MIME_TYPE)
                val durationCol = cursor.getColumnIndex("duration")
                while (cursor.moveToNext() && out.size < limit) {
                    val id = cursor.getLong(idCol)
                    val mime = if (mimeCol >= 0) (cursor.getString(mimeCol) ?: "$kind/*") else "$kind/*"
                    out += MediaItem(
                        id = id,
                        name = cursor.getString(nameCol) ?: "$kind file",
                        uri = Uri.withAppendedPath(collection, id.toString()),
                        mime = mime,
                        sizeBytes = cursor.getLong(sizeCol),
                        durationSeconds = if (durationCol >= 0) cursor.getLong(durationCol) / 1000 else 0,
                        dateMillis = cursor.getLong(dateCol) * 1000L,
                        kind = kind,
                    )
                }
            }
        } catch (_: Exception) {
            // Return what we have.
        }
        return out
    }

    fun readableSize(bytes: Long): String = when {
        bytes >= 1_000_000_000 -> String.format(Locale.US, "%.1f GB", bytes / 1_000_000_000.0)
        bytes >= 1_000_000 -> String.format(Locale.US, "%.1f MB", bytes / 1_000_000.0)
        bytes >= 1_000 -> "${bytes / 1000} KB"
        else -> "$bytes B"
    }

    fun readableDate(millis: Long): String =
        SimpleDateFormat("d MMM yyyy", Locale.getDefault()).format(Date(millis))
}

/** Lists matching photos, videos or songs on the phone. Read-only. */
class SearchMediaTool(private val context: Context) : JarvisTool {
    override val name = "search_media"
    override val description =
        "Search the phone's photos, videos and audio files by name. Returns names, sizes and dates, not the files themselves. Use it before sharing or uploading a file."
    override val inputSchema = objectSchema(
        listOf("query"),
        "query" to stringProp("Words in the file name, for example birthday, or empty for newest files"),
        "type" to stringProp("One of: any, image, video, audio. Default any"),
    )

    override suspend fun execute(args: JSONObject): String {
        if (!Permissions.hasMediaAccess(context)) return "PERMISSION_NEEDED:media"
        val query = args.optString("query").trim()
        val type = args.optString("type").ifBlank { "any" }
        val items = MediaLibrary.search(context, query, type)
        if (items.isEmpty()) return "No media files found matching \"$query\"."
        return "Media files found:\n" + items.joinToString("\n") { item ->
            val extra = if (item.durationSeconds > 0) ", ${item.durationSeconds / 60}m ${item.durationSeconds % 60}s" else ""
            "- ${item.name} (${item.kind}, ${MediaLibrary.readableSize(item.sizeBytes)}$extra, ${MediaLibrary.readableDate(item.dateMillis)})"
        }
    }
}

/** Shares a photo or video to WhatsApp through the official share intent. */
class ShareToWhatsAppTool(private val context: Context) : JarvisTool {
    override val name = "share_to_whatsapp"
    override val description =
        "Share the newest photo or video matching a file-name query to WhatsApp. The user picks the chat and taps Send. Search first with search_media if the user named a file."
    override val inputSchema = objectSchema(
        listOf("query"),
        "query" to stringProp("Words in the file name, or empty for the newest photo or video"),
        "caption" to stringProp("Optional caption to attach"),
    )
    override val risky = true
    override fun confirmTitle(args: JSONObject): String = "Share to WhatsApp"

    private fun pick(args: JSONObject): MediaItem? =
        MediaLibrary.search(context, args.optString("query"), "any", 10)
            .firstOrNull { it.kind == "image" || it.kind == "video" }

    override suspend fun confirmSummary(args: JSONObject): String {
        if (!Permissions.hasMediaAccess(context)) return "PERMISSION_NEEDED:media"
        val item = pick(args) ?: return "ERROR: No photo or video found matching \"${args.optString("query")}\"."
        val caption = args.optString("caption").trim()
        return "Share \"${item.name}\" (${item.kind}, ${MediaLibrary.readableSize(item.sizeBytes)}) to WhatsApp" +
            if (caption.isNotEmpty()) " with caption \"$caption\"?" else "?"
    }

    override suspend fun execute(args: JSONObject): String {
        if (!Permissions.hasMediaAccess(context)) return "PERMISSION_NEEDED:media"
        val item = pick(args) ?: return "ERROR: No photo or video found."
        return try {
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = item.mime
                putExtra(Intent.EXTRA_STREAM, item.uri)
                val caption = args.optString("caption").trim()
                if (caption.isNotEmpty()) putExtra(Intent.EXTRA_TEXT, caption)
                clipData = ClipData.newRawUri(item.name, item.uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
                if (isInstalled("com.whatsapp")) setPackage("com.whatsapp")
                else if (isInstalled("com.whatsapp.w4b")) setPackage("com.whatsapp.w4b")
            }
            context.startActivity(intent)
            "Share sheet opened for \"${item.name}\" with WhatsApp. The user picks the chat and taps Send. Delivery is not confirmed."
        } catch (e: Exception) {
            "ERROR: Could not share to WhatsApp: ${e.message ?: "unknown reason"}"
        }
    }

    private fun isInstalled(pkg: String): Boolean =
        try {
            context.packageManager.getPackageInfo(pkg, 0)
            true
        } catch (_: Exception) {
            false
        }
}

/** Shares a video to the YouTube app, where the user finishes the upload. */
class ShareToYouTubeTool(private val context: Context) : JarvisTool {
    override val name = "share_to_youtube"
    override val description =
        "Share a video file to the YouTube app so the user can upload it. Give a title and description if you prepared them."
    override val inputSchema = objectSchema(
        listOf("query"),
        "query" to stringProp("Words in the video file name, or empty for the newest video"),
        "title" to stringProp("Optional video title"),
        "description" to stringProp("Optional video description"),
    )
    override val risky = true
    override fun confirmTitle(args: JSONObject): String = "Open YouTube upload"

    private fun pick(args: JSONObject): MediaItem? =
        MediaLibrary.search(context, args.optString("query"), "video", 10).firstOrNull()

    override suspend fun confirmSummary(args: JSONObject): String {
        if (!Permissions.hasMediaAccess(context)) return "PERMISSION_NEEDED:media"
        val item = pick(args) ?: return "ERROR: No video found matching \"${args.optString("query")}\"."
        val title = args.optString("title").trim()
        return "Send \"${item.name}\" (${MediaLibrary.readableSize(item.sizeBytes)}) to the YouTube app for upload" +
            if (title.isNotEmpty()) " with title \"$title\"?" else "?"
    }

    override suspend fun execute(args: JSONObject): String {
        if (!Permissions.hasMediaAccess(context)) return "PERMISSION_NEEDED:media"
        val item = pick(args) ?: return "ERROR: No video found."
        return try {
            val title = args.optString("title").trim()
            val description = args.optString("description").trim()
            val send = Intent(Intent.ACTION_SEND).apply {
                type = item.mime.ifBlank { "video/*" }
                putExtra(Intent.EXTRA_STREAM, item.uri)
                if (title.isNotEmpty()) {
                    putExtra(Intent.EXTRA_TITLE, title)
                    putExtra(Intent.EXTRA_SUBJECT, title)
                }
                if (description.isNotEmpty()) putExtra(Intent.EXTRA_TEXT, description)
                clipData = ClipData.newRawUri(item.name, item.uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
                if (isInstalled("com.google.android.youtube")) setPackage("com.google.android.youtube")
            }
            context.startActivity(send)
            "YouTube app opened with \"${item.name}\" ready for upload. The user has to finish the upload and tap Upload in YouTube. Upload is not confirmed by the app."
        } catch (e: Exception) {
            "ERROR: Could not open YouTube for the video: ${e.message ?: "unknown reason"}"
        }
    }

    private fun isInstalled(pkg: String): Boolean =
        try {
            context.packageManager.getPackageInfo(pkg, 0)
            true
        } catch (_: Exception) {
            false
        }
}

/** Opens YouTube with a search for a video, song or channel. */
class PlayOnYouTubeTool(private val context: Context) : JarvisTool {
    override val name = "play_on_youtube"
    override val description = "Open YouTube and search for a video, song, movie or channel by name."
    override val inputSchema = objectSchema(
        listOf("query"),
        "query" to stringProp("What to search for on YouTube"),
    )

    override suspend fun execute(args: JSONObject): String {
        val query = args.optString("query").trim()
        if (query.isEmpty()) return "ERROR: No search words were given."
        val searchIntent = Intent(Intent.ACTION_SEARCH).apply {
            putExtra("query", query)
            putExtra(android.app.SearchManager.QUERY, query)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            if (isInstalled("com.google.android.youtube")) setPackage("com.google.android.youtube")
        }
        return try {
            context.startActivity(searchIntent)
            "Opened YouTube with a search for \"$query\"."
        } catch (_: Exception) {
            try {
                val url = Uri.parse("https://www.youtube.com/results?search_query=${Uri.encode(query)}")
                context.startActivity(Intent(Intent.ACTION_VIEW, url).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                "Opened YouTube search for \"$query\" in the browser."
            } catch (e: Exception) {
                "ERROR: Could not open YouTube: ${e.message ?: "unknown reason"}"
            }
        }
    }

    private fun isInstalled(pkg: String): Boolean =
        try {
            context.packageManager.getPackageInfo(pkg, 0)
            true
        } catch (_: Exception) {
            false
        }
}
