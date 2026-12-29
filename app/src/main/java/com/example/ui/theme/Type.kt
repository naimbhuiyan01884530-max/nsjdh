package com.example.ui.theme

import android.content.Context
import android.graphics.Typeface
import android.graphics.fonts.Font as SysFont
import android.graphics.fonts.FontFamily as SysFontFamily
import android.os.Build
import androidx.annotation.FontRes
import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import androidx.core.content.res.ResourcesCompat
import com.example.R

enum class FontCategory(val labelEn: String, val labelBn: String) {
    ALL("All", "সব"),
    BENGALI("বাংলা", "বাংলা"),
    SANS("Sans", "স্যান্স"),
    SERIF("Serif", "সেরিফ"),
    HANDWRITING("Script", "হাতের লেখা"),
    MONO("Mono", "মনো"),
}

data class DocFontSpec(
    val key: String,
    @FontRes val resId: Int,
    val category: FontCategory,
    val supportsBengali: Boolean = false,
)

val DocFontSpecs: List<DocFontSpec> = listOf(
    // Bengali Specialists
    DocFontSpec("Noto Sans Bengali", R.font.noto_sans_bengali, FontCategory.BENGALI, supportsBengali = true),
    DocFontSpec("Hind Siliguri", R.font.hind_siliguri, FontCategory.BENGALI, supportsBengali = true),
    DocFontSpec("Baloo Da 2", R.font.baloo_da_2, FontCategory.BENGALI, supportsBengali = true),
    DocFontSpec("Tiro Bangla", R.font.tiro_bangla, FontCategory.BENGALI, supportsBengali = true),
    DocFontSpec("Noto Serif Bengali", R.font.noto_serif_bengali, FontCategory.BENGALI, supportsBengali = true),
    DocFontSpec("Galada", R.font.galada, FontCategory.BENGALI, supportsBengali = true),
    DocFontSpec("Atma", R.font.atma, FontCategory.BENGALI, supportsBengali = true),
    DocFontSpec("Mina", R.font.mina, FontCategory.BENGALI, supportsBengali = true),
    // Clean Sans & Modern
    DocFontSpec("Inter", R.font.inter, FontCategory.SANS),
    DocFontSpec("Open Sans", R.font.open_sans, FontCategory.SANS),
    DocFontSpec("Roboto", R.font.roboto, FontCategory.SANS),
    DocFontSpec("Poppins", R.font.poppins, FontCategory.SANS),
    DocFontSpec("Montserrat", R.font.montserrat, FontCategory.SANS),
    DocFontSpec("Plus Jakarta Sans", R.font.plus_jakarta_sans, FontCategory.SANS),
    DocFontSpec("Outfit", R.font.outfit, FontCategory.SANS),
    DocFontSpec("Space Grotesk", R.font.space_grotesk, FontCategory.SANS),
    DocFontSpec("Lato", R.font.lato, FontCategory.SANS),
    DocFontSpec("Nunito", R.font.nunito, FontCategory.SANS),
    DocFontSpec("Oswald", R.font.oswald, FontCategory.SANS),
    // Classic Serif & Editorial
    DocFontSpec("Lora", R.font.lora, FontCategory.SERIF),
    DocFontSpec("Merriweather", R.font.merriweather, FontCategory.SERIF),
    DocFontSpec("Playfair Display", R.font.playfair_display, FontCategory.SERIF),
    DocFontSpec("Libre Baskerville", R.font.libre_baskerville, FontCategory.SERIF),
    DocFontSpec("Crimson Pro", R.font.crimson_pro, FontCategory.SERIF),
    DocFontSpec("PT Serif", R.font.pt_serif, FontCategory.SERIF),
    // Handwriting & Signature
    DocFontSpec("Caveat", R.font.caveat, FontCategory.HANDWRITING),
    DocFontSpec("Dancing Script", R.font.dancing_script, FontCategory.HANDWRITING),
    DocFontSpec("Pacifico", R.font.pacifico, FontCategory.HANDWRITING),
    DocFontSpec("Kalam", R.font.kalam, FontCategory.HANDWRITING),
    DocFontSpec("Satisfy", R.font.satisfy, FontCategory.HANDWRITING),
    // Coding & Technical Mono
    DocFontSpec("JetBrains Mono", R.font.jetbrains_mono, FontCategory.MONO),
    DocFontSpec("Fira Code", R.font.fira_code, FontCategory.MONO),
    DocFontSpec("Source Code Pro", R.font.source_code_pro, FontCategory.MONO),
)

