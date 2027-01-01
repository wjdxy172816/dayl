package com.dayl.core.ui.theme

import androidx.compose.ui.graphics.Color
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class DaylColorsTest {

    @Test
    fun lightPalettePreservesExistingColorsAndAddsSemanticRoles() {
        val colors = LightDaylColors
        assertEquals(Color(0xFF2B6CB0), colors.Brand)
        assertEquals(Color(0xFF245A92), colors.BrandDark)
        assertEquals(Color(0xFFE8F1FB), colors.BrandLight)
        assertEquals(Color(0xFF805AD5), colors.Bt)
        assertEquals(Color(0xFFF2EDFB), colors.BtLight)
        assertEquals(Color(0xFFC05621), colors.Sniff)
        assertEquals(Color(0xFFFDF3E8), colors.SniffLight)
        assertEquals(Color(0xFF2F855A), colors.Green)
        assertEquals(Color(0xFF38A169), colors.GreenBright)
        assertEquals(Color(0xFFEEF8F2), colors.GreenLight)
        assertEquals(Color(0xFFC53030), colors.Red)
        assertEquals(Color(0xFFFFF5F5), colors.RedLight)
        assertEquals(Color(0xFFC05621), colors.Amber)
        assertEquals(Color(0xFFFFFAF0), colors.AmberLight)
        assertEquals(Color(0xFF1A202C), colors.Ink)
        assertEquals(Color(0xFF2D3748), colors.Ink2)
        assertEquals(Color(0xFF718096), colors.Sub)
        assertEquals(Color(0xFFA0AEC0), colors.Mute)
        assertEquals(Color(0xFFA0AEC0), colors.Hint)
        assertEquals(Color(0xFFF4F6F9), colors.Bg)
        assertEquals(Color(0xFFFFFFFF), colors.Card)
        assertEquals(Color(0xFFE6EAF0), colors.Line)
        assertEquals(Color(0xFFEDF0F4), colors.Line2)
        assertEquals(Color(0xFFEDF0F4), colors.Track)
        assertEquals(Color(0xFFFFFFFF), colors.Bar)
        assertEquals(Color(0xFFFFFFFF), colors.Control)
        assertEquals(Color(0xFFFFFFFF), colors.Sheet)
        assertEquals(Color(0xFFFFFFFF), colors.OnBrand)
        assertEquals(Color(0xFFFFFFFF), colors.OnDanger)
        assertEquals(Color(0xFF2B6CB0), colors.LogoStart)
        assertEquals(Color(0xFF805AD5), colors.LogoEnd)
        assertEquals(Color(0xFFFFFFFF), colors.OnLogo)
        assertEquals(Color(0xF01A202C), colors.ToastBg)
        assertEquals(Color(0xFFFFFFFF), colors.ToastInk)
        assertEquals(Color(0x800F141E), colors.Scrim)
        assertEquals(Color(0xFFCBD5E0), colors.ToggleOff)
        assertEquals(Color(0xFFFFFFFF), colors.ToggleThumbOff)
        assertEquals(Color(0xFFFFFFFF), colors.ToggleThumbOn)
        assertEquals(Color(0xFFEEF1F5), colors.NeutralBg)
        assertEquals(Color(0xFFE8ECF2), colors.BadgeBg)
        assertEquals(Color(0xFFF6DFAB), colors.WarnBorder)
        assertEquals(Color(0xFF7B341E), colors.WarnInk)
        assertEquals(Color(0xFFCFE0F4), colors.InfoBorder)
        assertEquals(Color(0xFF2A4365), colors.InfoInk)
        assertEquals(Color(0xFFFED7D7), colors.ErrorBorder)
        assertEquals(Color(0xFF9B2C2C), colors.ErrorInk)
    }

    @Test
    fun darkPaletteUsesPrototypeSurfaceLadder() {
        val colors = DarkDaylColors
        assertEquals(Color(0xFF0F141D), colors.Bg)
        assertEquals(Color(0xFF171F2B), colors.Card)
        assertEquals(Color(0xFF1E2735), colors.Control)
        assertEquals(Color(0xFF263144), colors.Sheet)
        assertEquals(Color(0xFF131A25), colors.Bar)
        assertTrue(luminance(colors.Bg) < luminance(colors.Card))
        assertTrue(luminance(colors.Card) < luminance(colors.Control))
        assertTrue(luminance(colors.Control) < luminance(colors.Sheet))
        assertTrue(luminance(colors.Sheet) < luminance(colors.Hint))
    }

    @Test
    fun darkTextPairsMeetDesignatedContrast() {
        val c = DarkDaylColors
        assertContrast("Ink / Card", c.Ink, c.Card, 4.5)
        assertContrast("Ink2 / Card", c.Ink2, c.Card, 4.5)
        assertContrast("Sub / Card", c.Sub, c.Card, 4.5)
        assertContrast("Mute / Card", c.Mute, c.Card, 4.5)
        assertContrast("Hint / Control", c.Hint, c.Control, 4.5)
        assertContrast("Hint / Sheet", c.Hint, c.Sheet, 4.5)
        assertContrast("Sub / Sheet", c.Sub, c.Sheet, 4.5)
        assertContrast("OnBrand / Brand", c.OnBrand, c.Brand, 4.5)
        assertContrast("OnDanger / Red", c.OnDanger, c.Red, 4.5)
        assertContrast("Brand / BrandLight", c.Brand, c.BrandLight, 4.5)
        assertContrast("Green / GreenLight", c.Green, c.GreenLight, 4.5)
        assertContrast("Red / RedLight", c.Red, c.RedLight, 4.5)
        assertContrast("WarnInk / AmberLight", c.WarnInk, c.AmberLight, 4.5)
        assertContrast("InfoInk / BrandLight", c.InfoInk, c.BrandLight, 4.5)
        assertContrast("ErrorInk / RedLight", c.ErrorInk, c.RedLight, 4.5)
        assertContrast("Brand / Bg", c.Brand, c.Bg, 4.5)
    }

    @Test
    fun darkToggleMarkersMeetNonTextContrast() {
        val c = DarkDaylColors
        assertContrast("ToggleThumbOff / ToggleOff", c.ToggleThumbOff, c.ToggleOff, 3.0)
        assertContrast("ToggleThumbOn / GreenBright", c.ToggleThumbOn, c.GreenBright, 3.0)
    }

    @Test
    fun darkSemanticTextAndMarkerPairsMeetThresholds() {
        val c = DarkDaylColors
        assertContrast("Bt / BtLight", c.Bt, c.BtLight, 4.5)
        assertContrast("Sniff / SniffLight", c.Sniff, c.SniffLight, 4.5)
        assertContrast("Amber / AmberLight", c.Amber, c.AmberLight, 4.5)
        assertContrast("ToastInk / ToastBg", c.ToastInk, c.ToastBg, 4.5)
        assertContrast("Brand / Card", c.Brand, c.Card, 4.5)
        assertContrast("Mute / Bar", c.Mute, c.Bar, 4.5)
        assertContrast("OnBrand / Bt", c.OnBrand, c.Bt, 4.5)
        assertContrast("OnBrand / Sniff", c.OnBrand, c.Sniff, 4.5)
        assertContrast("OnLogo / LogoStart", c.OnLogo, c.LogoStart, 3.0)
        assertContrast("OnLogo / LogoEnd", c.OnLogo, c.LogoEnd, 3.0)
        assertContrast("Brand / Control", c.Brand, c.Control, 3.0)
        assertContrast("Mute / Control", c.Mute, c.Control, 3.0)
        assertContrast("Mute / Sheet", c.Mute, c.Sheet, 3.0)
    }

    private fun assertContrast(name: String, foreground: Color, background: Color, minimum: Double) {
        val contrast = contrast(foreground, background)
        assertTrue(contrast >= minimum, "$name was ${"%.2f".format(contrast)}:1, expected at least $minimum:1")
    }

    private fun contrast(first: Color, second: Color): Double {
        val lighter = max(luminance(first), luminance(second))
        val darker = min(luminance(first), luminance(second))
        return (lighter + 0.05) / (darker + 0.05)
    }

    private fun luminance(color: Color): Double {
        fun channel(value: Float): Double {
            val c = value.toDouble()
            return if (c <= 0.04045) c / 12.92 else ((c + 0.055) / 1.055).pow(2.4)
        }
        return 0.2126 * channel(color.red) + 0.7152 * channel(color.green) + 0.0722 * channel(color.blue)
    }
}
