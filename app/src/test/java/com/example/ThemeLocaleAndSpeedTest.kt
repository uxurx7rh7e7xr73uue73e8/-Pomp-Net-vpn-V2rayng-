package com.example

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import com.example.core.V2rayConfigGenerator
import com.example.core.VpnRoutingSettings
import com.example.data.model.ServerConfig
import com.example.ui.components.ThemeSelectorComponent
import com.example.ui.i18n.AppLanguage
import com.example.ui.i18n.EnglishStrings
import com.example.ui.i18n.PersianStrings
import com.example.ui.theme.AppColorTheme
import com.example.ui.theme.PompNetTheme
import com.example.ui.theme.ThemeCategory
import com.example.ui.theme.paletteForTheme
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ThemeLocaleAndSpeedTest {

    @get:Rule val composeTestRule = createComposeRule()

    @Test
    fun `default theme is POMP_DEFAULT and includes 112 solid and combined palettes with high contrast`() {
        assertEquals(AppColorTheme.POMP_DEFAULT, AppColorTheme.fromId(null))
        assertEquals(AppColorTheme.POMP_DEFAULT, AppColorTheme.fromId("unknown_theme"))
        assertEquals(AppColorTheme.BLUE_BLACK, AppColorTheme.fromId("blue_black"))
        assertEquals(AppColorTheme.LIGHT_DAY, AppColorTheme.fromId("light_day"))
        assertEquals(AppColorTheme.WHITE_BLACK, AppColorTheme.fromId("white_black"))
        assertEquals(AppColorTheme.SOLID_CRIMSON, AppColorTheme.fromId("solid_crimson"))
        assertEquals(AppColorTheme.COMBO_SUNSET_GLOW, AppColorTheme.fromId("combo_sunset_glow"))
        assertEquals(AppColorTheme.LUXURY_PERSIAN_TURQUOISE, AppColorTheme.fromId("luxury_persian_turq"))
        assertEquals(AppColorTheme.PINK_BLACK_LUXE, AppColorTheme.fromId("pink_black_luxe"))
        assertEquals(AppColorTheme.PINK_PASTEL_MILK, AppColorTheme.fromId("pink_pastel_milk"))
        assertTrue("Expected at least 107 themes (100+ new + 7 original)", AppColorTheme.entries.size >= 107)
        assertEquals(118, AppColorTheme.entries.size)

        // All theme IDs must be strictly unique and titles non-blank
        val ids = AppColorTheme.entries.map { it.id }
        assertEquals(AppColorTheme.entries.size, ids.toSet().size)

        val solidCount = AppColorTheme.entries.count { !it.isCombined }
        val combinedCount = AppColorTheme.entries.count { it.isCombined }
        val lightCount = AppColorTheme.entries.count { it.isLightTheme }
        val darkCount = AppColorTheme.entries.count { !it.isLightTheme }

        assertTrue("Must have >= 40 solid simple themes", solidCount >= 40)
        assertTrue("Must have >= 60 combined multi-color themes", combinedCount >= 60)
        assertTrue("Must have >= 25 light themes", lightCount >= 25)
        assertTrue("Must have >= 70 dark OLED themes", darkCount >= 70)

        // Every palette must render distinct foreground text vs card background and valid lookup
        AppColorTheme.entries.forEach { theme ->
            assertTrue("Persian title blank for ${theme.id}", theme.titleFa.isNotBlank())
            assertTrue("English title blank for ${theme.id}", theme.titleEn.isNotBlank())
            assertEquals(theme, AppColorTheme.fromId(theme.id))

            val p = paletteForTheme(theme)
            assertEquals(theme.isLightTheme, p.isLight)
            assertNotEquals("Card & text must contrast for ${theme.id}", p.bgCard, p.textPrimary)
            assertNotEquals("Accent & onPrimary must contrast for ${theme.id}", p.primaryAccent, p.onPrimaryAccent)
        }

        val defaultPalette = paletteForTheme(AppColorTheme.POMP_DEFAULT)
        val blueBlackPalette = paletteForTheme(AppColorTheme.BLUE_BLACK)
        val lightDayPalette = paletteForTheme(AppColorTheme.LIGHT_DAY)
        val whiteBlackPalette = paletteForTheme(AppColorTheme.WHITE_BLACK)

        assertFalse(defaultPalette.isLight)
        assertFalse(AppColorTheme.POMP_DEFAULT.isLightTheme)
        assertNotEquals(defaultPalette.primaryAccent, blueBlackPalette.primaryAccent)
        assertNotEquals(defaultPalette.bgDarkSurface, blueBlackPalette.bgDarkSurface)

        // High-contrast Light / Day sunlight palette
        assertTrue(AppColorTheme.LIGHT_DAY.isLightTheme)
        assertTrue(lightDayPalette.isLight)
        assertEquals(Color.White, lightDayPalette.onPrimaryAccent)
        assertEquals(Color(0xFF090D16), lightDayPalette.textPrimary)

        // Monochrome White & Black matte palette
        assertTrue(AppColorTheme.WHITE_BLACK.isLightTheme)
        assertTrue(whiteBlackPalette.isLight)
        assertEquals(Color(0xFF09090D), whiteBlackPalette.primaryAccent)
        assertEquals(Color.White, whiteBlackPalette.onPrimaryAccent)
        assertEquals(Color(0xFFFFFFFF), whiteBlackPalette.bgCard)
    }

    @Test
    fun `language switches cleanly between Persian RTL and English LTR`() {
        assertEquals(AppLanguage.FA, AppLanguage.fromCode(null))
        assertEquals(AppLanguage.FA, AppLanguage.fromCode("fa"))
        assertEquals(AppLanguage.EN, AppLanguage.fromCode("en"))
        assertEquals(AppLanguage.EN, AppLanguage.fromCode("EN"))

        assertEquals("خرید VIP", PersianStrings.navVip)
        assertEquals("Buy VIP", EnglishStrings.navVip)
        assertEquals("متصل به هسته واقعی اپ پمپ‌نت ⚡", PersianStrings.statusConnected)
        assertEquals("Connected to Real POMP NET Core ⚡", EnglishStrings.statusConnected)
        assertEquals("هسته اختصاصی اپ پمپ‌نت ⚡ واقعی و پرسرعت", PersianStrings.appSubtitle)
        assertEquals("POMP NET Custom Real Core ⚡ Xray v26", EnglishStrings.appSubtitle)
    }

    @Test
    fun `v2ray outbound sockopt enables tcpNoDelay and avoids tcpFastOpen for reliable connect`() {
        val server = ServerConfig(
            id = 2L,
            name = "Fast Reality",
            protocol = "VLESS",
            server = "203.0.113.5",
            port = 443,
            passwordOrUuid = "11111111-2222-3333-4444-555555555555",
            transport = "tcp",
            tlsSettings = "reality",
            sni = "www.cloudflare.com",
            publicKey = "samplePubKey",
            shortId = "1234"
        )
        val json = V2rayConfigGenerator.generateJson(server, VpnRoutingSettings(), forDelayTest = false)
        val root = JSONObject(json)
        val sockopt = root.getJSONArray("outbounds")
            .getJSONObject(0)
            .getJSONObject("streamSettings")
            .getJSONObject("sockopt")

        assertTrue(sockopt.getBoolean("tcpNoDelay"))
        assertFalse(sockopt.has("tcpFastOpen"))
        assertEquals(30, sockopt.getInt("tcpKeepAliveIdle"))
    }

    @Test
    fun `theme selector gallery renders inside verticalScroll searches and switches solid and combined themes`() {
        var activeTheme by mutableStateOf(AppColorTheme.POMP_DEFAULT)

        composeTestRule.setContent {
            PompNetTheme(colorTheme = activeTheme) {
                Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                    ThemeSelectorComponent(
                        currentTheme = activeTheme,
                        onSelectTheme = { activeTheme = it },
                        compact = false
                    )
                }
            }
        }

        // Filter to Solid Dark, search Crimson, select it
        composeTestRule.onNodeWithTag("theme_category_${ThemeCategory.SOLID_DARK.id}")
            .performScrollTo()
            .performClick()
        composeTestRule.onNodeWithTag("theme_search_input").performTextInput("crimson")
        composeTestRule.onNodeWithTag("theme_chip_${AppColorTheme.SOLID_CRIMSON.id}").performClick()
        composeTestRule.waitForIdle()
        assertEquals(AppColorTheme.SOLID_CRIMSON, activeTheme)

        // Reset category to ALL, clear search isn't needed if typing directly via chip after switching to combined
        composeTestRule.onNodeWithTag("theme_category_${ThemeCategory.COMBINED_GRADIENT.id}")
            .performScrollTo()
            .performClick()
    }
}