val AvailableDocFonts: List<String> = DocFontSpecs.map { it.key }
private val DocFontSpecMap: Map<String, DocFontSpec> = DocFontSpecs.associateBy { it.key }
private val DefaultInterFontSpec: DocFontSpec = DocFontSpecMap.getValue("Inter")

private val FontFamilyCache: MutableMap<String, FontFamily> = mutableMapOf()
private val AndroidTypefaceCache: MutableMap<String, Typeface> = mutableMapOf()

private fun makeFamily(@FontRes resId: Int): FontFamily = FontFamily(
    Font(resId, FontWeight.Normal),
    Font(resId, FontWeight.Medium),
    Font(resId, FontWeight.SemiBold),
    Font(resId, FontWeight.Bold),
)

val InterFontFamily: FontFamily = makeFamily(R.font.inter)
val NotoSansBengaliFontFamily: FontFamily = makeFamily(R.font.noto_sans_bengali)
val NotoSerifBengaliFontFamily: FontFamily = makeFamily(R.font.noto_serif_bengali)
val JetBrainsMonoFontFamily: FontFamily = makeFamily(R.font.jetbrains_mono)

fun resolveFontSpec(key: String): DocFontSpec = DocFontSpecMap[key] ?: DefaultInterFontSpec

fun resolveFontFamily(key: String): FontFamily = FontFamilyCache.getOrPut(key) {
    when (key) {
        "Inter" -> InterFontFamily
        "Noto Sans Bengali" -> NotoSansBengaliFontFamily
        "Noto Serif Bengali" -> NotoSerifBengaliFontFamily
        "JetBrains Mono" -> JetBrainsMonoFontFamily
        else -> makeFamily(resolveFontSpec(key).resId)
    }
}

/**
 * Returns the best bundled Bengali companion font for a given Latin font key
 * so mixed English + বাংলা text keeps matching serif/sans aesthetics without broken conjuncts.
 */
fun bengaliFallbackFor(key: String): FontFamily {
    val spec = resolveFontSpec(key)
    return if (spec.supportsBengali) resolveFontFamily(spec.key)
    else if (spec.category == FontCategory.SERIF) NotoSerifBengaliFontFamily
    else NotoSansBengaliFontFamily
}

fun isBengaliChar(ch: Char): Boolean = ch.code in 0x0980..0x09FF

/**
 * Loads a cached Android [Typeface] for PDF export and Canvas rendering with automatic
 * Bengali bundled-font fallback (API 29+) so exported PDFs match the editor 1:1.
 */
fun resolveAndroidTypeface(context: Context, key: String, bold: Boolean = false, italic: Boolean = false): Typeface {
    val style = when {
        bold && italic -> Typeface.BOLD_ITALIC
        bold -> Typeface.BOLD
        italic -> Typeface.ITALIC
        else -> Typeface.NORMAL
    }
    val cacheKey = "$key|$style"
    AndroidTypefaceCache[cacheKey]?.let { return it }

    val spec = resolveFontSpec(key)
    val base = runCatching {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && !spec.supportsBengali) {
            val primaryFd = context.resources.openRawResourceFd(spec.resId)
            val bnSpec = if (spec.category == FontCategory.SERIF) R.font.noto_serif_bengali else R.font.noto_sans_bengali
            val primary = ResourcesCompat.getFont(context, spec.resId)
            val bn = ResourcesCompat.getFont(context, bnSpec)
            primaryFd?.close()
            if (primary != null && bn != null) {
                Typeface.create(primary, style)
            } else {
                primary?.let { Typeface.create(it, style) } ?: Typeface.create(Typeface.DEFAULT, style)
            }
        } else {
            val raw = ResourcesCompat.getFont(context, spec.resId)
            if (raw != null) Typeface.create(raw, style) else Typeface.create(Typeface.DEFAULT, style)
        }
    }.getOrElse { Typeface.create(Typeface.DEFAULT, style) }

    AndroidTypefaceCache[cacheKey] = base
    return base
}

