package com.hongguo.android

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.selection.selectable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.graphics.drawable.toDrawable

/** User-selectable interface styles. The key is what is persisted, so never rename an existing key. */
enum class AppThemeStyle(val key: String, val label: String, val summary: String) {
    WARM("warm", "暖白精修", "温暖留白的经典布局：推荐位、继续观看横滑和三列封面，适合日常找剧。"),
    IMMERSIVE("immersive", "沉浸暗场", "竖屏沉浸布局：首页上下滑动刷剧，剧场看榜单，追剧页接着看。"),
    CARDS("cards", "内容卡片", "卡片式布局：频道切换、热度榜和双列瀑布流，信息更紧凑。"),
    PLAYBILL("playbill", "红果场刊", "纸面场刊布局：报头、今晚首演和编号剧目目录，像一份每晚更新的场刊。"),
    GAZETTE("gazette", "红果小报", "新闻纸版面：双栏头条、新剧速递和黑底剧目榜，像一份每天出版的剧报。"),
    RAIL("rail", "集刻度", "按集组织的版面：一条刻度尺读完 80 集的进度，追更页一眼看出还剩多少。"),
    INK("ink", "墨青", "集刻度同款版面换上冷静的墨青色调，少了红的张力，多一分沉稳。");

    companion object {
        fun fromKey(key: String?): AppThemeStyle = entries.firstOrNull { it.key == key } ?: IMMERSIVE
    }
}

/** Whether the interface is light or dark, independent of the layout. */
enum class ThemeMode(val key: String, val label: String) {
    SYSTEM("system", "跟随系统"), LIGHT("light", "浅色"), DARK("dark", "深色");

    companion object {
        /** The old switch meant following the system. Null means nothing was chosen yet. */
        fun stored(savedKey: String?, legacyFollowsSystem: Boolean): ThemeMode? =
            entries.firstOrNull { it.key == savedKey } ?: if (legacyFollowsSystem) SYSTEM else null
    }
}

/** The mode in effect: without an explicit choice, follow the system light/dark setting. */
internal fun ThemeMode?.orDefaultFor(style: AppThemeStyle): ThemeMode = this ?: ThemeMode.SYSTEM

internal fun resolveDark(mode: ThemeMode?, style: AppThemeStyle, systemDark: Boolean): Boolean = when (mode.orDefaultFor(style)) {
    ThemeMode.SYSTEM -> systemDark
    ThemeMode.LIGHT -> false
    ThemeMode.DARK -> true
}

/** Preference keys in the "hongguo_local" store. Never rename: they are persisted on users' devices. */
internal object ThemePreferences {
    const val FILE = "hongguo_local"
    const val STYLE = "theme_style"
    /** The 0.7.13 switch 深色模式时自动切换; read only to carry its choice over to [MODE]. */
    const val DARK_FOLLOWS_SYSTEM = "theme_dark_follows_system"
    /** 跟随系统, 浅色 or 深色; absent until the user picks one, so each layout keeps its natural look. */
    const val MODE = "theme_mode"
    /** Set once the user has answered the first-launch theme picker (0.7.3+). */
    const val ONBOARDING_DONE = "theme_onboarding_done"
    /** Which picker the user answered. 0.7.4 gave each theme its own layout, so 0.7.3 answers are asked again once. */
    const val ONBOARDING_VERSION = "theme_onboarding_version"
    const val CURRENT_ONBOARDING_VERSION = 2
    /** 底栏样式; absent until the user picks one, so the device default can still apply. */
    const val NAV_BAR_STYLE = "nav_bar_style"
}

/** Bottom bar look, chosen in 我的 › 设置. */
enum class NavBarStyle(val key: String, val label: String) {
    CLASSIC("classic", "经典"),
    GLASS("glass", "液态玻璃");

    companion object {
        /** A saved choice wins; otherwise HyperOS (澎湃OS) starts with the glass capsule and other phones with the classic bar. */
        fun resolve(savedKey: String?, hyperOs: Boolean): NavBarStyle =
            entries.firstOrNull { it.key == savedKey } ?: if (hyperOs) GLASS else CLASSIC
    }
}

/** Every color the screens read. Screens use the named accessors below instead of literal colors. */
@Immutable
internal data class HongguoPalette(
    val isDark: Boolean,
    val accent: Color,
    val onAccent: Color,
    val accentText: Color,
    val accentBorder: Color,
    val softAccent: Color,
    val ink: Color,
    val muted: Color,
    val canvas: Color,
    val cream: Color,
    val line: Color,
    val card: Color,
    val navMuted: Color,
    val navDivider: Color,
    val noticeBackground: Color,
    val noticeText: Color,
    val accountCardStart: Color,
    val accountCardEnd: Color,
    val accountCardBorder: Color,
    val accountCardGlow: Color,
    val accountHeroStart: Color,
    val accountHeroEnd: Color,
    val accountHeroGlow: Color,
    val statusOk: Color,
    val statusOkSoft: Color,
    val statusWarn: Color,
    val statusWarnSoft: Color,
    val statusBlue: Color,
    val statusBlueSoft: Color,
)

