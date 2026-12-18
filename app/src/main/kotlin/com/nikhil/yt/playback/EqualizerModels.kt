/*
 * Velune - by Nikhil
 * Nikhil
 * Licensed Under GPL-3.0
 */



package com.nikhil.yt.playback

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

@Serializable
data class EqProfile(
    val id: String,
    val name: String,
    val bandCenterFreqHz: List<Int> = emptyList(),
    val bandLevelsMb: List<Int> = emptyList(),
    val outputGainMb: Int = 0,
    val bassBoostStrength: Int = 0,
    val virtualizerStrength: Int = 0,
) {
    companion object {
        enum class DeviceType { InEar, OverHead, TWS }

        data class DevicePresetCategory(
            val type: DeviceType,
            val name: String,
            val presets: List<EqProfile>
        )

        val PresetCategories = listOf(
            DevicePresetCategory(
                type = DeviceType.InEar,
                name = "In-Ear",
                presets = listOf(
                    EqProfile(id = "builtin:in_ear:balanced", name = "Balanced", bandLevelsMb = listOf(300, 100, 0, 100, 200), bassBoostStrength = 150),
                    EqProfile(id = "builtin:in_ear:bass", name = "Bass Boost", bandLevelsMb = listOf(500, 200, 0, 0, 100), bassBoostStrength = 300),
                    EqProfile(id = "builtin:in_ear:vocal", name = "Vocal", bandLevelsMb = listOf(-100, 0, 300, 200, 100))
                )
            ),
            DevicePresetCategory(
                type = DeviceType.OverHead,
                name = "Over-Head",
                presets = listOf(
                    EqProfile(id = "builtin:over_head:balanced", name = "Balanced", bandLevelsMb = listOf(200, 100, 0, 100, 100), virtualizerStrength = 100),
                    EqProfile(id = "builtin:over_head:bass", name = "Bass Boost", bandLevelsMb = listOf(400, 200, 0, 0, 0), bassBoostStrength = 250, virtualizerStrength = 150),
                    EqProfile(id = "builtin:over_head:clarity", name = "Clarity", bandLevelsMb = listOf(0, 0, 100, 300, 500), virtualizerStrength = 200)
                )
            ),
            DevicePresetCategory(
                type = DeviceType.TWS,
                name = "TWS",
                presets = listOf(
                    EqProfile(id = "builtin:tws:balanced", name = "Balanced", bandLevelsMb = listOf(400, 0, 0, 100, 300), bassBoostStrength = 200),
                    EqProfile(id = "builtin:tws:bass", name = "Bass Boost", bandLevelsMb = listOf(600, 200, 0, 0, 200), bassBoostStrength = 400),
                    EqProfile(id = "builtin:tws:sport", name = "Sport", bandLevelsMb = listOf(500, 100, 100, 200, 400), bassBoostStrength = 250)
                )
            )
        )

        val AllBuiltInPresets = PresetCategories.flatMap { it.presets }
    }
}

@Serializable
data class EqProfilesPayload(
    @SerialName("profiles")
    val profiles: List<EqProfile> = emptyList(),
)

data class EqCapabilities(
    val bandCount: Int,
    val minBandLevelMb: Int,
    val maxBandLevelMb: Int,
    val centerFreqHz: List<Int>,
    val systemPresets: List<String>,
)

data class EqSettings(
    val enabled: Boolean,
    val bandLevelsMb: List<Int>,
    val outputGainEnabled: Boolean,
    val outputGainMb: Int,
    val bassBoostEnabled: Boolean,
    val bassBoostStrength: Int,
    val virtualizerEnabled: Boolean,
    val virtualizerStrength: Int,
)

internal object EqualizerJson {
    val json: Json =
        Json {
            ignoreUnknownKeys = true
            encodeDefaults = true
        }
}

