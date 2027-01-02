package com.example

import androidx.compose.ui.graphics.Color
import com.example.ui.theme.DarkBackground
import com.example.ui.theme.DarkInvertedOnSurface
import com.example.ui.theme.DarkInvertedSurface
import com.example.ui.theme.DarkOnSurface
import com.example.ui.theme.DarkTerracottaPrimary
import com.example.ui.theme.LightBackground
import com.example.ui.theme.LightOnSurface
import com.example.ui.theme.LightOnSurfaceVariant
import com.example.ui.theme.LightSurface
import com.example.ui.theme.LightSurfaceVariant
import com.example.ui.theme.StatusErrorRed
import com.example.ui.theme.StatusIndigo
import com.example.ui.theme.StatusOkGreen
import com.example.ui.theme.StatusPlum
import com.example.ui.theme.StatusWarnAmber
import com.example.ui.theme.VaultBrassContainer
import com.example.ui.theme.VaultBrassOnContainer
import com.example.ui.theme.VaultOliveContainer
import com.example.ui.theme.VaultOliveOnContainer
import com.example.ui.theme.VaultTerracottaContainer
import com.example.ui.theme.VaultTerracottaOnContainer
import com.example.ui.theme.VaultTerracottaPrimary
import kotlin.math.pow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Guards readable light-mode contrast and checks that dark-mode colors did not change. */
class LightThemeContrastTest {

    private fun channel(v: Float): Double {
        val c = v.toDouble()
        return if (c <= 0.03928) c / 12.92 else ((c + 0.055) / 1.055).pow(2.4)
    }

    private fun luminance(color: Color): Double =
        0.2126 * channel(color.red) + 0.7152 * channel(color.green) + 0.0722 * channel(color.blue)

    private fun contrast(a: Color, b: Color): Double {
        val la = luminance(a)
        val lb = luminance(b)
        val hi = maxOf(la, lb)
        val lo = minOf(la, lb)
        return (hi + 0.05) / (lo + 0.05)
    }

    private fun assertReadable(name: String, fg: Color, bg: Color, minRatio: Double = 4.5) {
        val ratio = contrast(fg, bg)
        assertTrue("$name contrast is ${"%.2f".format(ratio)}, expected >= $minRatio", ratio >= minRatio)
    }

    @Test
    fun `light text colors are dark and readable on paper backgrounds`() {
        assertReadable("onSurface on background", LightOnSurface, LightBackground, 7.0)
        assertReadable("onSurface on surface", LightOnSurface, LightSurface, 7.0)
        assertReadable("onSurface on surfaceVariant", LightOnSurface, LightSurfaceVariant, 7.0)
        assertReadable("onSurfaceVariant on background", LightOnSurfaceVariant, LightBackground, 4.5)
        assertReadable("onSurfaceVariant on surface", LightOnSurfaceVariant, LightSurface, 4.5)
        assertReadable("onSurfaceVariant on surfaceVariant", LightOnSurfaceVariant, LightSurfaceVariant, 4.5)
    }

    @Test
    fun `light accent and status colors are readable on light backgrounds`() {
        assertReadable("primary on background", VaultTerracottaPrimary, LightBackground, 4.5)
        assertReadable("primary on surface", VaultTerracottaPrimary, LightSurface, 4.5)
        assertReadable("onPrimaryContainer", VaultTerracottaOnContainer, VaultTerracottaContainer, 4.5)
        assertReadable("onSecondaryContainer", VaultOliveOnContainer, VaultOliveContainer, 4.5)
        assertReadable("onTertiaryContainer", VaultBrassOnContainer, VaultBrassContainer, 4.5)

        listOf(
            "ok" to StatusOkGreen,
            "warn" to StatusWarnAmber,
            "error" to StatusErrorRed,
            "indigo" to StatusIndigo,
            "plum" to StatusPlum
        ).forEach { (name, color) ->
            assertReadable("status $name on background", color, LightBackground, 4.5)
            assertReadable("status $name on surface", color, LightSurface, 4.5)
        }
    }

    @Test
    fun `dark theme colors are unchanged`() {
        assertEquals(Color(0xFF141210), DarkBackground)
        assertEquals(Color(0xFFF2ECE2), DarkOnSurface)
        assertEquals(Color(0xFFE0866B), DarkTerracottaPrimary)
        assertEquals(Color(0xFF2F2822), DarkInvertedSurface)
        assertEquals(Color(0xFFF5EFE5), DarkInvertedOnSurface)
    }
}
