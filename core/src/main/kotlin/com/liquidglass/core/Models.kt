package com.liquidglass.core

data class AppEntry(
    val packageName: String,
    val activityName: String,
    val label: String,
    val lastUpdateTime: Long,
)

enum class ImageFormat(val extension: String) {
    PNG("png"),
    WEBP("webp"),
}
