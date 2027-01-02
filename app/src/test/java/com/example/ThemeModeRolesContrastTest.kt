package com.example

import androidx.compose.ui.graphics.Color
import com.example.ui.theme.*
import java.io.File
import kotlin.math.pow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Contrast checks for the role pairs used by chips, buttons and text in both theme modes. */
class ThemeModeRolesContrastTest {

    private fun channel(v: Float): Double {
        val c = v.toDouble()
        return if (c <= 0.03928) c / 12.92 else ((c + 0.055) / 1.055).pow(2.4)
    }

    private fun luminance(color: Color): Double =
        0.2126 * channel(color.red) + 0.7152 * channel(color.green) + 0.0722 * channel(color.blue)

    private fun contrast(a: Color, b: Color): Double {
        val la = luminance(a)
        val lb = luminance(b)
        return (maxOf(la, lb) + 0.05) / (minOf(la, lb) + 0.05)
    }

    private fun assertReadable(name: String, fg: Color, bg: Color, minRatio: Double = 4.5) {
        val ratio = contrast(fg, bg)
        assertTrue("$name contrast is ${"%.2f".format(ratio)}, expected >= $minRatio", ratio >= minRatio)
    }

    @Test
    fun `light role pairs used by chips buttons and text are readable`() {
        assertReadable("light primary button", VaultTerracottaOnPrimary, VaultTerracottaPrimary)
        assertReadable("light secondary button", VaultOliveOnSecondary, VaultOliveSecondary)
        assertReadable("light tertiary", VaultBrassOnTertiary, VaultBrassTertiary)
        assertReadable("light selected chip", VaultTerracottaOnContainer, VaultTerracottaContainer)
        assertReadable("light secondary chip", VaultOliveOnContainer, VaultOliveContainer)
        assertReadable("light tertiary chip", VaultBrassOnContainer, VaultBrassContainer)
        assertReadable("light text", LightOnSurface, LightBackground, 7.0)
        assertReadable("light text on surface", LightOnSurface, LightSurface, 7.0)
        assertReadable("light secondary text", LightOnSurfaceVariant, LightSurfaceVariant)
    }

    @Test
    fun `dark role pairs used by chips buttons and text are readable`() {
        assertReadable("dark primary button", DarkTerracottaOnPrimary, DarkTerracottaPrimary)
        assertReadable("dark secondary button", DarkOliveOnSecondary, DarkOliveSecondary)
        assertReadable("dark tertiary", DarkBrassOnTertiary, DarkBrassTertiary)
        assertReadable("dark selected chip", DarkTerracottaOnContainer, DarkTerracottaContainer)
        assertReadable("dark secondary chip", DarkOliveOnContainer, DarkOliveContainer)
        assertReadable("dark tertiary chip", DarkBrassOnContainer, DarkBrassContainer)
        assertReadable("dark text", DarkOnSurface, DarkBackground, 7.0)
        assertReadable("dark text on surface", DarkOnSurface, DarkSurface, 7.0)
        assertReadable("dark text on surfaceVariant", DarkOnSurface, DarkSurfaceVariant, 7.0)
        assertReadable("dark secondary text", DarkOnSurfaceVariant, DarkSurfaceVariant)
    }

    @Test
    fun `status accent buttons are readable in both modes`() {
        listOf(
            "ok" to (StatusOkGreen to StatusOkGreenDark),
            "warn" to (StatusWarnAmber to StatusWarnAmberDark),
            "error" to (StatusErrorRed to StatusErrorRedDark),
            "indigo" to (StatusIndigo to StatusIndigoDark),
            "plum" to (StatusPlum to StatusPlumDark)
        ).forEach { (name, pair) ->
            val (lightAccent, darkAccent) = pair
            assertReadable("light accent $name with white", Color.White, lightAccent)
            assertReadable("dark accent $name with ink", DarkBackground, darkAccent)
        }
    }

    @Test
    fun `no screen uses onSurface or surface as inverted chip and button colors`() {
        val uiDir = listOf(
            File("src/main/java/com/example/ui"),
            File("app/src/main/java/com/example/ui")
        ).firstOrNull { it.isDirectory }
        assertTrue("ui source directory not found", uiDir != null)
        val forbidden = listOf(
            "selectedContainerColor = cs.onSurface",
            "selectedLabelColor = cs.surface",
            "selectedBorderColor = cs.onSurface",
            "containerColor = cs.onSurface",
            "contentColor = cs.surface"
        )
        val offenders = mutableListOf<String>()
        uiDir!!.walkTopDown().filter { it.isFile && it.extension == "kt" }.forEach { file ->
            val text = file.readText()
            forbidden.forEach { pattern ->
                if (text.contains(pattern)) offenders.add("${file.name}: $pattern")
            }
        }
        assertEquals("Inverted color pairs must not exist: $offenders", emptyList<String>(), offenders)
    }
}
