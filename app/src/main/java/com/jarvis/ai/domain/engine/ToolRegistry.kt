package com.jarvis.ai.domain.engine

import android.content.Context
import com.jarvis.ai.data.store.JarvisStore
import com.jarvis.ai.domain.tools.BatteryStatusTool
import com.jarvis.ai.domain.tools.CreateReminderTool
import com.jarvis.ai.domain.tools.DateTimeTool
import com.jarvis.ai.domain.tools.FindContactTool
import com.jarvis.ai.domain.tools.ForgetFactTool
import com.jarvis.ai.domain.tools.JarvisTool
import com.jarvis.ai.domain.tools.MakeCallTool
import com.jarvis.ai.domain.tools.OpenAppTool
import com.jarvis.ai.domain.tools.OpenCameraTool
import com.jarvis.ai.domain.tools.OpenDialerTool
import com.jarvis.ai.domain.tools.OpenSettingsTool
import com.jarvis.ai.domain.tools.OpenWebsiteTool
import com.jarvis.ai.domain.tools.PlayOnYouTubeTool
import com.jarvis.ai.domain.tools.PrepareWhatsAppTool
import com.jarvis.ai.domain.tools.RecallMemoryTool
import com.jarvis.ai.domain.tools.RememberFactTool
import com.jarvis.ai.domain.tools.SearchMediaTool
import com.jarvis.ai.domain.tools.SetAlarmTool
import com.jarvis.ai.domain.tools.SetTimerTool
import com.jarvis.ai.domain.tools.ShareToWhatsAppTool
import com.jarvis.ai.domain.tools.ShareToYouTubeTool
import com.jarvis.ai.domain.tools.TorchTool
import com.jarvis.ai.domain.tools.VolumeTool
import org.json.JSONArray
import org.json.JSONObject

/**
 * The full list of tools the phone offers to Claude.
 * Tools not in this list are not available to the model.
 */
object ToolRegistry {

    fun build(context: Context, store: JarvisStore): List<JarvisTool> = listOf(
        // Device
        BatteryStatusTool(context),
        DateTimeTool(),
        OpenAppTool(context),
        OpenWebsiteTool(context),
        OpenSettingsTool(context),
        OpenCameraTool(context),
        TorchTool(context),
        VolumeTool(context),
        SetAlarmTool(context),
        SetTimerTool(context),
        CreateReminderTool(context),
        // Phone / contacts
        FindContactTool(context),
        MakeCallTool(context),
        OpenDialerTool(context),
        // WhatsApp
        PrepareWhatsAppTool(context),
        // Media + YouTube
        SearchMediaTool(context),
        ShareToWhatsAppTool(context),
        ShareToYouTubeTool(context),
        PlayOnYouTubeTool(context),
        // Memory
        RememberFactTool(store),
        RecallMemoryTool(store),
        ForgetFactTool(store),
    )

    /** JSON schemas sent to the Worker. Web search is added on the server side. */
    fun claudeSchemas(tools: List<JarvisTool>): JSONArray {
        val array = JSONArray()
        tools.forEach { tool ->
            array.put(
                JSONObject()
                    .put("name", tool.name)
                    .put("description", tool.description)
                    .put("input_schema", tool.inputSchema),
            )
        }
        return array
    }
}
