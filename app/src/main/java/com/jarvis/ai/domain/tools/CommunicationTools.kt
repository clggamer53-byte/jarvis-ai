package com.jarvis.ai.domain.tools

import android.Manifest
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.ContactsContract
import com.jarvis.ai.core.Permissions
import org.json.JSONObject

/** One contact number found on the phone. */
data class ContactMatch(val name: String, val number: String)

/** Reads contacts only after the user allows READ_CONTACTS. */
object Contacts {
    fun find(context: Context, name: String, limit: Int = 8): List<ContactMatch> {
        if (!Permissions.has(context, Manifest.permission.READ_CONTACTS)) return emptyList()
        val query = name.trim()
        if (query.isEmpty()) return emptyList()
        val results = mutableListOf<ContactMatch>()
        val seen = mutableSetOf<String>()
        try {
            val uri = ContactsContract.CommonDataKinds.Phone.CONTENT_URI
            val projection = arrayOf(
                ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
                ContactsContract.CommonDataKinds.Phone.NUMBER,
            )
            val selection = "${ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME} LIKE ?"
            val args = arrayOf("%$query%")
            context.contentResolver.query(uri, projection, selection, args, null)?.use { cursor ->
                val nameIndex = cursor.getColumnIndexOrThrow(ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME)
                val numberIndex = cursor.getColumnIndexOrThrow(ContactsContract.CommonDataKinds.Phone.NUMBER)
                while (cursor.moveToNext() && results.size < limit) {
                    val display = cursor.getString(nameIndex) ?: continue
                    val number = cursor.getString(numberIndex) ?: continue
                    val key = "${display.lowercase()}|${number.filter { it.isDigit() }}"
                    if (seen.add(key)) results += ContactMatch(display, number)
                }
            }
        } catch (_: Exception) {
            // Treat as no result; the caller tells the user.
        }
        return results
    }

    fun first(context: Context, name: String): ContactMatch? = find(context, name, 1).firstOrNull()

    /** Turns a phone number into the digits wa.me expects. Indian 10-digit numbers get 91 added. */
    fun waNumber(raw: String): String {
        var digits = raw.filter { it.isDigit() }
        if (digits.length == 11 && digits.startsWith("0")) digits = digits.drop(1)
        if (digits.length == 10) digits = "91$digits"
        return digits
    }
}

/** Finds a contact's number. Read-only, so no confirmation is needed. */
class FindContactTool(private val context: Context) : JarvisTool {
    override val name = "find_contact"
    override val description = "Search the phone contacts by name and get phone numbers."
    override val inputSchema = objectSchema(
        listOf("name"),
        "name" to stringProp("Full or partial contact name, for example Papa or Amit"),
    )

    override suspend fun execute(args: JSONObject): String {
        if (!Permissions.has(context, Manifest.permission.READ_CONTACTS)) {
            return "PERMISSION_NEEDED:${Manifest.permission.READ_CONTACTS}"
        }
        val name = args.optString("name").trim()
        if (name.isEmpty()) return "ERROR: No contact name was given."
        val matches = Contacts.find(context, name)
        if (matches.isEmpty()) return "No contact found with the name \"$name\"."
        return "Contacts found:\n" + matches.joinToString("\n") { "- ${it.name}: ${it.number}" }
    }
}

/** Starts a call after the user confirms. Falls back to opening the dialer. */
class MakeCallTool(private val context: Context) : JarvisTool {
    override val name = "make_call"
    override val description =
        "Call a contact by name or a phone number. The app shows a confirmation card first. If the Call permission is not allowed, the dialer opens with the number ready."
    override val inputSchema = objectSchema(
        emptyList(),
        "name" to stringProp("Contact name, for example Mummy"),
        "phone" to stringProp("Phone number if there is no contact name"),
    )
    override val risky = true
    override fun confirmTitle(args: JSONObject): String = "Start a call"

    private fun resolve(args: JSONObject): ContactMatch? {
        val phone = args.optString("phone").trim()
        val name = args.optString("name").trim()
        if (phone.isNotEmpty()) return ContactMatch(name.ifEmpty { "this number" }, phone)
        if (name.isEmpty()) return null
        return Contacts.first(context, name)
    }