internal val WarmPalette = HongguoPalette(
    isDark = false,
    accent = Color(0xFFC94426), onAccent = Color.White,
    accentText = Color(0xFFB84428), accentBorder = Color(0xFFE6B6A5), softAccent = Color(0xFFFFEADF),
    ink = Color(0xFF292421), muted = Color(0xFF6B625C),
    canvas = Color(0xFFFCF8F4), cream = Color(0xFFF5EDE5), line = Color(0xFFE5DCD5), card = Color.White,
    navMuted = Color(0xFF6B625C), navDivider = Color(0xFFEAE3DD),
    noticeBackground = Color(0xFFFFEFE7), noticeText = Color(0xFF96492F),
    accountCardStart = Color(0xFFFFFFFF), accountCardEnd = Color(0xFFFAF2EA),
    accountCardBorder = Color(0xFFE9DDD3), accountCardGlow = Color(0x17C94426),
    accountHeroStart = Color(0xFFB9371E), accountHeroEnd = Color(0xFF8D2616), accountHeroGlow = Color(0x47FFD6B2),
    statusOk = Color(0xFF1E8E5A), statusOkSoft = Color(0xFFE6F6EE),
    statusWarn = Color(0xFFC77700), statusWarnSoft = Color(0xFFFFF4E0),
    statusBlue = Color(0xFF2F6FD6), statusBlueSoft = Color(0xFFEAF1FD),
)

internal val WarmDarkPalette = HongguoPalette(
    isDark = true,
    accent = Color(0xFFC94426), onAccent = Color.White,
    accentText = Color(0xFFFF9B7A), accentBorder = Color(0xFF7A4030), softAccent = Color(0xFF3A241C),
    ink = Color(0xFFF5EEE8), muted = Color(0xFFB8ACA3),
    canvas = Color(0xFF1A1512), cream = Color(0xFF2C2520), line = Color(0xFF3A322C), card = Color(0xFF241E1A),
    navMuted = Color(0xFF9C9087), navDivider = Color(0xFF2C2520),
    noticeBackground = Color(0xFF33221B), noticeText = Color(0xFFFFB8A0),
    accountCardStart = Color(0xFF2B231E), accountCardEnd = Color(0xFF221C18),
    accountCardBorder = Color(0xFF3F342D), accountCardGlow = Color(0x1CFF9B7A),
    accountHeroStart = Color(0xFF5B2317), accountHeroEnd = Color(0xFF331712), accountHeroGlow = Color(0x3DFF9B7A),
    statusOk = Color(0xFF4FD18B), statusOkSoft = Color(0xFF1B3326),
    statusWarn = Color(0xFFF6B94E), statusWarnSoft = Color(0xFF362A16),
    statusBlue = Color(0xFF74A8FF), statusBlueSoft = Color(0xFF1C293D),
)

internal val ImmersiveLightPalette = HongguoPalette(
    isDark = false,
    accent = Color(0xFFD63A24), onAccent = Color.White,
    accentText = Color(0xFFB8301C), accentBorder = Color(0xFFF0B5A8), softAccent = Color(0xFFFDE9E4),
    ink = Color(0xFF17171B), muted = Color(0xFF62626C),
    canvas = Color(0xFFF6F6F8), cream = Color(0xFFE9E9ED), line = Color(0xFFDFDFE5), card = Color.White,
    navMuted = Color(0xFF6E6E78), navDivider = Color(0xFFE4E4E9),
    noticeBackground = Color(0xFFFDEDE9), noticeText = Color(0xFF9A2E1E),
    accountCardStart = Color(0xFFFFFFFF), accountCardEnd = Color(0xFFF4F4F8),
    accountCardBorder = Color(0xFFE2E2E9), accountCardGlow = Color(0x14D63A24),
    accountHeroStart = Color(0xFFB82F1B), accountHeroEnd = Color(0xFF7A1D12), accountHeroGlow = Color(0x42FFCDB4),
    statusOk = Color(0xFF1E8E5A), statusOkSoft = Color(0xFFE6F6EE),
    statusWarn = Color(0xFFC77700), statusWarnSoft = Color(0xFFFFF4E0),
    statusBlue = Color(0xFF2F6FD6), statusBlueSoft = Color(0xFFEAF1FD),
)