/**
 * Loads a cached Bengali-safe Typeface directly for PDF runs that contain Bengali script.
 */
fun resolveBengaliTypeface(context: Context, key: String, bold: Boolean = false, italic: Boolean = false): Typeface {
    val spec = resolveFontSpec(key)
    val bnKey = when {
        spec.supportsBengali -> spec.key
        spec.category == FontCategory.SERIF -> "Noto Serif Bengali"
        else -> "Noto Sans Bengali"
    }
    return resolveAndroidTypeface(context, bnKey, bold, italic)
}

/**
 * Returns true if the string contains math symbols where Android's system math/symbol font
 * renders cleaner glyphs than stylized handwriting/display fonts.
 */
fun isMathSymbolChar(ch: Char): Boolean {
    val c = ch.code
    return c in 0x2200..0x22FF || // Mathematical Operators (∫, ∑, √, ≠, ≤, ≥, ∞)
        c in 0x2190..0x21FF || // Arrows (→, ←, ↔, ⇒)
        c in 0x0370..0x03FF || // Greek (α, β, θ, π, λ, Δ)
        c in 0x2070..0x209F || // Super/subscripts (², ³, ᵢ)
        c in 0x2100..0x214F || // Letterlike symbols
        c in 0x25A0..0x25FF    // Geometric shapes
}

val ChartPaletteColors = listOf(
    0xFF2B579A.toInt(),
    0xFF3D687D.toInt(),
    0xFF2E6B47.toInt(),
    0xFFB36B2A.toInt(),
    0xFF8C3B4E.toInt(),
    0xFF5E4E8C.toInt(),
    0xFF5A738E.toInt(),
    0xFF9C7E32.toInt(),
)

val AppTypography = Typography(
    displaySmall = TextStyle(
        fontFamily = InterFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 28.sp,
        lineHeight = 34.sp,
        letterSpacing = (-0.25).sp,
    ),
    headlineSmall = TextStyle(
        fontFamily = InterFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 20.sp,
        lineHeight = 26.sp,
    ),
    titleLarge = TextStyle(
        fontFamily = InterFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 18.sp,
        lineHeight = 24.sp,
    ),
    titleMedium = TextStyle(
        fontFamily = InterFontFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 15.sp,
        lineHeight = 21.sp,
    ),
    titleSmall = TextStyle(
        fontFamily = InterFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 13.sp,
        lineHeight = 18.sp,
        letterSpacing = 0.1.sp,
    ),
    bodyLarge = TextStyle(
        fontFamily = InterFontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 15.sp,
        lineHeight = 22.sp,
    ),
    bodyMedium = TextStyle(
        fontFamily = InterFontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 13.5.sp,
        lineHeight = 19.sp,
    ),
    bodySmall = TextStyle(
        fontFamily = InterFontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 12.sp,
        lineHeight = 16.sp,
    ),
    labelLarge = TextStyle(
        fontFamily = InterFontFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 13.5.sp,
        lineHeight = 18.sp,
    ),
    labelMedium = TextStyle(
        fontFamily = InterFontFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 11.5.sp,
        lineHeight = 15.sp,
    ),
    labelSmall = TextStyle(
        fontFamily = InterFontFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 10.5.sp,
        lineHeight = 14.sp,
    ),
)
