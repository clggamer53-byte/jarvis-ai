package com.jarvis.ai.domain.tools

import org.json.JSONObject

/**
 * One thing JARVIS can do on the phone.
 *
 * Claude only *requests* a tool. The app runs it, and if [risky] is true the
 * user must tap Confirm first. The result string is sent back to Claude.
 *
 * Result prefixes:
 *  - "PERMISSION_NEEDED:<permission>" -> the app asks the user for that permission.
 *  - "ERROR: ..." -> the action failed. Claude must tell the user it failed.
 *  - anything else -> success, in plain words.
 */
interface JarvisTool {
    val name: String
    val description: String
    val inputSchema: JSONObject
    val risky: Boolean get() = false

    /** Short title for the confirmation card. */
    fun confirmTitle(args: JSONObject): String = name

    /** Plain-words summary shown on the confirmation card before the action runs. */
    suspend fun confirmSummary(args: JSONObject): String = description

    suspend fun execute(args: JSONObject): String
}

fun stringProp(description: String): JSONObject =
    JSONObject().put("type", "string").put("description", description)

fun intProp(description: String): JSONObject =
    JSONObject().put("type", "integer").put("description", description)

fun boolProp(description: String): JSONObject =
    JSONObject().put("type", "boolean").put("description", description)

fun objectSchema(required: List<String>, vararg props: Pair<String, JSONObject>): JSONObject {
    val properties = JSONObject()
    props.forEach { (key, value) -> properties.put(key, value) }
    return JSONObject()
        .put("type", "object")
        .put("properties", properties)
        .put("required", org.json.JSONArray(required))
}