internal val CardsDarkPalette = HongguoPalette(
    isDark = true,
    accent = Color(0xFFD42E24), onAccent = Color.White,
    accentText = Color(0xFFFF8A80), accentBorder = Color(0xFF7A2E28), softAccent = Color(0xFF3A1C1A),
    ink = Color(0xFFF2F3F5), muted = Color(0xFFA5A9B1),
    canvas = Color(0xFF0F1012), cream = Color(0xFF23252A), line = Color(0xFF2C2F35), card = Color(0xFF1A1B1F),
    navMuted = Color(0xFF8F939B), navDivider = Color(0xFF23252A),
    noticeBackground = Color(0xFF2C1A18), noticeText = Color(0xFFFFB4AB),
    accountCardStart = Color(0xFF212329), accountCardEnd = Color(0xFF18191E),
    accountCardBorder = Color(0xFF30333B), accountCardGlow = Color(0x21D42E24),
    accountHeroStart = Color(0xFF541A18), accountHeroEnd = Color(0xFF211214), accountHeroGlow = Color(0x3DFF8A80),
    statusOk = Color(0xFF4FD18B), statusOkSoft = Color(0xFF183124),
    statusWarn = Color(0xFFF6B94E), statusWarnSoft = Color(0xFF332714),
    statusBlue = Color(0xFF76A9FF), statusBlueSoft = Color(0xFF1B273B),
)

internal val ImmersivePalette = HongguoPalette(
    isDark = true,
    accent = Color(0xFFD63A24), onAccent = Color.White,
    accentText = Color(0xFFFF8B74), accentBorder = Color(0xFF7A3426), softAccent = Color(0xFF3A1E19),
    ink = Color(0xFFF5F5F7), muted = Color(0xFFA3A3AD),
    canvas = Color(0xFF0E0E11), cream = Color(0xFF26262D), line = Color(0xFF2E2E35), card = Color(0xFF1A1A1F),
    navMuted = Color(0xFF8E8E98), navDivider = Color(0xFF26262D),
    noticeBackground = Color(0xFF2A1A16), noticeText = Color(0xFFFFB4A2),
    accountCardStart = Color(0xFF212128), accountCardEnd = Color(0xFF17171C),
    accountCardBorder = Color(0xFF31313A), accountCardGlow = Color(0x24D63A24),
    accountHeroStart = Color(0xFF541D15), accountHeroEnd = Color(0xFF221213), accountHeroGlow = Color(0x3DFF8B74),
    statusOk = Color(0xFF4FD18B), statusOkSoft = Color(0xFF173024),
    statusWarn = Color(0xFFF6B94E), statusWarnSoft = Color(0xFF332714),
    statusBlue = Color(0xFF76A9FF), statusBlueSoft = Color(0xFF1A263C),
)

internal val CardsPalette = HongguoPalette(
    isDark = false,
    accent = Color(0xFFD42E24), onAccent = Color.White,
    accentText = Color(0xFFB8261D), accentBorder = Color(0xFFF0B3AE), softAccent = Color(0xFFFDE8E6),
    ink = Color(0xFF17181B), muted = Color(0xFF5F646C),
    canvas = Color(0xFFF3F4F6), cream = Color(0xFFE9EBEE), line = Color(0xFFE1E4E8), card = Color.White,
    navMuted = Color(0xFF666B73), navDivider = Color(0xFFE6E8EB),
    noticeBackground = Color(0xFFFDEDEB), noticeText = Color(0xFF9A2A21),
    accountCardStart = Color(0xFFFFFFFF), accountCardEnd = Color(0xFFF5F6F8),
    accountCardBorder = Color(0xFFE0E3E8), accountCardGlow = Color(0x12D42E24),
    accountHeroStart = Color(0xFFB6261D), accountHeroEnd = Color(0xFF7E1A15), accountHeroGlow = Color(0x42FFC8C0),
    statusOk = Color(0xFF1E8E5A), statusOkSoft = Color(0xFFE6F6EE),
    statusWarn = Color(0xFFC77700), statusWarnSoft = Color(0xFFFFF4E0),
    statusBlue = Color(0xFF2F6FD6), statusBlueSoft = Color(0xFFEAF1FD),
)

/** 红果场刊: paper ground, ink type and a vermilion seal accent. */
internal val PlaybillPalette = HongguoPalette(
    accountHeroStart = Color(0xFFB9371E), accountHeroEnd = Color(0xFF8D2616), accountHeroGlow = Color(0x47FFD6B2),
    isDark = false,
    accent = Color(0xFFC94426), onAccent = Color.White,
    accentText = Color(0xFFA93A20), accentBorder = Color(0xFFE6B6A5), softAccent = Color(0xFFF7E8DC),
    ink = Color(0xFF2B2622), muted = Color(0xFF6E6355),
    canvas = Color(0xFFFBF7EF), cream = Color(0xFFF1E9DA), line = Color(0xFFE2D8C8), card = Color(0xFFFFFDF8),
    navMuted = Color(0xFF7A705F), navDivider = Color(0xFFE7DFD0),
    noticeBackground = Color(0xFFF7EEE2), noticeText = Color(0xFF8A4A2E),
    accountCardStart = Color(0xFFFFFDF8), accountCardEnd = Color(0xFFFBF7EF),
    accountCardBorder = Color(0xFFE2D8C8), accountCardGlow = Color(0x17C94426),
    statusOk = Color(0xFF1E8E5A), statusOkSoft = Color(0xFFE6F6EE),
    statusWarn = Color(0xFFC77700), statusWarnSoft = Color(0xFFFFF4E0),
    statusBlue = Color(0xFF2F6FD6), statusBlueSoft = Color(0xFFEAF1FD),
)

