package com.example.ui.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

enum class AppColorTheme(
    val id: String,
    val titleFa: String,
    val titleEn: String,
    val previewPrimary: Color,
    val previewSecondary: Color,
    val previewSurface: Color,
    val isLightTheme: Boolean = false,
    val category: ThemeCategory = ThemeCategory.COMBINED_GRADIENT,
    val isCombined: Boolean = true,
    val previewTertiary: Color = previewSecondary
) {
    // --- 7 Core / Classic Themes (Preserved Exactly) ---
    POMP_DEFAULT(
        id = "pomp_default",
        titleFa = "فابریک (مشکی، بنفش پررنگ و آبی نئونی)",
        titleEn = "Obsidian Black, Deep Purple & Electric Blue",
        previewPrimary = Color(0xFF168CFF),
        previewSecondary = Color(0xFF8B35FF),
        previewSurface = Color(0xFF050309),
        isLightTheme = false,
        category = ThemeCategory.NEON_CYBER,
        isCombined = true,
        previewTertiary = Color(0xFF6500FF)
    ),
    LIGHT_DAY(
        id = "light_day",
        titleFa = "روز روشن (کنتراست بالا • زیر آفتاب)",
        titleEn = "Light / Day (High Contrast)",
        previewPrimary = Color(0xFF1D4ED8),
        previewSecondary = Color(0xFF7C3AED),
        previewSurface = Color(0xFFF3F6FC),
        isLightTheme = true,
        category = ThemeCategory.SOLID_LIGHT,
        isCombined = false,
        previewTertiary = Color(0xFF0284C7)
    ),
    WHITE_BLACK(
        id = "white_black",
        titleFa = "سفید و مشکی (تک‌رنگ مات)",
        titleEn = "White & Black (Monochrome)",
        previewPrimary = Color(0xFF09090D),
        previewSecondary = Color(0xFF52525B),
        previewSurface = Color(0xFFF8F9FA),
        isLightTheme = true,
        category = ThemeCategory.SOLID_LIGHT,
        isCombined = false,
        previewTertiary = Color(0xFF27272A)
    ),
    BLUE_BLACK(
        id = "blue_black",
        titleFa = "آبی و مشکی (OLED)",
        titleEn = "Blue & Black (OLED)",
        previewPrimary = Color(0xFF00B4FF),
        previewSecondary = Color(0xFF2563EB),
        previewSurface = Color(0xFF020612),
        isLightTheme = false,
        category = ThemeCategory.SOLID_DARK,
        isCombined = false,
        previewTertiary = Color(0xFF38BDF8)
    ),
    EMERALD_BLACK(
        id = "emerald_black",
        titleFa = "سبز زمردی و مشکی",
        titleEn = "Emerald & Black",
        previewPrimary = Color(0xFF00E676),
        previewSecondary = Color(0xFF14B8A6),
        previewSurface = Color(0xFF03100A),
        isLightTheme = false,
        category = ThemeCategory.SOLID_DARK,
        isCombined = false,
        previewTertiary = Color(0xFF34D399)
    ),
    CRIMSON_GOLD(
        id = "crimson_gold",
        titleFa = "قرمز و طلایی لوکس",
        titleEn = "Crimson & Gold",
        previewPrimary = Color(0xFFFBBF24),
        previewSecondary = Color(0xFFF43F5E),
        previewSurface = Color(0xFF14050A),
        isLightTheme = false,
        category = ThemeCategory.LUXURY_NATURE,
        isCombined = true,
        previewTertiary = Color(0xFFBE123C)
    ),
    ICE_MATTE(
        id = "ice_matte",
        titleFa = "یخی مات و مشکی",
        titleEn = "Matte Ice & Obsidian",
        previewPrimary = Color(0xFF7DD3FC),
        previewSecondary = Color(0xFF94A3B8),
        previewSurface = Color(0xFF090D16),
        isLightTheme = false,
        category = ThemeCategory.SOLID_DARK,
        isCombined = false,
        previewTertiary = Color(0xFFBAE6FD)
    ),

    // --- Group A: 22 Solid Dark / Simple OLED Monochrome Themes ---
    SOLID_CRIMSON("solid_crimson", "قرمز خالص (تیره)", "Pure Crimson", Color(0xFFEF4444), Color(0xFFB91C1C), Color(0xFF1A0507), false, ThemeCategory.SOLID_DARK, false, Color(0xFFF87171)),
    SOLID_SCARLET("solid_scarlet", "اسکارلت آتشین ساده", "Solid Scarlet", Color(0xFFFF3D57), Color(0xFFD50032), Color(0xFF1C040A), false, ThemeCategory.SOLID_DARK, false, Color(0xFFFF6E82)),
    SOLID_ROSE("solid_rose", "رز تیره ساده", "Matte Dark Rose", Color(0xFFF43F5E), Color(0xFFBE123C), Color(0xFF1B070D), false, ThemeCategory.SOLID_DARK, false, Color(0xFFFB7185)),
    SOLID_ORANGE("solid_orange", "نارنجی خالص (تیره)", "Pure Amber Orange", Color(0xFFF97316), Color(0xFFC2410C), Color(0xFF1A0B03), false, ThemeCategory.SOLID_DARK, false, Color(0xFFFB923C)),
    SOLID_TANGERINE("solid_tangerine", "نارنگی مات ساده", "Solid Tangerine", Color(0xFFFF8A00), Color(0xFFCC6600), Color(0xFF180D02), false, ThemeCategory.SOLID_DARK, false, Color(0xFFFFB74D)),
    SOLID_GOLD("solid_gold", "طلایی خالص (تیره)", "Pure Solid Gold", Color(0xFFFACC15), Color(0xFFCA8A04), Color(0xFF151102), false, ThemeCategory.SOLID_DARK, false, Color(0xFFFDE047)),
    SOLID_YELLOW("solid_yellow", "زرد الکتریک ساده", "Pure Electric Yellow", Color(0xFFEAB308), Color(0xFFA16207), Color(0xFF141003), false, ThemeCategory.SOLID_DARK, false, Color(0xFFFEF08A)),
    SOLID_LIME("solid_lime", "سبز لیمویی ساده", "Solid Neon Lime", Color(0xFF84CC16), Color(0xFF4D7C0F), Color(0xFF0B1403), false, ThemeCategory.SOLID_DARK, false, Color(0xFFA3E635)),
    SOLID_MINT("solid_mint", "نعنایی تیره ساده", "Solid Dark Mint", Color(0xFF34D399), Color(0xFF059669), Color(0xFF03140D), false, ThemeCategory.SOLID_DARK, false, Color(0xFF6EE7B7)),
    SOLID_TEAL("solid_teal", "سبز آبی تیره ساده", "Solid Deep Teal", Color(0xFF14B8A6), Color(0xFF0F766E), Color(0xFF031312), false, ThemeCategory.SOLID_DARK, false, Color(0xFF2DD4BF)),
    SOLID_CYAN("solid_cyan", "فیروزه‌ای خالص OLED", "Pure Cyan OLED", Color(0xFF06B6D4), Color(0xFF0E7490), Color(0xFF031218), false, ThemeCategory.SOLID_DARK, false, Color(0xFF22D3EE)),
    SOLID_SKY("solid_sky", "آبی آسمانی تیره", "Solid Deep Sky", Color(0xFF38BDF8), Color(0xFF0284C7), Color(0xFF04101B), false, ThemeCategory.SOLID_DARK, false, Color(0xFF7DD3FC)),
    SOLID_COBALT("solid_cobalt", "آبی کبالت خالص", "Solid Cobalt", Color(0xFF3B82F6), Color(0xFF1D4ED8), Color(0xFF040B1B), false, ThemeCategory.SOLID_DARK, false, Color(0xFF60A5FA)),
    SOLID_INDIGO("solid_indigo", "نیلی ساده (تیره)", "Solid Deep Indigo", Color(0xFF6366F1), Color(0xFF4338CA), Color(0xFF08081C), false, ThemeCategory.SOLID_DARK, false, Color(0xFF818CF8)),
    SOLID_VIOLET("solid_violet", "بنفش خالص (تیره)", "Pure Solid Violet", Color(0xFF8B5CF6), Color(0xFF6D28D9), Color(0xFF0E071B), false, ThemeCategory.SOLID_DARK, false, Color(0xFFA78BFA)),
    SOLID_MAGENTA("solid_magenta", "سرخابی ساده (تیره)", "Solid Magenta", Color(0xFFD946EF), Color(0xFFA21CAF), Color(0xFF17061C), false, ThemeCategory.SOLID_DARK, false, Color(0xFFE879F9)),
    SOLID_PINK("solid_pink", "صورتی ساده (تیره)", "Solid Hot Pink", Color(0xFFEC4899), Color(0xFFBE185D), Color(0xFF1A0612), false, ThemeCategory.SOLID_DARK, false, Color(0xFFF472B6)),
    SOLID_SILVER("solid_silver", "نقره‌ای متالیک تیره", "Matte Silver Steel", Color(0xFFCBD5E1), Color(0xFF64748B), Color(0xFF0C0F14), false, ThemeCategory.SOLID_DARK, false, Color(0xFFE2E8F0)),
    SOLID_GRAPHITE("solid_graphite", "نوک‌مدادی مات", "Matte Graphite Gray", Color(0xFFA1A1AA), Color(0xFF52525B), Color(0xFF0D0D10), false, ThemeCategory.SOLID_DARK, false, Color(0xFFD4D4D8)),
    SOLID_BRONZE("solid_bronze", "برنزی ساده (تیره)", "Matte Dark Bronze", Color(0xFFD97706), Color(0xFF92400E), Color(0xFF160E05), false, ThemeCategory.SOLID_DARK, false, Color(0xFFF59E0B)),
    SOLID_COFFEE("solid_coffee", "قهوه‌ای اسپرسو", "Espresso Coffee", Color(0xFFC08457), Color(0xFF7C4A2D), Color(0xFF140C08), false, ThemeCategory.SOLID_DARK, false, Color(0xFFD9A378)),
    SOLID_PURE_OLED_WHITE("solid_oled_bw", "مشکی مطلق و سفید خالص", "Pure OLED Black & White", Color(0xFFFFFFFF), Color(0xFF9CA3AF), Color(0xFF050507), false, ThemeCategory.SOLID_DARK, false, Color(0xFFE5E7EB)),

    // --- Group B: 18 Solid Light / Clean Daylight Paper Themes ---
    LIGHT_PURE_BLUE("light_pure_blue", "آبی روشن ساده", "Clean Sky Light", Color(0xFF0284C7), Color(0xFF0369A1), Color(0xFFDBEAFE), true, ThemeCategory.SOLID_LIGHT, false, Color(0xFF38BDF8)),
    LIGHT_PURE_RED("light_pure_red", "قرمز یاقوتی روشن", "Ruby White Light", Color(0xFFDC2626), Color(0xFF991B1B), Color(0xFFFEE2E2), true, ThemeCategory.SOLID_LIGHT, false, Color(0xFFEF4444)),
    LIGHT_PURE_GREEN("light_pure_green", "سبز چمنی روشن", "Fresh Green Light", Color(0xFF15803D), Color(0xFF166534), Color(0xFFDCFCE7), true, ThemeCategory.SOLID_LIGHT, false, Color(0xFF22C55E)),
    LIGHT_PURE_PURPLE("light_pure_purple", "بنفش یاسی روشن", "Iris White Light", Color(0xFF7C3AED), Color(0xFF5B21B6), Color(0xFFEDE9FE), true, ThemeCategory.SOLID_LIGHT, false, Color(0xFF8B5CF6)),
    LIGHT_PURE_ORANGE("light_pure_orange", "نارنجی مرجانی روشن", "Coral Light", Color(0xFFEA580C), Color(0xFFC2410C), Color(0xFFFFEDD5), true, ThemeCategory.SOLID_LIGHT, false, Color(0xFFF97316)),
    LIGHT_PURE_TEAL("light_pure_teal", "فیروزه‌ای روشن", "Teal Paper Light", Color(0xFF0D9488), Color(0xFF115E59), Color(0xFFCCFBF1), true, ThemeCategory.SOLID_LIGHT, false, Color(0xFF14B8A6)),
    LIGHT_PURE_PINK("light_pure_pink", "صورتی ملایم روشن", "Rose Paper Light", Color(0xFFDB2777), Color(0xFF9D174D), Color(0xFFFCE7F3), true, ThemeCategory.SOLID_LIGHT, false, Color(0xFFEC4899)),
    LIGHT_WARM_CREAM("light_warm_cream", "کرم گرم و لاته", "Warm Cream Latte", Color(0xFF92400E), Color(0xFF78350F), Color(0xFFFEF3C7), true, ThemeCategory.SOLID_LIGHT, false, Color(0xFFB45309)),
    LIGHT_MINT_PAPER("light_mint_paper", "کاغذ نعنایی روشن", "Mint Breeze Light", Color(0xFF059669), Color(0xFF047857), Color(0xFFD1FAE5), true, ThemeCategory.SOLID_LIGHT, false, Color(0xFF10B981)),
    LIGHT_LAVENDER_PAPER("light_lavender_paper", "اسطوخودوسی روشن", "Lavender Paper", Color(0xFF6D28D9), Color(0xFF4C1D95), Color(0xFFF3E8FF), true, ThemeCategory.SOLID_LIGHT, false, Color(0xFF9333EA)),
    LIGHT_PEACH_PAPER("light_peach_paper", "هلویی روشن", "Soft Peach Light", Color(0xFFE11D48), Color(0xFF9F1239), Color(0xFFFFE4E6), true, ThemeCategory.SOLID_LIGHT, false, Color(0xFFF43F5E)),
    LIGHT_SAND_GOLD("light_sand_gold", "شنی و طلایی روشن", "Desert Sand Light", Color(0xFFB45309), Color(0xFF92400E), Color(0xFFFEF9C3), true, ThemeCategory.SOLID_LIGHT, false, Color(0xFFD97706)),
    LIGHT_ARCTIC_ICE("light_arctic_ice", "برفی و آبی یخی", "Arctic Snow Light", Color(0xFF0369A1), Color(0xFF075985), Color(0xFFE0F2FE), true, ThemeCategory.SOLID_LIGHT, false, Color(0xFF0284C7)),
    LIGHT_SAGE_MATTE("light_sage_matte", "سبز مریم‌گلی روشن", "Sage Paper Light", Color(0xFF3F6212), Color(0xFF365314), Color(0xFFECFCCB), true, ThemeCategory.SOLID_LIGHT, false, Color(0xFF65A30D)),
    LIGHT_SLATE_CLEAN("light_slate_clean", "طوسی نقره‌ای روشن", "Clean Slate Light", Color(0xFF334155), Color(0xFF1E293B), Color(0xFFE2E8F0), true, ThemeCategory.SOLID_LIGHT, false, Color(0xFF475569)),
    LIGHT_CHERRY_BLOSSOM("light_cherry_blossom", "شکوفه گیلاس روشن", "Sakura White", Color(0xFFBE185D), Color(0xFF831843), Color(0xFFFDF2F8), true, ThemeCategory.SOLID_LIGHT, false, Color(0xFFE11D48)),
    LIGHT_SUNFLOWER("light_sunflower", "آفتاب‌گردان روشن", "Amber Cream Light", Color(0xFFD97706), Color(0xFF92400E), Color(0xFFFEF3C7), true, ThemeCategory.SOLID_LIGHT, false, Color(0xFFF59E0B)),
    LIGHT_INDIGO_PAPER("light_indigo_paper", "لاجوردی و سفید", "Royal Ink Light", Color(0xFF3730A3), Color(0xFF312E81), Color(0xFFE0E7FF), true, ThemeCategory.SOLID_LIGHT, false, Color(0xFF4F46E5)),

    // --- Group C: 30 Combined Multi-Color Dark & Gradient Themes ---
    COMBO_SUNSET_GLOW("combo_sunset_glow", "غروب آتشین (نارنجی + سرخابی)", "Fire Sunset", Color(0xFFFF7043), Color(0xFFE91E63), Color(0xFF1A0712), false, ThemeCategory.COMBINED_GRADIENT, true, Color(0xFFFFB74D)),
    COMBO_AURORA_BOREALIS("combo_aurora", "شفق قطبی (زمرد + بنفش)", "Aurora Borealis", Color(0xFF00E5A3), Color(0xFF9333EA), Color(0xFF06131A), false, ThemeCategory.COMBINED_GRADIENT, true, Color(0xFF38BDF8)),
    COMBO_CYBER_SYNTHWAVE("combo_synthwave", "سینت‌ویو (صورتی + آبی نئون)", "Synthwave 84", Color(0xFFFF2A85), Color(0xFF00D4FF), Color(0xFF13061F), false, ThemeCategory.COMBINED_GRADIENT, true, Color(0xFF8B5CF6)),
    COMBO_OCEAN_ABYSS("combo_ocean_abyss", "اعماق اقیانوس (فیروزه + لاجورد)", "Ocean Abyss", Color(0xFF00E5FF), Color(0xFF3B82F6), Color(0xFF030F1F), false, ThemeCategory.COMBINED_GRADIENT, true, Color(0xFF14B8A6)),
    COMBO_VOLCANO_LAVA("combo_volcano_lava", "گدازه آتشفشان (قرمز + کهربایی)", "Volcano Lava", Color(0xFFFF3D00), Color(0xFFFFAB00), Color(0xFF1A0502), false, ThemeCategory.COMBINED_GRADIENT, true, Color(0xFFFF1744)),
    COMBO_COSMIC_NEBULA("combo_cosmic_nebula", "سحابی کهکشانی (نیلی + صورتی)", "Cosmic Nebula", Color(0xFFC084FC), Color(0xFFF472B6), Color(0xFF100720), false, ThemeCategory.COMBINED_GRADIENT, true, Color(0xFF60A5FA)),
    COMBO_TOXIC_MATRIX("combo_toxic_matrix", "ماتریکس اسیدی (فسفری + فیروزه)", "Acid Matrix", Color(0xFF76FF03), Color(0xFF00E5FF), Color(0xFF041406), false, ThemeCategory.COMBINED_GRADIENT, true, Color(0xFF00E676)),
    COMBO_ROYAL_VELVET("combo_royal_velvet", "مخمل سلطنتی (زرشکی + بنفش)", "Royal Velvet", Color(0xFFE11D48), Color(0xFF8B5CF6), Color(0xFF160514), false, ThemeCategory.COMBINED_GRADIENT, true, Color(0xFFF472B6)),
    COMBO_PEACOCK_PLUME("combo_peacock", "پر طاووسی (سبز + آبی کبالت)", "Peacock Plume", Color(0xFF10B981), Color(0xFF2563EB), Color(0xFF041517), false, ThemeCategory.COMBINED_GRADIENT, true, Color(0xFF06B6D4)),
    COMBO_TROPICAL_MANGO("combo_mango", "انبه و توت‌فرنگی (زرد + سرخابی)", "Tropical Mango", Color(0xFFFBBF24), Color(0xFFEC4899), Color(0xFF190A0E), false, ThemeCategory.COMBINED_GRADIENT, true, Color(0xFFF97316)),
    COMBO_BLUEBERRY_MINT("combo_blueberry_mint", "بلوبری و نعنا (آبی + نعنایی)", "Blueberry Mint", Color(0xFF60A5FA), Color(0xFF34D399), Color(0xFF05121A), false, ThemeCategory.COMBINED_GRADIENT, true, Color(0xFF818CF8)),
    COMBO_SOLAR_ECLIPSE("combo_solar_eclipse", "خورشیدگرفتگی (نارنجی + فیروزه)", "Solar Eclipse", Color(0xFFFF6D00), Color(0xFF00B8D4), Color(0xFF140905), false, ThemeCategory.COMBINED_GRADIENT, true, Color(0xFFFFD600)),
    COMBO_MIDNIGHT_RAINBOW("combo_midnight_rainbow", "رنگین‌کمان شب (بنفش + آبی + سبز)", "Midnight Prism", Color(0xFF38BDF8), Color(0xFFD946EF), Color(0xFF09091B), false, ThemeCategory.COMBINED_GRADIENT, true, Color(0xFF00E676)),
    COMBO_PLASMA_ARC("combo_plasma_arc", "قوس پلاسما (یخی + آبی + بنفش)", "Plasma Arc", Color(0xFF93C5FD), Color(0xFFA855F7), Color(0xFF090B1E), false, ThemeCategory.COMBINED_GRADIENT, true, Color(0xFF38BDF8)),
    COMBO_INFERNO_VIOLET("combo_inferno_violet", "دوزخ بنفش (آلبالویی + یاسی)", "Inferno Violet", Color(0xFFF43F5E), Color(0xFFA855F7), Color(0xFF190615), false, ThemeCategory.COMBINED_GRADIENT, true, Color(0xFFFB7185)),
    COMBO_CHERRY_COLA("combo_cherry_cola", "آلبالویی و شامپاین طلایی", "Cherry Champagne", Color(0xFFE11D48), Color(0xFFF59E0B), Color(0xFF170709), false, ThemeCategory.COMBINED_GRADIENT, true, Color(0xFFFDE047)),
    COMBO_EMERALD_SAPPHIRE("combo_emerald_sapphire", "زمرد و یاقوت کبود", "Emerald Sapphire", Color(0xFF00E676), Color(0xFF3B82F6), Color(0xFF041314), false, ThemeCategory.COMBINED_GRADIENT, true, Color(0xFF2DD4BF)),
    COMBO_COPPER_TURQUOISE("combo_copper_turquoise", "مس براق و فیروزه نیشابور", "Copper & Turquoise", Color(0xFF2DD4BF), Color(0xFFEA580C), Color(0xFF0E1112), false, ThemeCategory.COMBINED_GRADIENT, true, Color(0xFFFB923C)),
    COMBO_DARK_BUBBLEGUM("combo_dark_bubblegum", "آدامسی تیره (آبی + صورتی)", "Dark Bubblegum", Color(0xFFF472B6), Color(0xFF38BDF8), Color(0xFF13091B), false, ThemeCategory.COMBINED_GRADIENT, true, Color(0xFFC084FC)),
    COMBO_FOREST_FIRE("combo_forest_fire", "آتش جنگل (سبز + نارنجی)", "Forest Fire", Color(0xFF22C55E), Color(0xFFF97316), Color(0xFF0B1406), false, ThemeCategory.COMBINED_GRADIENT, true, Color(0xFFFACC15)),
    COMBO_NORDIC_DUSK("combo_nordic_dusk", "شفق نوردیک (فولادی + رز یخی)", "Nordic Dusk", Color(0xFF7DD3FC), Color(0xFFF9A8D4), Color(0xFF0B111C), false, ThemeCategory.COMBINED_GRADIENT, true, Color(0xFFA5B4FC)),
    COMBO_GALAXY_FIREWORKS("combo_galaxy_fireworks", "آتش‌بازی کهکشان (طلا + سرخابی)", "Galaxy Fireworks", Color(0xFFFACC15), Color(0xFFD946EF), Color(0xFF10071A), false, ThemeCategory.COMBINED_GRADIENT, true, Color(0xFF00E5FF)),
    COMBO_AMETHYST_GOLD("combo_amethyst_gold", "آمتیست و طلای زرد", "Amethyst & Gold", Color(0xFFA855F7), Color(0xFFFBBF24), Color(0xFF13091A), false, ThemeCategory.COMBINED_GRADIENT, true, Color(0xFFC084FC)),
    COMBO_JADE_CORAL("combo_jade_coral", "یشم سبز و مرجانی", "Jade & Coral", Color(0xFF14B8A6), Color(0xFFFB7185), Color(0xFF081414), false, ThemeCategory.COMBINED_GRADIENT, true, Color(0xFF5EEAD4)),
    COMBO_OBS_TEAL_PINK("combo_obs_teal_pink", "تیل و صورتی نئون", "Teal & Neon Pink", Color(0xFF2DD4BF), Color(0xFFFF2A85), Color(0xFF081216), false, ThemeCategory.COMBINED_GRADIENT, true, Color(0xFF38BDF8)),
    COMBO_BUMBLEBEE_PRO("combo_bumblebee_pro", "زنبوری اسپرت (زرد + فیروزه‌ای)", "Sport Bumblebee", Color(0xFFFDE047), Color(0xFF06B6D4), Color(0xFF141203), false, ThemeCategory.COMBINED_GRADIENT, true, Color(0xFFF59E0B)),
    COMBO_BLOOD_MOON("combo_blood_moon", "ماه خونین (قرمز + بنفش شب)", "Blood Moon", Color(0xFFFF1744), Color(0xFF7C3AED), Color(0xFF17040B), false, ThemeCategory.COMBINED_GRADIENT, true, Color(0xFFF43F5E)),
    COMBO_CARIBBEAN_NIGHT("combo_caribbean_night", "شب کارائیب (فیروزه + لیمویی)", "Caribbean Night", Color(0xFF00E5FF), Color(0xFFA3E635), Color(0xFF041416), false, ThemeCategory.COMBINED_GRADIENT, true, Color(0xFF2DD4BF)),
    COMBO_SILK_VIOLET_ROSE("combo_silk_violet_rose", "ابریشم بنفش و رز", "Silk Violet Rose", Color(0xFFC084FC), Color(0xFFF43F5E), Color(0xFF140716), false, ThemeCategory.COMBINED_GRADIENT, true, Color(0xFFE879F9)),
    COMBO_TITANIUM_CYBER("combo_titanium_cyber", "تیتانیوم آبی و نارنجی", "Titanium Blue-Orange", Color(0xFF38BDF8), Color(0xFFFB923C), Color(0xFF0A1019), false, ThemeCategory.COMBINED_GRADIENT, true, Color(0xFF94A3B8)),

    // --- Group D: 15 Combined Multi-Color Light & Pastel Daylight Themes ---
    COMBO_LIGHT_SUNRISE("combo_light_sunrise", "طلوع روشن (مرجانی + بنفش)", "Sunrise Light", Color(0xFFE11D48), Color(0xFF7C3AED), Color(0xFFFFE4E6), true, ThemeCategory.COMBINED_GRADIENT, true, Color(0xFFF97316)),
    COMBO_LIGHT_OCEAN_BREEZE("combo_light_ocean", "نسیم دریا روشن (آبی + نعنا)", "Ocean Breeze Light", Color(0xFF0284C7), Color(0xFF0D9488), Color(0xFFE0F2FE), true, ThemeCategory.COMBINED_GRADIENT, true, Color(0xFF059669)),
    COMBO_LIGHT_COTTON_CANDY("combo_light_cotton", "پشمک پاستلی (صورتی + آبی)", "Cotton Candy Light", Color(0xFFDB2777), Color(0xFF2563EB), Color(0xFFFCE7F3), true, ThemeCategory.COMBINED_GRADIENT, true, Color(0xFF7C3AED)),
    COMBO_LIGHT_LEMON_MINT("combo_light_lemon_mint", "لیموناد نعنایی روشن", "Lemon Mint Light", Color(0xFF059669), Color(0xFFD97706), Color(0xFFECFCCB), true, ThemeCategory.COMBINED_GRADIENT, true, Color(0xFF0D9488)),
    COMBO_LIGHT_BERRY_CREAM("combo_light_berry_cream", "کرم توت‌فرنگی روشن", "Berry Cream Light", Color(0xFFBE123C), Color(0xFF6D28D9), Color(0xFFFDF2F8), true, ThemeCategory.COMBINED_GRADIENT, true, Color(0xFFDB2777)),
    COMBO_LIGHT_GOLD_NAVY("combo_light_gold_navy", "سرمه‌ای و طلایی (روشن)", "Navy & Gold Light", Color(0xFF1E3A8A), Color(0xFFB45309), Color(0xFFDBEAFE), true, ThemeCategory.COMBINED_GRADIENT, true, Color(0xFFD97706)),
    COMBO_LIGHT_EMERALD_SKY("combo_light_emerald_sky", "زمرد و آسمان (روشن)", "Emerald Sky Light", Color(0xFF047857), Color(0xFF0284C7), Color(0xFFD1FAE5), true, ThemeCategory.COMBINED_GRADIENT, true, Color(0xFF0D9488)),
    COMBO_LIGHT_ROSE_VIOLET("combo_light_rose_violet", "رز و یاس پاستلی (روشن)", "Rose & Violet Light", Color(0xFFE11D48), Color(0xFF6D28D9), Color(0xFFF3E8FF), true, ThemeCategory.COMBINED_GRADIENT, true, Color(0xFFDB2777)),
    COMBO_LIGHT_MANGO_CORAL("combo_light_mango_coral", "انبه و مرجان تابستانی", "Mango Coral Light", Color(0xFFEA580C), Color(0xFFDB2777), Color(0xFFFFEDD5), true, ThemeCategory.COMBINED_GRADIENT, true, Color(0xFFD97706)),
    COMBO_LIGHT_ICE_LAVENDER("combo_light_ice_lav", "صبح برفی و یاسی", "Ice Lavender Light", Color(0xFF4F46E5), Color(0xFF0284C7), Color(0xFFE0E7FF), true, ThemeCategory.COMBINED_GRADIENT, true, Color(0xFF7C3AED)),
    COMBO_LIGHT_COPPER_TEAL("combo_light_copper_teal", "مس و فیروزه (روشن)", "Copper & Teal Light", Color(0xFF0F766E), Color(0xFFC2410C), Color(0xFFCCFBF1), true, ThemeCategory.COMBINED_GRADIENT, true, Color(0xFFD97706)),
    COMBO_LIGHT_SPRING_MEADOW("combo_light_spring", "دشت بهاری روشن", "Spring Meadow Light", Color(0xFF15803D), Color(0xFF7C3AED), Color(0xFFDCFCE7), true, ThemeCategory.COMBINED_GRADIENT, true, Color(0xFF0284C7)),
    COMBO_LIGHT_PEARL_RUBY("combo_light_pearl_ruby", "مروارید و یاقوت (روشن)", "Pearl & Ruby Light", Color(0xFFB91C1C), Color(0xFF1D4ED8), Color(0xFFFEE2E2), true, ThemeCategory.COMBINED_GRADIENT, true, Color(0xFF7C3AED)),
    COMBO_LIGHT_CARAMEL_ESPRESSO("combo_light_caramel", "کارامل و اسپرسو روشن", "Caramel Mocha Light", Color(0xFF7C2D12), Color(0xFFD97706), Color(0xFFFEF3C7), true, ThemeCategory.COMBINED_GRADIENT, true, Color(0xFFB45309)),
    COMBO_LIGHT_PRISM_PASTEL("combo_light_prism", "منشور پاستلی روشن", "Pastel Prism Light", Color(0xFF2563EB), Color(0xFFDB2777), Color(0xFFE0E7FF), true, ThemeCategory.COMBINED_GRADIENT, true, Color(0xFF059669)),

    // --- Group E: 10 Neon, Cyber & Gaming Editions ---
    NEON_LASER_GREEN("neon_laser_green", "لیزر سبز گیمینگ", "Laser Gaming Green", Color(0xFF00FF66), Color(0xFF00E5FF), Color(0xFF021409), false, ThemeCategory.NEON_CYBER, true, Color(0xFF76FF03)),
    NEON_HYPER_PINK("neon_hyper_pink", "هایپر پینک لیزری", "Hyper Pink Laser", Color(0xFFFF007F), Color(0xFFD500F9), Color(0xFF190211), false, ThemeCategory.NEON_CYBER, true, Color(0xFF00E5FF)),
    NEON_ELECTRIC_LIME("neon_electric_lime", "لیمویی الکتریک و بنفش", "Electric Lime-Violet", Color(0xFFC6FF00), Color(0xFFAA00FF), Color(0xFF0C1402), false, ThemeCategory.NEON_CYBER, true, Color(0xFF00E676)),
    NEON_CYBERPUNK_YELLOW("neon_cyberpunk_2077", "سایبرپانک (زرد + آبی)", "Cyberpunk 2077", Color(0xFFFCEE09), Color(0xFF00F0FF), Color(0xFF141202), false, ThemeCategory.NEON_CYBER, true, Color(0xFFFF003C)),
    NEON_TRON_LEGACY("neon_tron_legacy", "ترون لگاسی (آبی + نارنجی)", "Tron Legacy", Color(0xFF00F0FF), Color(0xFFFF6E00), Color(0xFF021017), false, ThemeCategory.NEON_CYBER, true, Color(0xFF38BDF8)),
    NEON_VAPORWAVE("neon_vaporwave", "ویپروویو ریترو", "Retro Vaporwave", Color(0xFFFF71CE), Color(0xFF01CDFE), Color(0xFF14061E), false, ThemeCategory.NEON_CYBER, true, Color(0xFFB967FF)),
    NEON_ACID_RAIN("neon_acid_rain", "باران اسیدی (نئونی)", "Acid Rain Neon", Color(0xFF39FF14), Color(0xFFFF10F0), Color(0xFF061504), false, ThemeCategory.NEON_CYBER, true, Color(0xFF00FFFF)),
    NEON_RGB_GAMING("neon_rgb_gaming", "آر‌جی‌بی گیمینگ پرو", "Pro RGB Gaming", Color(0xFFFF1744), Color(0xFF00E5FF), Color(0xFF0D0614), false, ThemeCategory.NEON_CYBER, true, Color(0xFF00E676)),
    NEON_ULTRA_VIOLET("neon_ultra_violet", "فرابنفش نئونی", "Ultraviolet Cyber", Color(0xFFAA00FF), Color(0xFF00B0FF), Color(0xFF11031F), false, ThemeCategory.NEON_CYBER, true, Color(0xFFFF4081)),
    NEON_PLASMA_ORANGE("neon_plasma_orange", "نارنجی پلاسما و بنفش", "Plasma Orange Neon", Color(0xFFFF5500), Color(0xFFD500F9), Color(0xFF190802), false, ThemeCategory.NEON_CYBER, true, Color(0xFFFFD600)),

    // --- Group F: 10 Luxury, Metallic & Precious Stone Editions ---
    LUXURY_CHAMPAGNE_GOLD("luxury_champagne", "شامپاینی و طلای لوکس", "Champagne Gold", Color(0xFFF3D078), Color(0xFFB48126), Color(0xFF141008), false, ThemeCategory.LUXURY_NATURE, true, Color(0xFFFDE68A)),
    LUXURY_ROSE_GOLD("luxury_rose_gold", "رزگلد لوکس و مخملی", "Velvet Rose Gold", Color(0xFFF5B7B1), Color(0xFFE11D48), Color(0xFF170B0E), false, ThemeCategory.LUXURY_NATURE, true, Color(0xFFFDA4AF)),
    LUXURY_BLACK_DIAMOND("luxury_black_diamond", "الماس سیاه و پلاتین", "Black Diamond", Color(0xFFE2E8F0), Color(0xFF38BDF8), Color(0xFF080C12), false, ThemeCategory.LUXURY_NATURE, true, Color(0xFF94A3B8)),
    LUXURY_ROYAL_EMERALD("luxury_royal_emerald", "زمرد سلطنتی و طلای ۲۴ عیار", "Royal Emerald & Gold", Color(0xFF10B981), Color(0xFFFBBF24), Color(0xFF04140D), false, ThemeCategory.LUXURY_NATURE, true, Color(0xFFFDE047)),
    LUXURY_RUBY_CROWN("luxury_ruby_crown", "تاج یاقوت سرخ و رزگلد", "Ruby Crown", Color(0xFFE11D48), Color(0xFFF5B7B1), Color(0xFF18050A), false, ThemeCategory.LUXURY_NATURE, true, Color(0xFFFBBF24)),
    LUXURY_SAPPHIRE_PLATINUM("luxury_sapphire_plat", "یاقوت کبود و پلاتین", "Sapphire Platinum", Color(0xFF3B82F6), Color(0xFFE2E8F0), Color(0xFF060E1F), false, ThemeCategory.LUXURY_NATURE, true, Color(0xFF93C5FD)),
    LUXURY_OBSIDIAN_AMBER("luxury_obsidian_amber", "ابسیدین و کهربای سلطنتی", "Obsidian Amber", Color(0xFFF59E0B), Color(0xFFEF4444), Color(0xFF120B03), false, ThemeCategory.LUXURY_NATURE, true, Color(0xFFFCD34D)),
    LUXURY_PERSIAN_TURQUOISE("luxury_persian_turq", "فیروزه ایرانی و طلا", "Persian Turquoise Gold", Color(0xFF00D8D6), Color(0xFFFBBF24), Color(0xFF041416), false, ThemeCategory.LUXURY_NATURE, true, Color(0xFF5EFCE8)),
    LUXURY_MIDNIGHT_BRONZE("luxury_midnight_bronze", "برنز نیمه‌شب و شامپاین", "Midnight Bronze", Color(0xFFCD7F32), Color(0xFFF3D078), Color(0xFF120C07), false, ThemeCategory.LUXURY_NATURE, true, Color(0xFFD97706)),
    LUXURY_CARBON_TITANIUM("luxury_carbon_titanium", "فیبر کربن و تیتانیوم سرخ", "Carbon Red Titanium", Color(0xFFCBD5E1), Color(0xFFEF4444), Color(0xFF0B0C0E), false, ThemeCategory.LUXURY_NATURE, true, Color(0xFF64748B)),

    // --- Group G: 6 Signature Pink Editions (رنگ‌های صورتی خفن) ---
    PINK_BLACK_LUXE("pink_black_luxe", "صورتی و مشکی خفن (OLED)", "Pink & Black Luxe", Color(0xFFFF4D94), Color(0xFFFF85B3), Color(0xFF0F0409), false, ThemeCategory.SOLID_DARK, false, Color(0xFFF472B6)),
    PINK_BARBIE_NEON("pink_barbie_neon", "صورتی باربی نئونی", "Neon Barbie Pink", Color(0xFFFF1493), Color(0xFFFF77E9), Color(0xFF190312), false, ThemeCategory.NEON_CYBER, true, Color(0xFFEC4899)),
    PINK_DIAMOND("pink_diamond", "صورتی الماسی و نقره‌ای", "Pink Diamond", Color(0xFFF472B6), Color(0xFFE2E8F0), Color(0xFF140812), false, ThemeCategory.LUXURY_NATURE, true, Color(0xFFFBCFE8)),
    PINK_SAKURA_NIGHT("pink_sakura_night", "شکوفه صورتی و بنفش شب", "Sakura Night Pink", Color(0xFFFF66B2), Color(0xFFA855F7), Color(0xFF160514), false, ThemeCategory.COMBINED_GRADIENT, true, Color(0xFFF43F5E)),
    PINK_GOLD_BLUSH("pink_gold_blush", "صورتی مخملی و طلایی", "Blush Pink & Gold", Color(0xFFFB7185), Color(0xFFFBBF24), Color(0xFF17070D), false, ThemeCategory.LUXURY_NATURE, true, Color(0xFFF472B6)),
    PINK_PASTEL_MILK("pink_pastel_milk", "صورتی پاستلی روشن (شیری)", "Pastel Milk Pink Light", Color(0xFFEC4899), Color(0xFFF472B6), Color(0xFFFCE7F3), true, ThemeCategory.SOLID_LIGHT, false, Color(0xFFFBCFE8));

    companion object {
        fun fromId(id: String?): AppColorTheme =
            entries.firstOrNull { it.id == id } ?: POMP_DEFAULT
    }
}

