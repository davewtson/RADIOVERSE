package com.radioverse.app

data class RadioStation(
    val id: String,
    val name: String,
    val country: String,
    val tags: String,
    val streamUrl: String,
    val streamUrls: List<String> = listOf(streamUrl),
    val favicon: String = "",
    val bitrate: Int = 0,
    val codec: String = "",
    val lastCheckOk: Boolean = false,
    val lastCheckTime: String = "",
    val geoLat: Double? = null,
    val geoLong: Double? = null,
    val geoDistanceMeters: Double? = null,
    val homepage: String = ""
)