internal val PlaybillDarkPalette = HongguoPalette(
    accountHeroStart = Color(0xFF5B2317), accountHeroEnd = Color(0xFF331712), accountHeroGlow = Color(0x3DFF9B7A),
    isDark = true,
    accent = Color(0xFFC94426), onAccent = Color.White,
    accentText = Color(0xFFFF9B76), accentBorder = Color(0xFF6E4433), softAccent = Color(0xFF33241B),
    ink = Color(0xFFF2EAE0), muted = Color(0xFFB0A394),
    canvas = Color(0xFF171310), cream = Color(0xFF262019), line = Color(0xFF332B23), card = Color(0xFF1F1A15),
    navMuted = Color(0xFF96897A), navDivider = Color(0xFF262019),
    noticeBackground = Color(0xFF2C211A), noticeText = Color(0xFFF0B49A),
    accountCardStart = Color(0xFF1F1A15), accountCardEnd = Color(0xFF171310),
    accountCardBorder = Color(0xFF332B23), accountCardGlow = Color(0x1CFF9B76),
    statusOk = Color(0xFF4FD18B), statusOkSoft = Color(0xFF1B3326),
    statusWarn = Color(0xFFF6B94E), statusWarnSoft = Color(0xFF362A16),
    statusBlue = Color(0xFF74A8FF), statusBlueSoft = Color(0xFF1C293D),
)

/** 红果小报: newsprint ground, ink columns and a vermilion kicker. */
internal val GazettePalette = HongguoPalette(
    accountHeroStart = Color(0xFFA9301F), accountHeroEnd = Color(0xFF7E1D14), accountHeroGlow = Color(0x47FFD0C4),
    isDark = false,
    accent = Color(0xFFC0392B), onAccent = Color.White,
    accentText = Color(0xFFA93A20), accentBorder = Color(0xFFE0B9AC), softAccent = Color(0xFFF7EDE0),
    ink = Color(0xFF1E1B17), muted = Color(0xFF6E6355),
    canvas = Color(0xFFF6F1E7), cream = Color(0xFFEFE8D8), line = Color(0xFFE2D8C8), card = Color(0xFFFFFDF6),
    navMuted = Color(0xFF6E6355), navDivider = Color(0xFFE7DFD2),
    noticeBackground = Color(0xFFF7EEE2), noticeText = Color(0xFF8A4A2E),
    accountCardStart = Color(0xFFFFFDF6), accountCardEnd = Color(0xFFF6F1E7),
    accountCardBorder = Color(0xFFE2D8C8), accountCardGlow = Color(0x17C0392B),
    statusOk = Color(0xFF1E8E5A), statusOkSoft = Color(0xFFE6F6EE),
    statusWarn = Color(0xFFC77700), statusWarnSoft = Color(0xFFFFF4E0),
    statusBlue = Color(0xFF2F6FD6), statusBlueSoft = Color(0xFFEAF1FD),
)

internal val GazetteDarkPalette = HongguoPalette(
    accountHeroStart = Color(0xFF4E1D18), accountHeroEnd = Color(0xFF241211), accountHeroGlow = Color(0x3DF08A7A),
    isDark = true,
    accent = Color(0xFFC0392B), onAccent = Color.White,
    accentText = Color(0xFFF08A7A), accentBorder = Color(0xFF5E3A32), softAccent = Color(0xFF2E211C),
    ink = Color(0xFFEFE8DA), muted = Color(0xFFA89A88),
    canvas = Color(0xFF191511), cream = Color(0xFF241E17), line = Color(0xFF2E2820), card = Color(0xFF201B15),
    navMuted = Color(0xFF96897A), navDivider = Color(0xFF241E17),
    noticeBackground = Color(0xFF2A211A), noticeText = Color(0xFFF0B49A),
    accountCardStart = Color(0xFF201B15), accountCardEnd = Color(0xFF191511),
    accountCardBorder = Color(0xFF2E2820), accountCardGlow = Color(0x1CF08A7A),
    statusOk = Color(0xFF4FD18B), statusOkSoft = Color(0xFF1B3326),
    statusWarn = Color(0xFFF6B94E), statusWarnSoft = Color(0xFF362A16),
    statusBlue = Color(0xFF74A8FF), statusBlueSoft = Color(0xFF1C293D),
)