    override suspend fun confirmSummary(args: JSONObject): String {
        val target = resolve(args) ?: return "ERROR: Contact not found. Ask the user for the number or the exact contact name."
        return "Call ${target.name} at ${target.number}?"
    }

    override suspend fun execute(args: JSONObject): String {
        val target = resolve(args) ?: return "ERROR: Contact not found."
        val uri = Uri.parse("tel:${Uri.encode(target.number)}")
        return try {
            if (Permissions.has(context, Manifest.permission.CALL_PHONE)) {
                context.startActivity(Intent(Intent.ACTION_CALL, uri).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                "Call started to ${target.name} (${target.number})."
            } else {
                context.startActivity(Intent(Intent.ACTION_DIAL, uri).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                "Dialer opened with ${target.name} (${target.number}) ready. The user has to tap the call button. Allow the Phone permission to let JARVIS call directly next time."
            }
        } catch (e: Exception) {
            "ERROR: Could not start the call: ${e.message ?: "unknown reason"}"
        }
    }
}

/** Opens the dialer with a number typed in. */
class OpenDialerTool(private val context: Context) : JarvisTool {
    override val name = "open_dialer"
    override val description = "Open the phone dialer with a number ready. It does not start the call."
    override val inputSchema = objectSchema(
        listOf("phone"),
        "phone" to stringProp("Phone number to show in the dialer"),
    )

    override suspend fun execute(args: JSONObject): String {
        val phone = args.optString("phone").trim()
        if (phone.isEmpty()) return "ERROR: No phone number was given."
        return try {
            context.startActivity(
                Intent(Intent.ACTION_DIAL, Uri.parse("tel:${Uri.encode(phone)}"))
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            )
            "Dialer opened with $phone."
        } catch (e: Exception) {
            "ERROR: Could not open the dialer: ${e.message ?: "unknown reason"}"
        }
    }
}

/** Opens WhatsApp with a ready message draft. The user always taps Send inside WhatsApp. */
class PrepareWhatsAppTool(private val context: Context) : JarvisTool {
    override val name = "prepare_whatsapp_message"
    override val description =
        "Open WhatsApp chat with a contact or number and a ready message draft. The user reviews and taps Send inside WhatsApp. Nothing is sent automatically."
    override val inputSchema = objectSchema(
        listOf("message"),
        "name" to stringProp("Contact name, for example Amit"),
        "phone" to stringProp("Phone number if there is no contact"),
        "message" to stringProp("Exact message text to pre-fill"),
    )
    override val risky = true
    override fun confirmTitle(args: JSONObject): String = "Open WhatsApp draft"

    private fun resolve(args: JSONObject): ContactMatch? {
        val phone = args.optString("phone").trim()
        val name = args.optString("name").trim()
        if (phone.isNotEmpty()) return ContactMatch(name.ifEmpty { phone }, phone)
        if (name.isEmpty()) return null
        return Contacts.first(context, name)
    }

    override suspend fun confirmSummary(args: JSONObject): String {
        val message = args.optString("message").trim()
        if (message.isEmpty()) return "ERROR: The WhatsApp message text is empty."
        val target = resolve(args)
            ?: return "ERROR: Contact not found. Ask the user for the number or the exact contact name."
        return "WhatsApp draft for ${target.name} (${target.number}):\n\n\"$message\"\n\nWhatsApp will open with this draft. You tap Send yourself."
    }

    override suspend fun execute(args: JSONObject): String {
        val message = args.optString("message").trim()
        if (message.isEmpty()) return "ERROR: The WhatsApp message text is empty."
        val target = resolve(args) ?: return "ERROR: Contact not found."
        val digits = Contacts.waNumber(target.number)
        if (digits.length < 8) return "ERROR: The phone number for ${target.name} looks invalid."
        val url = "https://wa.me/$digits?text=${Uri.encode(message)}"
        return try {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            if (isInstalled("com.whatsapp")) intent.setPackage("com.whatsapp")
            else if (isInstalled("com.whatsapp.w4b")) intent.setPackage("com.whatsapp.w4b")
            context.startActivity(intent)
            "WhatsApp opened with the draft for ${target.name}. The user must tap Send. Delivery is not confirmed by the app."
        } catch (e: Exception) {
            "ERROR: Could not open WhatsApp: ${e.message ?: "WhatsApp may not be installed"}"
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
