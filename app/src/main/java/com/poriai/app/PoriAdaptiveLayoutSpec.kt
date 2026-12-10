package com.poriai.app

/**
 * Width-based layout decisions for the holographic dashboard.
 * Width is Android window width in dp, not physical pixels.
 */
internal object PoriAdaptiveLayoutSpec {
    fun columnsForWidth(widthDp: Int): Int = when {
        widthDp < 360 -> 2
        widthDp < 600 -> 3
        widthDp < 840 -> 4
        else -> 5
    }

    fun avatarHeightForWidth(widthDp: Int): Int = when {
        widthDp < 600 -> 188
        widthDp < 840 -> 230
        else -> 260
    }

    fun avatarSizeForWidth(widthDp: Int): Int = when {
        widthDp < 360 -> 156
        widthDp < 600 -> 176
        widthDp < 840 -> 204
        else -> 224
    }
}