/** 集刻度 RAIL：冷中性底，红色只用于「你在哪 / 现在做什么」。 */
internal val RailPalette = HongguoPalette(
    accountHeroStart = Color(0xFFB00D28), accountHeroEnd = Color(0xFF7A0A1D), accountHeroGlow = Color(0x47FFC4CC),
    isDark = false,
    accent = Color(0xFFC8102E), onAccent = Color.White,
    accentText = Color(0xFFB00D28), accentBorder = Color(0xFFF0C4CB), softAccent = Color(0xFFFDECEF),
    ink = Color(0xFF16181B), muted = Color(0xFF63676D),
    canvas = Color(0xFFF3F4F6), cream = Color(0xFFE9EAEE), line = Color(0xFFE2E4E8), card = Color(0xFFFFFFFF),
    navMuted = Color(0xFF63676D), navDivider = Color(0xFFE2E4E8),
    noticeBackground = Color(0xFFFDECEF), noticeText = Color(0xFFB00D28),
    accountCardStart = Color(0xFFFFFFFF), accountCardEnd = Color(0xFFF3F4F6),
    accountCardBorder = Color(0xFFE2E4E8), accountCardGlow = Color(0x17C8102E),
    statusOk = Color(0xFF1E8E5A), statusOkSoft = Color(0xFFE6F6EE),
    statusWarn = Color(0xFFC77700), statusWarnSoft = Color(0xFFFFF4E0),
    statusBlue = Color(0xFF2F6FD6), statusBlueSoft = Color(0xFFEAF1FD),
)

internal val RailDarkPalette = HongguoPalette(
    accountHeroStart = Color(0xFF4A1620), accountHeroEnd = Color(0xFF210F14), accountHeroGlow = Color(0x3DFF8C99),
    isDark = true,
    accent = Color(0xFFD81E32), onAccent = Color.White,
    accentText = Color(0xFFFF8C99), accentBorder = Color(0xFF4A2229), softAccent = Color(0xFF2A1519),
    ink = Color(0xFFF3F4F6), muted = Color(0xFFA0A4AB),
    canvas = Color(0xFF0F1113), cream = Color(0xFF17191C), line = Color(0xFF262A2E), card = Color(0xFF17191C),
    navMuted = Color(0xFFA0A4AB), navDivider = Color(0xFF262A2E),
    noticeBackground = Color(0xFF2A1519), noticeText = Color(0xFFFF7A89),
    accountCardStart = Color(0xFF17191C), accountCardEnd = Color(0xFF0F1113),
    accountCardBorder = Color(0xFF262A2E), accountCardGlow = Color(0x1CFF8C99),
    statusOk = Color(0xFF4FD18B), statusOkSoft = Color(0xFF1B3326),
    statusWarn = Color(0xFFF6B94E), statusWarnSoft = Color(0xFF362A16),
    statusBlue = Color(0xFF74A8FF), statusBlueSoft = Color(0xFF1C293D),
)

/** 墨青 INK：集刻度同版面，冷青绿调，克制不抢戏。 */
internal val InkPalette = HongguoPalette(
    accountHeroStart = Color(0xFF1A5F5C), accountHeroEnd = Color(0xFF123F3D), accountHeroGlow = Color(0x47B8F0EA),
    isDark = false,
    accent = Color(0xFF1F6F6B), onAccent = Color.White,
    accentText = Color(0xFF1C5450), accentBorder = Color(0xFFDCE9E7), softAccent = Color(0xFFE3F1EF),
    ink = Color(0xFF17302E), muted = Color(0xFF4C5B59),
    canvas = Color(0xFFFCFBFA), cream = Color(0xFFF2F8F7), line = Color(0xFFDCE9E7), card = Color(0xFFFFFFFF),
    navMuted = Color(0xFF4C5B59), navDivider = Color(0xFFDCE9E7),
    noticeBackground = Color(0xFFE3F1EF), noticeText = Color(0xFF1C5450),
    accountCardStart = Color(0xFFFFFFFF), accountCardEnd = Color(0xFFF2F8F7),
    accountCardBorder = Color(0xFFDCE9E7), accountCardGlow = Color(0x171F6F6B),
    statusOk = Color(0xFF1E8E5A), statusOkSoft = Color(0xFFE6F6EE),
    statusWarn = Color(0xFFC77700), statusWarnSoft = Color(0xFFFFF4E0),
    statusBlue = Color(0xFF2F6FD6), statusBlueSoft = Color(0xFFEAF1FD),
)

internal val InkDarkPalette = HongguoPalette(
    accountHeroStart = Color(0xFF173D3B), accountHeroEnd = Color(0xFF0E2423), accountHeroGlow = Color(0x3D4FB8B2),
    isDark = true,
    accent = Color(0xFF1F6F6B), onAccent = Color.White,
    accentText = Color(0xFF4FB8B2), accentBorder = Color(0xFF264340), softAccent = Color(0xFF1A3330),
    ink = Color(0xFFEAF4F3), muted = Color(0xFF9DB5B2),
    canvas = Color(0xFF101817), cream = Color(0xFF17201F), line = Color(0xFF223130), card = Color(0xFF17201F),
    navMuted = Color(0xFF9DB5B2), navDivider = Color(0xFF223130),
    noticeBackground = Color(0xFF1A3330), noticeText = Color(0xFF8FE0D8),
    accountCardStart = Color(0xFF192927), accountCardEnd = Color(0xFF122220),
    accountCardBorder = Color(0xFF264340), accountCardGlow = Color(0x1C4FB8B2),
    statusOk = Color(0xFF4FD18B), statusOkSoft = Color(0xFF1B3326),
    statusWarn = Color(0xFFF6B94E), statusWarnSoft = Color(0xFF362A16),
    statusBlue = Color(0xFF74A8FF), statusBlueSoft = Color(0xFF1C293D),
)