data class PompPalette(
    val bgDark: Color,
    val bgDarkSurface: Color,
    val bgCard: Color,
    val bgCardElevated: Color,
    val primaryAccent: Color,
    val primaryGlow: Color,
    val secondaryAccent: Color,
    val deepAccent: Color,
    val violetAccent: Color,
    val cyberGlow: Color,
    val borderSubtle: Color,
    val borderHighlight: Color,
    val glassSurfaceTint: Color,
    val glassFrostOverlay: Color,
    val textPrimary: Color = Color(0xFFFFFFFF),
    val textSecondary: Color = Color(0xFFB6C2D6),
    val textMuted: Color = Color(0xFF7C8BA1),
    val accentSuccess: Color = Color(0xFF00E676),
    val accentError: Color = Color(0xFFFF1744),
    val accentWarning: Color = Color(0xFFFFAB00),
    val onPrimaryAccent: Color = Color(0xFF030306),
    val isLight: Boolean = false
)

fun paletteForTheme(theme: AppColorTheme): PompPalette = when (theme) {
    AppColorTheme.POMP_DEFAULT -> PompPalette(
        bgDark = Color(0xFF050309),
        bgDarkSurface = Color(0xFF090516),
        bgCard = Color(0xFF110924),
        bgCardElevated = Color(0xFF190E36),
        primaryAccent = Color(0xFF168CFF),
        primaryGlow = Color(0xFF56B4FF),
        secondaryAccent = Color(0xFF6500FF),
        deepAccent = Color(0xFF3E00C7),
        violetAccent = Color(0xFF8B35FF),
        cyberGlow = Color(0xFF168CFF),
        borderSubtle = Color(0xFF39237A),
        borderHighlight = Color(0xFF168CFF),
        glassSurfaceTint = Color(0xFF100824),
        glassFrostOverlay = Color(0xFF21124B),
        textSecondary = Color(0xFFC9D4ED),
        textMuted = Color(0xFF8C97BB),
        onPrimaryAccent = Color(0xFF03050C),
        isLight = false
    )
    AppColorTheme.LIGHT_DAY -> PompPalette(
        bgDark = Color(0xFFEAF0FA),
        bgDarkSurface = Color(0xFFF3F6FC),
        bgCard = Color(0xFFFFFFFF),
        bgCardElevated = Color(0xFFE2E8F4),
        primaryAccent = Color(0xFF1D4ED8),
        primaryGlow = Color(0xFF2563EB),
        secondaryAccent = Color(0xFF7C3AED),
        deepAccent = Color(0xFF4338CA),
        violetAccent = Color(0xFF6D28D9),
        cyberGlow = Color(0xFF0284C7),
        borderSubtle = Color(0xFFCBD5E1),
        borderHighlight = Color(0xFF3B82F6),
        glassSurfaceTint = Color(0xFFFFFFFF),
        glassFrostOverlay = Color(0xFFD6E3FA),
        textPrimary = Color(0xFF090D16),
        textSecondary = Color(0xFF334155),
        textMuted = Color(0xFF475569),
        accentSuccess = Color(0xFF059669),
        accentError = Color(0xFFDC2626),
        accentWarning = Color(0xFFD97706),
        onPrimaryAccent = Color(0xFFFFFFFF),
        isLight = true
    )
    AppColorTheme.WHITE_BLACK -> PompPalette(
        bgDark = Color(0xFFECEEF2),
        bgDarkSurface = Color(0xFFF6F7F9),
        bgCard = Color(0xFFFFFFFF),
        bgCardElevated = Color(0xFFE4E4E7),
        primaryAccent = Color(0xFF09090D),
        primaryGlow = Color(0xFF27272A),
        secondaryAccent = Color(0xFF3F3F46),
        deepAccent = Color(0xFF18181B),
        violetAccent = Color(0xFF52525B),
        cyberGlow = Color(0xFF111827),
        borderSubtle = Color(0xFFD4D4D8),
        borderHighlight = Color(0xFF18181B),
        glassSurfaceTint = Color(0xFFFFFFFF),
        glassFrostOverlay = Color(0xFFE4E4E7),
        textPrimary = Color(0xFF050508),
        textSecondary = Color(0xFF27272A),
        textMuted = Color(0xFF52525B),
        accentSuccess = Color(0xFF15803D),
        accentError = Color(0xFFB91C1C),
        accentWarning = Color(0xFFB45309),
        onPrimaryAccent = Color(0xFFFFFFFF),
        isLight = true
    )
    AppColorTheme.BLUE_BLACK -> PompPalette(
        bgDark = Color(0xFF010205),
        bgDarkSurface = Color(0xFF040914),
        bgCard = Color(0xFF081020),
        bgCardElevated = Color(0xFF0E1B33),
        primaryAccent = Color(0xFF00B4FF),
        primaryGlow = Color(0xFF38BDF8),
        secondaryAccent = Color(0xFF2563EB),
        deepAccent = Color(0xFF1D4ED8),
        violetAccent = Color(0xFF3B82F6),
        cyberGlow = Color(0xFF00E5FF),
        borderSubtle = Color(0xFF162A4C),
        borderHighlight = Color(0xFF2563EB),
        glassSurfaceTint = Color(0xFF0A162B),
        glassFrostOverlay = Color(0xFF16325C),
        onPrimaryAccent = Color(0xFF020612),
        isLight = false
    )
    AppColorTheme.EMERALD_BLACK -> PompPalette(
        bgDark = Color(0xFF010503),
        bgDarkSurface = Color(0xFF04100A),
        bgCard = Color(0xFF071A11),
        bgCardElevated = Color(0xFF0C291B),
        primaryAccent = Color(0xFF00E676),
        primaryGlow = Color(0xFF34D399),
        secondaryAccent = Color(0xFF14B8A6),
        deepAccent = Color(0xFF059669),
        violetAccent = Color(0xFF10B981),
        cyberGlow = Color(0xFF2DD4BF),
        borderSubtle = Color(0xFF123626),
        borderHighlight = Color(0xFF10B981),
        glassSurfaceTint = Color(0xFF092116),
        glassFrostOverlay = Color(0xFF12402C),
        onPrimaryAccent = Color(0xFF010503),
        isLight = false
    )
    AppColorTheme.CRIMSON_GOLD -> PompPalette(
        bgDark = Color(0xFF050204),
        bgDarkSurface = Color(0xFF11050A),
        bgCard = Color(0xFF1A0910),
        bgCardElevated = Color(0xFF290E18),
        primaryAccent = Color(0xFFFBBF24),
        primaryGlow = Color(0xFFFDE047),
        secondaryAccent = Color(0xFFF43F5E),
        deepAccent = Color(0xFFBE123C),
        violetAccent = Color(0xFFE11D48),
        cyberGlow = Color(0xFFF59E0B),
        borderSubtle = Color(0xFF3E1624),
        borderHighlight = Color(0xFFE11D48),
        glassSurfaceTint = Color(0xFF210C15),
        glassFrostOverlay = Color(0xFF431628),
        onPrimaryAccent = Color(0xFF050204),
        isLight = false
    )
    AppColorTheme.ICE_MATTE -> PompPalette(
        bgDark = Color(0xFF04060A),
        bgDarkSurface = Color(0xFF0A0F18),
        bgCard = Color(0xFF111826),
        bgCardElevated = Color(0xFF1B2436),
        primaryAccent = Color(0xFF7DD3FC),
        primaryGlow = Color(0xFFBAE6FD),
        secondaryAccent = Color(0xFF93C5FD),
        deepAccent = Color(0xFF3B82F6),
        violetAccent = Color(0xFF60A5FA),
        cyberGlow = Color(0xFFE0F2FE),
        borderSubtle = Color(0xFF26334A),
        borderHighlight = Color(0xFF60A5FA),
        glassSurfaceTint = Color(0xFF151F30),
        glassFrostOverlay = Color(0xFF283A56),
        onPrimaryAccent = Color(0xFF04060A),
        isLight = false
    )
    else -> buildPaletteFromSpec(
        ExtendedThemeSpec(
            primary = theme.previewPrimary,
            secondary = theme.previewSecondary,
            tertiary = theme.previewTertiary,
            bgTint = theme.previewSurface,
            isLight = theme.isLightTheme
        )
    )
}

val LocalPompPalette = staticCompositionLocalOf { paletteForTheme(AppColorTheme.POMP_DEFAULT) }
val LocalAppColorTheme = staticCompositionLocalOf { AppColorTheme.POMP_DEFAULT }

object PompColors {
    val current: PompPalette
        @Composable get() = LocalPompPalette.current
}
