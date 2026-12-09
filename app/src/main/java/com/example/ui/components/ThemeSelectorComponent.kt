package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Contrast
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.i18n.AppLanguage
import com.example.ui.i18n.LocalAppLanguage
import com.example.ui.theme.AppColorTheme
import com.example.ui.theme.PompColors
import com.example.ui.theme.ThemeCategory

/**
 * Interactive Frosted-Glass Theme Selector supporting 112 real themes:
 * - Solid monochrome & single-color dark/light palettes
 * - Multi-color combined gradient, neon cyber, and luxury metallic themes
 * - Instant search + category tabs + bounded LazyVerticalGrid safe inside Scrollable screens
 */
@Composable
fun ThemeSelectorComponent(
    currentTheme: AppColorTheme,
    onSelectTheme: (AppColorTheme) -> Unit,
    modifier: Modifier = Modifier,
    compact: Boolean = false,
    onOpenFullGallery: (() -> Unit)? = null
) {
    val palette = PompColors.current
    val isEn = LocalAppLanguage.current == AppLanguage.EN

    var selectedCategory by remember { mutableStateOf(ThemeCategory.ALL) }
    var searchQuery by remember { mutableStateOf("") }

    val filteredThemes = remember(selectedCategory, searchQuery) {
        val q = searchQuery.trim().lowercase()
        AppColorTheme.entries.filter { theme ->
            val catOk = selectedCategory == ThemeCategory.ALL || theme.category == selectedCategory
            val qOk = q.isEmpty() ||
                theme.titleFa.lowercase().contains(q) ||
                theme.titleEn.lowercase().contains(q) ||
                theme.id.lowercase().contains(q)
            catOk && qOk
        }
    }

    val quickFeatured = remember {
        listOf(
            AppColorTheme.POMP_DEFAULT,
            AppColorTheme.PINK_BLACK_LUXE,
            AppColorTheme.PINK_BARBIE_NEON,
            AppColorTheme.PINK_PASTEL_MILK,
            AppColorTheme.SOLID_CRIMSON,
            AppColorTheme.COMBO_SUNSET_GLOW,
            AppColorTheme.COMBO_AURORA_BOREALIS,
            AppColorTheme.LUXURY_ROSE_GOLD,
            AppColorTheme.NEON_CYBERPUNK_YELLOW,
            AppColorTheme.LIGHT_PURE_BLUE
        )
    }

    GlassCard(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        borderColor = palette.primaryAccent,
        frostAlpha = 0.70f
    ) {
        Column(modifier = Modifier.fillMaxWidth().padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.Palette,
                        contentDescription = null,
                        tint = palette.primaryAccent,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = if (isEn) {
                            "${AppColorTheme.entries.size} Themes • Pink, Solid & Mix"
                        } else {
                            "${AppColorTheme.entries.size} تم رنگی (صورتی، ساده و ترکیبی)"
                        },
                        color = palette.textPrimary,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Black
                    )
                }
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(palette.primaryAccent.copy(alpha = 0.14f))
                        .border(1.dp, palette.primaryAccent.copy(alpha = 0.45f), RoundedCornerShape(8.dp))
                        .padding(horizontal = 8.dp, vertical = 3.dp)
                ) {
                    Text(
                        text = if (currentTheme.isLightTheme) {
                            if (isEn) "LIGHT" else "روز روشن"
                        } else {
                            if (isEn) "DARK OLED" else "تیره OLED"
                        },
                        color = palette.primaryAccent,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Black
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Primary 3-way instant toggle: Neon Dark <-> Light/Day <-> White & Black
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(palette.bgCardElevated.copy(alpha = if (palette.isLight) 0.72f else 0.55f))
                    .border(1.dp, palette.borderSubtle, RoundedCornerShape(14.dp))
                    .padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                ModeSegmentButton(
                    title = if (isEn) "Neon Dark" else "مشکی نئونی",
                    icon = Icons.Default.DarkMode,
                    selected = currentTheme == AppColorTheme.POMP_DEFAULT,
                    onClick = { onSelectTheme(AppColorTheme.POMP_DEFAULT) },
                    modifier = Modifier.weight(1f).testTag("theme_mode_neon_dark")
                )
                ModeSegmentButton(
                    title = if (isEn) "Light / Day" else "روز (آفتاب)",
                    icon = Icons.Default.LightMode,
                    selected = currentTheme == AppColorTheme.LIGHT_DAY,
                    onClick = { onSelectTheme(AppColorTheme.LIGHT_DAY) },
                    modifier = Modifier.weight(1f).testTag("theme_mode_light_day")
                )
                ModeSegmentButton(
                    title = if (isEn) "White & Black" else "سفید و مشکی",
                    icon = Icons.Default.Contrast,
                    selected = currentTheme == AppColorTheme.WHITE_BLACK,
                    onClick = { onSelectTheme(AppColorTheme.WHITE_BLACK) },
                    modifier = Modifier.weight(1f).testTag("theme_mode_white_black")
                )
            }

            if (compact) {
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    quickFeatured.forEach { theme ->
                        val selected = theme == currentTheme
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(
                                    if (theme.isCombined) {
                                        Brush.linearGradient(
                                            listOf(theme.previewPrimary, theme.previewSecondary, theme.previewTertiary)
                                        )
                                    } else {
                                        Brush.linearGradient(listOf(theme.previewPrimary, theme.previewPrimary))
                                    }
                                )
                                .border(
                                    width = if (selected) 2.5.dp else 1.2.dp,
                                    color = if (selected) palette.textPrimary else theme.previewSurface,
                                    shape = CircleShape
                                )
                                .clickable { onSelectTheme(theme) }
                                .testTag("quick_swatch_${theme.id}"),
                            contentAlignment = Alignment.Center
                        ) {
                            if (selected) {
                                Icon(
                                    imageVector = Icons.Default.Check,
                                    contentDescription = theme.titleEn,
                                    tint = if (theme.previewPrimary.luminance() > 0.45f) Color.Black else Color.White,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                }

                if (onOpenFullGallery != null) {
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 48.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(
                                Brush.horizontalGradient(
                                    listOf(
                                        palette.primaryAccent.copy(alpha = 0.18f),
                                        palette.secondaryAccent.copy(alpha = 0.16f)
                                    )
                                )
                            )
                            .border(
                                1.dp,
                                palette.primaryAccent.copy(alpha = 0.55f),
                                RoundedCornerShape(14.dp)
                            )
                            .clickable(onClick = onOpenFullGallery)
                            .padding(horizontal = 12.dp, vertical = 10.dp)
                            .testTag("open_all_themes_button"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Palette,
                                contentDescription = null,
                                tint = palette.primaryAccent,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Column {
                                Text(
                                    text = if (isEn) {
                                        "Browse All ${AppColorTheme.entries.size} Color Themes"
                                    } else {
                                        "انتخاب از بین ${AppColorTheme.entries.size} تم رنگی ساده و ترکیبی"
                                    },
                                    color = palette.textPrimary,
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.Black,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = if (isEn) {
                                        "Active: ${currentTheme.titleEn}"
                                    } else {
                                        "فعلی: ${currentTheme.titleFa}"
                                    },
                                    color = palette.primaryAccent,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                            contentDescription = null,
                            tint = palette.textPrimary
                        )
                    }
                }
            } else {
                Spacer(modifier = Modifier.height(10.dp))

                // Active theme status summary bar
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(palette.bgCardElevated.copy(alpha = 0.55f))
                        .border(1.dp, palette.borderSubtle, RoundedCornerShape(12.dp))
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(26.dp)
                                .clip(CircleShape)
                                .background(
                                    if (currentTheme.isCombined) {
                                        Brush.linearGradient(
                                            listOf(
                                                currentTheme.previewPrimary,
                                                currentTheme.previewSecondary,
                                                currentTheme.previewTertiary
                                            )
                                        )
                                    } else {
                                        Brush.linearGradient(
                                            listOf(currentTheme.previewPrimary, currentTheme.previewPrimary)
                                        )
                                    }
                                )
                                .border(1.5.dp, palette.textPrimary.copy(alpha = 0.7f), CircleShape)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Column {
                            Text(
                                text = if (isEn) currentTheme.titleEn else currentTheme.titleFa,
                                color = palette.textPrimary,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = if (currentTheme.isCombined) {
                                    if (isEn) "Combined Multi-Color Theme" else "تم ترکیبی چندرنگ ویژه"
                                } else {
                                    if (isEn) "Solid Single-Color Theme" else "تم ساده تک‌رنگ یکدست"
                                },
                                color = palette.secondaryAccent,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                    Text(
                        text = "${filteredThemes.size}/${AppColorTheme.entries.size}",
                        color = palette.primaryAccent,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Black
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))

                // Search input
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = {
                        Text(
                            text = if (isEn) "Search color (red, gold, neon...)" else "جستجوی تم (قرمز، طلایی، نئون، پاستلی...)",
                            fontSize = 11.5.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Default.Search,
                            contentDescription = null,
                            tint = palette.primaryAccent,
                            modifier = Modifier.size(18.dp)
                        )
                    },
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(onClick = { searchQuery = "" }) {
                                Icon(
                                    imageVector = Icons.Default.Clear,
                                    contentDescription = if (isEn) "Clear" else "پاک کردن",
                                    tint = palette.textMuted,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = palette.primaryAccent,
                        unfocusedBorderColor = palette.borderSubtle,
                        focusedTextColor = palette.textPrimary,
                        unfocusedTextColor = palette.textPrimary,
                        focusedContainerColor = palette.bgCard.copy(alpha = 0.65f),
                        unfocusedContainerColor = palette.bgCard.copy(alpha = 0.45f)
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("theme_search_input")
                )

                Spacer(modifier = Modifier.height(10.dp))

                // Category filter chips
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    ThemeCategory.entries.forEach { category ->
                        val active = category == selectedCategory
                        val catCount = remember(category) {
                            if (category == ThemeCategory.ALL) AppColorTheme.entries.size
                            else AppColorTheme.entries.count { it.category == category }
                        }
                        val label = if (isEn) {
                            if (category == ThemeCategory.ALL) "All ($catCount)" else "${category.titleEn} ($catCount)"
                        } else {
                            if (category == ThemeCategory.ALL) "همه ($catCount)" else "${category.titleFa} ($catCount)"
                        }
                        Box(
                            modifier = Modifier
                                .defaultMinSize(minHeight = 36.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(
                                    if (active) palette.primaryAccent else palette.bgCardElevated.copy(alpha = 0.65f)
                                )
                                .border(
                                    1.dp,
                                    if (active) palette.primaryAccent else palette.borderSubtle,
                                    RoundedCornerShape(10.dp)
                                )
                                .clickable { selectedCategory = category }
                                .padding(horizontal = 10.dp, vertical = 7.dp)
                                .testTag("theme_category_${category.id}"),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = label,
                                color = if (active) palette.onPrimaryAccent else palette.textSecondary,
                                fontSize = 11.sp,
                                fontWeight = if (active) FontWeight.Black else FontWeight.SemiBold,
                                maxLines = 1
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                if (filteredThemes.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(140.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = if (isEn) "No matching theme found." else "تمی با این نام پیدا نشد.",
                            color = palette.textMuted,
                            fontSize = 12.sp
                        )
                    }
                } else {
                    // Bounded height LazyVerticalGrid works safely inside Settings verticalScroll & Dialogs
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(3),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(320.dp)
                            .testTag("theme_gallery_grid"),
                        contentPadding = PaddingValues(vertical = 2.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(filteredThemes, key = { it.id }) { theme ->
                            ThemeSwatchCard(
                                theme = theme,
                                isSelected = theme == currentTheme,
                                isEn = isEn,
                                onClick = { onSelectTheme(theme) }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ThemeSwatchCard(
    theme: AppColorTheme,
    isSelected: Boolean,
    isEn: Boolean,
    onClick: () -> Unit
) {
    val palette = PompColors.current
    val swatchBrush = if (theme.isCombined) {
        Brush.linearGradient(
            listOf(theme.previewPrimary, theme.previewSecondary, theme.previewTertiary)
        )
    } else {
        Brush.linearGradient(listOf(theme.previewPrimary, theme.previewPrimary))
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 92.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(
                if (isSelected) {
                    palette.primaryAccent.copy(alpha = 0.16f)
                } else {
                    palette.bgCard.copy(alpha = if (palette.isLight) 0.85f else 0.65f)
                }
            )
            .border(
                width = if (isSelected) 1.8.dp else 1.dp,
                color = if (isSelected) palette.primaryAccent else palette.borderSubtle,
                shape = RoundedCornerShape(14.dp)
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 6.dp, vertical = 8.dp)
            .testTag("theme_chip_${theme.id}"),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Box(
            modifier = Modifier.fillMaxWidth(),
            contentAlignment = Alignment.Center
        ) {
            // Miniature surface backdrop pill + primary swatch circle
            Box(
                modifier = Modifier
                    .width(54.dp)
                    .height(34.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(theme.previewSurface)
                    .border(1.dp, palette.borderSubtle.copy(alpha = 0.8f), RoundedCornerShape(10.dp)),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(22.dp)
                        .clip(CircleShape)
                        .background(swatchBrush)
                        .border(
                            1.2.dp,
                            if (theme.isLightTheme) Color.White else Color.White.copy(alpha = 0.7f),
                            CircleShape
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    if (isSelected) {
                        Icon(
                            imageVector = Icons.Default.Check,
                            contentDescription = theme.titleEn,
                            tint = if (theme.previewPrimary.luminance() > 0.48f) Color.Black else Color.White,
                            modifier = Modifier.size(13.dp)
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(5.dp))

        Text(
            text = if (isEn) theme.titleEn else theme.titleFa,
            color = if (isSelected) palette.textPrimary else palette.textSecondary,
            fontSize = 9.5.sp,
            lineHeight = 12.sp,
            fontWeight = if (isSelected) FontWeight.Black else FontWeight.Medium,
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )

        Spacer(modifier = Modifier.height(2.dp))

        Text(
            text = when {
                theme.isCombined && theme.isLightTheme -> if (isEn) "Mix☀" else "ترکیبی☀"
                theme.isCombined -> if (isEn) "Mix" else "ترکیبی"
                theme.isLightTheme -> if (isEn) "Solid☀" else "ساده☀"
                else -> if (isEn) "Solid" else "ساده"
            },
            color = if (isSelected) palette.primaryAccent else palette.textMuted,
            fontSize = 8.5.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1
        )
    }
}

@Composable
private fun ModeSegmentButton(
    title: String,
    icon: ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = PompColors.current
    val bgColor by animateColorAsState(
        targetValue = if (selected) palette.primaryAccent else Color.Transparent,
        animationSpec = tween(220),
        label = "seg_bg"
    )
    val contentColor by animateColorAsState(
        targetValue = if (selected) palette.onPrimaryAccent else palette.textSecondary,
        animationSpec = tween(220),
        label = "seg_fg"
    )

    Row(
        modifier = modifier
            .defaultMinSize(minHeight = 48.dp)
            .clip(RoundedCornerShape(11.dp))
            .background(bgColor)
            .clickable(onClick = onClick)
            .padding(horizontal = 6.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = title,
            tint = contentColor,
            modifier = Modifier.size(15.dp)
        )
        Spacer(modifier = Modifier.width(4.dp))
        Text(
            text = title,
            color = contentColor,
            fontSize = 10.5.sp,
            fontWeight = if (selected) FontWeight.Black else FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