internal fun AppThemeStyle.palette(dark: Boolean = this == AppThemeStyle.IMMERSIVE): HongguoPalette = when (this) {
    AppThemeStyle.WARM -> if (dark) WarmDarkPalette else WarmPalette
    AppThemeStyle.IMMERSIVE -> if (dark) ImmersivePalette else ImmersiveLightPalette
    AppThemeStyle.CARDS -> if (dark) CardsDarkPalette else CardsPalette
    AppThemeStyle.PLAYBILL -> if (dark) PlaybillDarkPalette else PlaybillPalette
    AppThemeStyle.GAZETTE -> if (dark) GazetteDarkPalette else GazettePalette
    AppThemeStyle.RAIL -> if (dark) RailDarkPalette else RailPalette
    AppThemeStyle.INK -> if (dark) InkDarkPalette else InkPalette
}

// Default is WarmPalette, used only if read outside HongguoTheme (e.g. a screen that
// forgot to wrap itself, or a @Preview with applyToWindow off). That read never fails or
// warns — it silently renders Warm colors even when the device's actual active style is
// a different theme (e.g. Immersive). Always consume palette-derived colors (Orange, Ink,
// Muted, etc. below) from inside a HongguoTheme { ... } composition.
internal val LocalHongguoPalette = staticCompositionLocalOf { WarmPalette }

// Named colors used across the screens. They follow the active theme.
internal val Orange: Color @Composable @ReadOnlyComposable get() = LocalHongguoPalette.current.accent
internal val OnOrange: Color @Composable @ReadOnlyComposable get() = LocalHongguoPalette.current.onAccent
/** Accent for text and icons: the brand red on light themes, a lighter red on dark so small text stays readable. */
internal val AccentInk: Color @Composable @ReadOnlyComposable get() = LocalHongguoPalette.current.let { if (it.isDark) it.accentText else it.accent }
internal val AccentText: Color @Composable @ReadOnlyComposable get() = LocalHongguoPalette.current.accentText
internal val AccentBorder: Color @Composable @ReadOnlyComposable get() = LocalHongguoPalette.current.accentBorder
internal val Ink: Color @Composable @ReadOnlyComposable get() = LocalHongguoPalette.current.ink
internal val Muted: Color @Composable @ReadOnlyComposable get() = LocalHongguoPalette.current.muted
internal val Canvas: Color @Composable @ReadOnlyComposable get() = LocalHongguoPalette.current.canvas
internal val Cream: Color @Composable @ReadOnlyComposable get() = LocalHongguoPalette.current.cream
internal val Line: Color @Composable @ReadOnlyComposable get() = LocalHongguoPalette.current.line
internal val SoftOrange: Color @Composable @ReadOnlyComposable get() = LocalHongguoPalette.current.softAccent
internal val CardSurface: Color @Composable @ReadOnlyComposable get() = LocalHongguoPalette.current.card
internal val NavMuted: Color @Composable @ReadOnlyComposable get() = LocalHongguoPalette.current.navMuted
internal val NavDivider: Color @Composable @ReadOnlyComposable get() = LocalHongguoPalette.current.navDivider
internal val NoticeBackground: Color @Composable @ReadOnlyComposable get() = LocalHongguoPalette.current.noticeBackground
internal val NoticeText: Color @Composable @ReadOnlyComposable get() = LocalHongguoPalette.current.noticeText
internal val AccountCardStart: Color @Composable @ReadOnlyComposable get() = LocalHongguoPalette.current.accountCardStart
internal val AccountCardEnd: Color @Composable @ReadOnlyComposable get() = LocalHongguoPalette.current.accountCardEnd
internal val AccountCardBorder: Color @Composable @ReadOnlyComposable get() = LocalHongguoPalette.current.accountCardBorder
internal val AccountCardGlow: Color @Composable @ReadOnlyComposable get() = LocalHongguoPalette.current.accountCardGlow
internal val AccountHeroStart: Color @Composable @ReadOnlyComposable get() = LocalHongguoPalette.current.accountHeroStart
internal val AccountHeroEnd: Color @Composable @ReadOnlyComposable get() = LocalHongguoPalette.current.accountHeroEnd
internal val AccountHeroGlow: Color @Composable @ReadOnlyComposable get() = LocalHongguoPalette.current.accountHeroGlow
internal val StatusOk: Color @Composable @ReadOnlyComposable get() = LocalHongguoPalette.current.statusOk
internal val StatusOkSoft: Color @Composable @ReadOnlyComposable get() = LocalHongguoPalette.current.statusOkSoft
internal val StatusWarn: Color @Composable @ReadOnlyComposable get() = LocalHongguoPalette.current.statusWarn
internal val StatusWarnSoft: Color @Composable @ReadOnlyComposable get() = LocalHongguoPalette.current.statusWarnSoft
internal val StatusBlue: Color @Composable @ReadOnlyComposable get() = LocalHongguoPalette.current.statusBlue
internal val StatusBlueSoft: Color @Composable @ReadOnlyComposable get() = LocalHongguoPalette.current.statusBlueSoft

