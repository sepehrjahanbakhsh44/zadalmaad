package ir.sepehr.zadalmaad

import android.graphics.Color

/**
 * Central visual language for ZadAlmaad.
 *
 * Keep visual decisions here so screens can converge on one coherent system.
 * This foundation intentionally preserves the current light palette while
 * defining semantic dark tokens for the next screen-by-screen migration.
 */
internal object ZadAlmaadDesignSystem {

    data class Palette(
        val primary: Int,
        val primaryStrong: Int,
        val primarySoft: Int,
        val accent: Int,
        val background: Int,
        val surface: Int,
        val surfaceElevated: Int,
        val textPrimary: Int,
        val textSecondary: Int,
        val textOnPrimary: Int,
        val outline: Int,
        val divider: Int,
        val success: Int,
        val warning: Int,
        val error: Int
    )

    val light = Palette(
        primary = Color.rgb(17, 103, 207),
        primaryStrong = Color.rgb(9, 48, 112),
        primarySoft = Color.rgb(231, 246, 255),
        accent = Color.rgb(205, 164, 79),
        background = Color.rgb(255, 255, 255),
        surface = Color.rgb(255, 255, 255),
        surfaceElevated = Color.rgb(248, 250, 253),
        textPrimary = Color.rgb(34, 49, 67),
        textSecondary = Color.rgb(116, 132, 148),
        textOnPrimary = Color.rgb(255, 255, 255),
        outline = Color.rgb(220, 229, 239),
        divider = Color.rgb(232, 237, 243),
        success = Color.rgb(36, 132, 91),
        warning = Color.rgb(183, 124, 36),
        error = Color.rgb(184, 63, 63)
    )

    val dark = Palette(
        primary = Color.rgb(105, 169, 239),
        primaryStrong = Color.rgb(16, 37, 68),
        primarySoft = Color.rgb(30, 52, 78),
        accent = Color.rgb(222, 187, 112),
        background = Color.rgb(15, 20, 28),
        surface = Color.rgb(24, 31, 42),
        surfaceElevated = Color.rgb(32, 41, 54),
        textPrimary = Color.rgb(237, 242, 248),
        textSecondary = Color.rgb(166, 180, 197),
        textOnPrimary = Color.rgb(10, 28, 51),
        outline = Color.rgb(59, 73, 91),
        divider = Color.rgb(47, 59, 74),
        success = Color.rgb(105, 190, 145),
        warning = Color.rgb(229, 183, 104),
        error = Color.rgb(237, 125, 125)
    )

    object Spacing {
        const val xxs = 2
        const val xs = 4
        const val sm = 8
        const val md = 12
        const val lg = 16
        const val xl = 20
        const val xxl = 24
        const val xxxl = 32
    }

    object Radius {
        const val small = 8
        const val medium = 14
        const val large = 20
        const val extraLarge = 24
        const val pill = 999
    }

    object Elevation {
        const val subtleDp = 1
        const val cardDp = 3
        const val floatingDp = 7
    }

    object TypeScale {
        const val captionSp = 11f
        const val labelSp = 12f
        const val bodySp = 14f
        const val bodyLargeSp = 16f
        const val titleSmallSp = 18f
        const val titleSp = 20f
        const val displaySp = 26f
    }

    object FontAssets {
        const val persianBody = "fonts/Sahel-Regular.ttf"
        const val quranArabic = "fonts/Uthman-Taha-Naskh.ttf"
        const val brandLight = "fonts/SGKara-Light.ttf"
        const val brandRegular = "fonts/SGKara-Regular.ttf"
        const val brandSemiBold = "fonts/SGKara-SemiBold.ttf"
        const val wordmark = "fonts/Lalezar-Regular.ttf"
    }

    object Motion {
        const val fastDurationMs = 140L
        const val standardDurationMs = 220L
        const val emphasizedDurationMs = 300L
    }
}
