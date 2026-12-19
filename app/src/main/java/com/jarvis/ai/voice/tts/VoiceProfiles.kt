package com.jarvis.ai.voice.tts

/**
 * The Indian voice presets JARVIS offers.
 *
 * The [key] is sent to our Worker, which maps it to an ElevenLabs Indian
 * voice. When ElevenLabs is off or fails, the phone's own TTS speaks the
 * [sample] text with an Indian English / Hindi voice instead.
 */
data class VoiceProfile(
    val key: String,
    val label: String,
    val description: String,
    val sample: String,
)

object VoiceProfiles {
    val all: List<VoiceProfile> = listOf(
        VoiceProfile(
            key = "indian_male",
            label = "Indian Male",
            description = "Deep, calm Indian male voice (default)",
            sample = "Good morning, Sir. All systems are operational. How may I assist you today?",
        ),
        VoiceProfile(
            key = "indian_female",
            label = "Indian Female",
            description = "Warm, calm Indian female voice",
            sample = "Good morning, Sir. I am ready. How may I help you today?",
        ),
        VoiceProfile(
            key = "hinglish",
            label = "Hinglish",
            description = "Natural Hindi plus English mix",
            sample = "Namaste Sir. Main JARVIS hoon. Bataiye, kya karna hai?",
        ),
        VoiceProfile(
            key = "hindi",
            label = "Hindi",
            description = "Pure Hindi pronunciation",
            sample = "नमस्ते सर। मैं जार्विस हूँ। बताइए, मैं आपकी क्या सहायता कर सकता हूँ?",
        ),
    )

    val defaultKey: String = "indian_male"

    fun byKey(key: String): VoiceProfile = all.firstOrNull { it.key == key } ?: all.first()
}