/**
 * Classic and glass navigation share the same selection language for every layout. Red-accent layouts switch to the
 * lighter [HongguoPalette.accentText] on dark: the brand red is under 4.5:1 on a near-black bar.
 */
internal fun HongguoPalette.navigationActiveColor(style: AppThemeStyle): Color = when (style) {
    AppThemeStyle.RAIL, AppThemeStyle.INK, AppThemeStyle.WARM -> if (isDark) accentText else accent
    AppThemeStyle.IMMERSIVE, AppThemeStyle.CARDS, AppThemeStyle.PLAYBILL, AppThemeStyle.GAZETTE -> ink
}

/**
 * Whether this layout's detail page opens on a picture that runs under the status bar. The page then pads its own
 * top controls, and the status-bar icons stay light until the picture scrolls away. Exhaustive on purpose, so a new
 * layout has to decide.
 */
internal val AppThemeStyle.detailPictureUnderStatusBar: Boolean get() = when (this) {
    AppThemeStyle.IMMERSIVE, AppThemeStyle.CARDS -> true
    // 暖白精修's header runs on into the status bar's color; 场刊 and 小报 are paper sheets; 集刻度 opens on a title row.
    AppThemeStyle.WARM, AppThemeStyle.PLAYBILL, AppThemeStyle.GAZETTE, AppThemeStyle.RAIL, AppThemeStyle.INK -> false
}

private val LightNavigationScrim = android.graphics.Color.argb(0xe6, 0xFF, 0xFF, 0xFF)
private val DarkNavigationScrim = android.graphics.Color.argb(0x80, 0x1b, 0x1b, 0x1b)

/**
 * Window background plus system-bar styles for [palette]. Going through enableEdgeToEdge keeps icons, the
 * API 26-28 navigation-bar scrim and the API 29+ contrast handling consistent with the theme, not the system mode.
 */
internal fun ComponentActivity.applyThemeWindow(palette: HongguoPalette, statusBarOverPicture: Boolean = false) {
    window.setBackgroundDrawable(palette.canvas.toArgb().toDrawable())
    val transparent = android.graphics.Color.TRANSPARENT
    enableEdgeToEdge(
        statusBarStyle = if (palette.isDark || statusBarOverPicture) SystemBarStyle.dark(transparent) else SystemBarStyle.light(transparent, transparent),
        navigationBarStyle = if (palette.isDark) SystemBarStyle.dark(DarkNavigationScrim)
            else SystemBarStyle.light(LightNavigationScrim, DarkNavigationScrim),
    )
}

/**
 * Native Android type and shared surfaces across content, forms and system dialogs.
 * [applyToWindow] is false for nested previews, and while the player owns the system bars. Turning it back on
 * re-applies the theme after the player restores its saved bar state, which may predate a rotation.
 */
@Composable
internal fun HongguoTheme(style: AppThemeStyle = AppThemeStyle.WARM, dark: Boolean = style == AppThemeStyle.IMMERSIVE,
                          windowDark: Boolean = dark, statusBarOverPicture: Boolean = false, applyToWindow: Boolean = true,
                          content: @Composable () -> Unit) {
    val palette = style.palette(dark)
    val windowPalette = style.palette(windowDark)
    val view = LocalView.current
    if (applyToWindow && !view.isInEditMode) {
        LaunchedEffect(windowPalette, statusBarOverPicture) { (view.context as? ComponentActivity)?.applyThemeWindow(windowPalette, statusBarOverPicture) }
    }
    CompositionLocalProvider(LocalHongguoPalette provides palette) {
        MaterialTheme(
            colorScheme = palette.colorScheme(),
            typography = Typography(
                headlineSmall = nativeStyle(fontFamily = FontFamily.SansSerif, fontSize = 24.sp, lineHeight = 32.sp, fontWeight = FontWeight.Bold),
                titleLarge = nativeStyle(fontFamily = FontFamily.SansSerif, fontSize = 22.sp, lineHeight = 30.sp, fontWeight = FontWeight.Bold),
                titleMedium = nativeStyle(fontFamily = FontFamily.SansSerif, fontSize = 17.sp, lineHeight = 24.sp, fontWeight = FontWeight.SemiBold),
                titleSmall = nativeStyle(fontFamily = FontFamily.SansSerif, fontSize = 15.sp, lineHeight = 22.sp, fontWeight = FontWeight.Medium),
                bodyLarge = nativeStyle(fontFamily = FontFamily.SansSerif, fontSize = 16.sp, lineHeight = 24.sp),
                bodyMedium = nativeStyle(fontFamily = FontFamily.SansSerif, fontSize = 14.sp, lineHeight = 22.sp),
                bodySmall = nativeStyle(fontFamily = FontFamily.SansSerif, fontSize = 12.sp, lineHeight = 19.sp),
                labelLarge = nativeStyle(fontFamily = FontFamily.SansSerif, fontSize = 14.sp, lineHeight = 20.sp, fontWeight = FontWeight.Medium),
                labelMedium = nativeStyle(fontFamily = FontFamily.SansSerif, fontSize = 12.sp, lineHeight = 18.sp, fontWeight = FontWeight.Medium),
                labelSmall = nativeStyle(fontFamily = FontFamily.SansSerif, fontSize = 12.sp, lineHeight = 18.sp),
            ),
            shapes = Shapes(extraSmall = RoundedCornerShape(8.dp), small = RoundedCornerShape(12.dp),
                medium = RoundedCornerShape(16.dp), large = RoundedCornerShape(20.dp), extraLarge = RoundedCornerShape(24.dp)),
            content = content,
        )
    }
}

private fun HongguoPalette.colorScheme(): ColorScheme {
    val primary = accent; val onPrimary = onAccent
    val primaryContainer = softAccent; val onPrimaryContainer = accentText
    val secondary = accent; val onSecondary = onAccent
    val secondaryContainer = softAccent; val onSecondaryContainer = accentText
    val backgroundColor = canvas; val onBackground = ink
    val surfaceColor = canvas; val onSurface = ink; val onSurfaceVariant = muted
    val surfaceVariant = cream; val outline = line; val outlineVariant = line
    val surfaceContainer = card; val surfaceContainerLow = canvas
    val surfaceContainerHigh = card; val surfaceContainerHighest = cream
    val surfaceTint = Color.Transparent
    return if (isDark) darkColorScheme(
        primary = primary, onPrimary = onPrimary,
        primaryContainer = primaryContainer, onPrimaryContainer = onPrimaryContainer,
        secondary = secondary, onSecondary = onSecondary,
        secondaryContainer = secondaryContainer, onSecondaryContainer = onSecondaryContainer,
        background = backgroundColor, onBackground = onBackground,
        surface = surfaceColor, onSurface = onSurface, onSurfaceVariant = onSurfaceVariant,
        surfaceVariant = surfaceVariant, outline = outline, outlineVariant = outlineVariant,
        surfaceContainer = surfaceContainer, surfaceContainerLow = surfaceContainerLow,
        surfaceContainerHigh = surfaceContainerHigh, surfaceContainerHighest = surfaceContainerHighest,
        surfaceTint = surfaceTint,
    ) else lightColorScheme(
        primary = primary, onPrimary = onPrimary,
        primaryContainer = primaryContainer, onPrimaryContainer = onPrimaryContainer,
        secondary = secondary, onSecondary = onSecondary,
        secondaryContainer = secondaryContainer, onSecondaryContainer = onSecondaryContainer,
        background = backgroundColor, onBackground = onBackground,
        surface = surfaceColor, onSurface = onSurface, onSurfaceVariant = onSurfaceVariant,
        surfaceVariant = surfaceVariant, outline = outline, outlineVariant = outlineVariant,
        surfaceContainer = surfaceContainer, surfaceContainerLow = surfaceContainerLow,
        surfaceContainerHigh = surfaceContainerHigh, surfaceContainerHighest = surfaceContainerHighest,
        surfaceTint = surfaceTint,
    )
}

private fun nativeStyle(fontFamily: FontFamily, fontSize: TextUnit, lineHeight: TextUnit,
                        fontWeight: FontWeight = FontWeight.Normal) = TextStyle(
    fontFamily = fontFamily, fontSize = fontSize, lineHeight = lineHeight, fontWeight = fontWeight,
    platformStyle = PlatformTextStyle(includeFontPadding = false),
    lineHeightStyle = LineHeightStyle(LineHeightStyle.Alignment.Center, LineHeightStyle.Trim.Both),
)

/**
 * Selection for tab-like text (feed, genre, library and range tabs). The default ripple drew a white or grey box
 * behind the label for a moment after each tap; these labels show their state with colour and an underline instead,
 * so a press only dims them briefly.
 */
internal fun Modifier.quietSelectable(selected: Boolean, role: Role = Role.Tab, onClick: () -> Unit): Modifier = composed {
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val dim by animateFloatAsState(if (pressed) .55f else 1f, tween(if (pressed) 60 else 160), label = "tab_press")
    this.selectable(selected = selected, interactionSource = source, indication = null, role = role, onClick = onClick)
        .graphicsLayer { alpha = dim }
}
