package com.example.data.model

import java.util.UUID

enum class AppThemeMode(val label: String) {
    LIGHT("Paper Light"),
    SEPIA("Warm Sepia"),
    DARK("Calm Dark"),
    SYSTEM("System"),
}

enum class SortMode(val label: String) {
    MODIFIED("Recent"),
    TITLE("Name"),
    WORD_COUNT("Words"),
    SIZE("Size"),
    PAGES("Pages"),
}

enum class TextEffectStyle(val label: String) {
    NONE("None"),
    SHADOW("Shadow"),
    OUTLINE("Outline"),
    GLOW("Glow"),
}

enum class RibbonTab(val label: String) {
    HOME("Home"),
    INSERT("Insert"),
    DRAW("Draw"),
    LAYOUT("Layout"),
    REVIEW("Review"),
    VIEW("View"),
}

enum class EditorViewMode(val label: String) {
    MOBILE("Mobile"),
    PRINT("Print"),
    READING("Reading"),
}

enum class EditorToolMode {
    TEXT,
    INK,
    OVERLAY,
}

enum class InkTool(val label: String) {
    PEN("Pen"),
    HIGHLIGHTER("Highlight"),
    FINE_LINER("Fine"),
    BRUSH("Brush"),
    ERASER("Eraser"),
}

enum class ParagraphKind(val label: String, val defaultSizeSp: Float, val isBoldDefault: Boolean = false) {
    NORMAL("Normal", 14f, false),
    TITLE("Title", 24f, true),
    SUBTITLE("Subtitle", 16f, false),
    HEADING_1("Heading 1", 20f, true),
    HEADING_2("Heading 2", 17f, true),
    HEADING_3("Heading 3", 15f, true),
    QUOTE("Quote", 14f, false),
    CALLOUT("Callout", 13.5f, false),
    CODE("Code", 12.5f, false),
}

enum class ListType {
    NONE,
    BULLET,
    NUMBERED,
    CHECKLIST,
}

enum class BulletGlyph(val glyph: String) {
    DOT("•"),
    CIRCLE("◦"),
    SQUARE("▪"),
    TRIANGLE("▸"),
    CHECK("✓"),
    ARROW("→"),
}

enum class NumberingStyle(val label: String) {
    DECIMAL("1. 2. 3."),
    ALPHA("a. b. c."),
    ROMAN("i. ii. iii."),
    OUTLINE("1.1 1.2"),
}

enum class DocAlign {
    LEFT,
    CENTER,
    RIGHT,
    JUSTIFY,
}

enum class ParagraphBorderStyle(val label: String) {
    NONE("None"),
    BOX("Box"),
    LEFT_ACCENT("Left Bar"),
    TOP_BOTTOM("Top/Bottom"),
}

enum class PageSizePreset(val label: String, val widthPt: Int, val heightPt: Int) {
    A4("A4", 595, 842),
    LETTER("Letter", 612, 792),
    LEGAL("Legal", 612, 1008),
    A5("A5", 420, 595),
    B5("B5", 499, 709),
    EXECUTIVE("Executive", 522, 756),
    TABLOID("Tabloid", 792, 1224),
    A3("A3", 842, 1191),
}

enum class PageOrientation(val label: String) {
    PORTRAIT("Portrait"),
    LANDSCAPE("Landscape"),
}

enum class PageMarginsPreset(val label: String, val pt: Float) {
    ZERO("Zero", 14f),
    NARROW("Narrow", 36f),
    MODERATE("Moderate", 54f),
    NORMAL("Normal", 72f),
    WIDE("Wide", 90f),
}

enum class PageBorderStyle(val label: String) {
    NONE("None"),
    THIN("Thin"),
    THICK("Thick"),
    DOUBLE("Double"),
    DASHED("Dashed"),
    ACCENT("Accent"),
}

enum class StationeryStyle(val label: String) {
    BLANK("Blank"),
    RULED("Ruled"),
    COLLEGE_RULED("College"),
    GRID("Grid"),
    DOT_GRID("Dots"),
    CORNELL("Cornell"),
    MUSIC_STAFF("Staff"),
}

enum class TableStylePreset(val label: String) {
    CLASSIC("Classic"),
    BLUE_HEADER("Blue"),
    EMERALD_HEADER("Emerald"),
    CRIMSON_ACCENT("Crimson"),
    AMBER_LEDGER("Amber"),
    DARK_SLATE("Slate"),
    STRIPED("Striped"),
    BOOKTABS("Booktabs"),
    PLAIN_GRID("Plain"),
    MINIMAL("Minimal"),
}

enum class DividerStyle {
    SOLID,
    DASHED,
    THICK,
}

enum class ChartType(val label: String) {
    BAR("Bar"),
    HORIZONTAL_BAR("H-Bar"),
    STACKED_BAR("Stacked"),
    LINE("Line"),
    AREA("Area"),
    PIE("Pie"),
    DONUT("Donut"),
}

enum class DiagramType(val label: String) {
    PROCESS("Process"),
    CYCLE("Cycle"),
    HIERARCHY("Hierarchy"),
    TIMELINE("Timeline"),
    SWOT("SWOT"),
}

enum class CoverStyle(val label: String) {
    MODERN_SLATE("Modern"),
    MINIMAL_EDITORIAL("Minimal"),
    ACADEMIC("Academic"),
    CORPORATE("Corporate"),
    CREATIVE("Creative"),
    RESUME("Resume"),
}

enum class OverlayKind(val label: String) {
    RECT("Rectangle"),
    ROUNDED_RECT("Rounded"),
    CIRCLE("Circle"),
    TRIANGLE("Triangle"),
    DIAMOND("Diamond"),
    STAR("Star"),
    HEART("Heart"),
    HEXAGON("Hexagon"),
    BANNER("Banner"),
    BRACKET("Bracket"),
    ARROW("Arrow"),
    LINE("Line"),
    CALLOUT("Bubble"),
    TEXT_BOX("Text Box"),
    SIGNATURE("Signature"),
    STAMP("Stamp"),
    STICKY_NOTE("Note"),
    REDACTION("Redact"),
    IMAGE("Image"),
    WORDART("WordArt"),
    STICKER("Sticker"),
    EQUATION("Equation"),
}

enum class StrokeDashStyle(val label: String) {
    SOLID("Solid"),
    DASHED("Dashed"),
    DOTTED("Dotted"),
}

enum class ArrowHeadStyle(val label: String) {
    SINGLE("Arrow"),
    DOUBLE("Double"),
    DOT("Dot"),
    NONE("Plain"),
}

enum class OverlayMaskShape(val label: String) {
    NONE("None"),
    ROUNDED("Rounded"),
    CIRCLE("Circle"),
    PILL("Pill"),
    DIAMOND("Diamond"),
}

enum class PageNumberAlign(val label: String) {
    LEFT("Left"),
    CENTER("Center"),
    RIGHT("Right"),
}

enum class ImageFrameStyle(val label: String) {
    NONE("None"),
    ROUNDED("Rounded"),
    POLAROID("Polaroid"),
    SHADOW("Shadow"),
    DOUBLE_FRAME("Double"),
    NEWSPAPER("Border"),
}

enum class EquationVariant(
    val label: String,
    val labelBn: String,
    val fontKey: String,
    val sizeScale: Float = 1.0f,
    val strokeMult: Float = 1.0f,
    val isDarkDefault: Boolean = false,
) {
    TEXTBOOK_LATEX("Textbook", "বইয়ের লাটেক্স", "STIX Two Text", 1.0f, 1.0f, false),
    MODERN_MATH("Modern Math", "আধুনিক ম্যাথ", "Crimson Pro", 1.05f, 1.12f, false),
    EDITORIAL_BOOK("Editorial", "এডিটোরিয়াল", "Libre Baskerville", 0.94f, 1.06f, false),
    LECTURE_BOLD("Lecture Bold", "লেকচার বোল্ড", "Merriweather", 0.93f, 1.24f, false),
    CLEAN_SANS("Clean Sans", "ক্লিন স্যান্স", "Plus Jakarta Sans", 0.95f, 1.08f, false),
    DARK_NOTE("Dark Note", "ডার্ক নোট", "STIX Two Text", 1.03f, 1.12f, true),
}

enum class EquationBoxStyle(val label: String) {
    NONE("Clean"),
    DARK_NOTE("Dark"),
    SEPIA_BOOK("Sepia"),
    SOFT_CARD("Soft"),
    THIN_BORDER("Border"),
    HIGHLIGHT_TINT("Tint"),
    LEFT_ACCENT("Accent"),
}

enum class EquationAlign(val label: String) {
    LEFT("Left"),
    CENTER("Center"),
    RIGHT("Right"),
}

enum class TableBorderStyle(val label: String) {
    FULL_GRID("Grid"),
    HORIZONTAL("Lines"),
    OUTER_BOX("Outer"),
    BOOKTABS("Booktabs"),
    MINIMAL("Minimal"),
    NONE("None"),
}

enum class WordArtStyle(val label: String) {
    GRADIENT_BLUE("Royal"),
    SUNSET("Sunset"),
    EMERALD("Emerald"),
    OUTLINE("Outline"),
    SHADOW_DARK("Classic"),
    RIBBON("Ribbon"),
}

enum class CalloutCardStyle(val label: String, val accentArgb: Int, val bgArgb: Int, val iconGlyph: String) {
    TIP("Tip", 0xFF2E7D32.toInt(), 0x1A2E7D32, "💡"),
    INFO("Info", 0xFF1565C0.toInt(), 0x1A1565C0, "ℹ"),
    WARNING("Warning", 0xFFED6C02.toInt(), 0x1AED6C02, "⚠"),
    IMPORTANT("Important", 0xFF6A1B9A.toInt(), 0x1A6A1B9A, "★"),
    SUCCESS("Success", 0xFF00796B.toInt(), 0x1A00796B, "✓"),
    QUOTE("Quote", 0xFF455A64.toInt(), 0x14455A64, "❝"),
}

data class DocumentMetadata(
    val author: String = "",
    val subject: String = "",
    val keywords: String = "",
    val category: String = "",
    val company: String = "",
)

enum class CitationStyle(val label: String) {
    APA("APA"),
    MLA("MLA"),
    IEEE("IEEE"),
}

enum class ImageFilterMode(val label: String) {
    ORIGINAL("Original"),
    BW_SCAN("B&W Scan"),
    GRAYSCALE("Gray"),
    ENHANCE("Enhance"),
}

enum class PageNumberFormat(val label: String) {
    SIMPLE("1, 2, 3, ..."),
    PAGE_OF_N("1 / N"),
    ROMAN("i, ii, iii, ..."),
    UPPER_ROMAN("I, II, III, ..."),
    ALPHA("a, b, c, ..."),
    UPPER_ALPHA("A, B, C, ..."),
}

fun formatPageNumberLabel(
    pageNum1Based: Int,
    totalPages: Int,
    format: PageNumberFormat,
    startAt: Int = 1,
): String {
    val displayNum = (pageNum1Based - 1 + startAt.coerceAtLeast(1)).coerceAtLeast(1)
    val displayTotal = (totalPages - 1 + startAt.coerceAtLeast(1)).coerceAtLeast(displayNum)
    return when (format) {
        PageNumberFormat.SIMPLE -> "$displayNum"
        PageNumberFormat.PAGE_OF_N -> "$displayNum / $displayTotal"
        PageNumberFormat.ROMAN -> intToRomanStr(displayNum).lowercase()
        PageNumberFormat.UPPER_ROMAN -> intToRomanStr(displayNum)
        PageNumberFormat.ALPHA -> intToAlphaStr(displayNum).lowercase()
        PageNumberFormat.UPPER_ALPHA -> intToAlphaStr(displayNum)
    }
}

private fun intToRomanStr(n: Int): String {
    val map = listOf(1000 to "M", 900 to "CM", 500 to "D", 400 to "CD", 100 to "C", 90 to "XC", 50 to "L", 40 to "XL", 10 to "X", 9 to "IX", 5 to "V", 4 to "IV", 1 to "I")
    var num = n.coerceAtLeast(1)
    val sb = StringBuilder()
    for ((v, s) in map) {
        while (num >= v) { sb.append(s); num -= v }
    }
    return sb.toString()
}

private fun intToAlphaStr(n: Int): String {
    var num = n.coerceAtLeast(1)
    val sb = StringBuilder()
    while (num > 0) {
        val rem = (num - 1) % 26
        sb.insert(0, ('A' + rem))
        num = (num - 1) / 26
    }
    return sb.toString()
}

data class InlineStyle(
    val bold: Boolean = false,
    val italic: Boolean = false,
    val underline: Boolean = false,
    val strikethrough: Boolean = false,
    val doubleStrike: Boolean = false,
    val superscript: Boolean = false,
    val subscript: Boolean = false,
    val colorArgb: Int? = null,
    val highlightArgb: Int? = null,
    val fontFamily: String? = null,
    val fontSizeSp: Float? = null,
    val letterSpacingSp: Float? = null,
    val linkUrl: String? = null,
) {
    fun isEmpty(): Boolean =
        !bold && !italic && !underline && !strikethrough && !doubleStrike &&
            !superscript && !subscript &&
            colorArgb == null && highlightArgb == null &&
            fontFamily == null && fontSizeSp == null &&
            letterSpacingSp == null && linkUrl == null
}

data class TextSpanRange(
    val start: Int,
    val end: Int,
    val style: InlineStyle,
)

data class TableCellData(
    val text: String = "",
    val bold: Boolean = false,
    val align: DocAlign = DocAlign.LEFT,
    val bgColorArgb: Int? = null,
    val textColorArgb: Int? = null,
    val colSpan: Int = 1,
)

data class ChartSeries(
    val name: String,
    val values: List<Float>,
    val colorArgb: Int,
)

data class NormalizedPoint(val x: Float, val y: Float)

data class InkStroke(
    val id: String = UUID.randomUUID().toString(),
    val pageIndex: Int = 0,
    val points: List<NormalizedPoint>,
    val colorArgb: Int,
    val widthPx: Float,
    val opacity: Float = 1f,
    val tool: InkTool = InkTool.PEN,
)

data class PageOverlayItem(
    val id: String = UUID.randomUUID().toString(),
    val pageIndex: Int = 0,
    val kind: OverlayKind,
    val xFrac: Float = 0.2f,
    val yFrac: Float = 0.2f,
    val wFrac: Float = 0.35f,
    val hFrac: Float = 0.14f,
    val rotationDeg: Float = 0f,
    val text: String = "",
    val fillArgb: Int = 0x00000000,
    val strokeArgb: Int = 0xFF2B579A.toInt(),
    val textColorArgb: Int = 0xFF1F242D.toInt(),
    val strokeWidthDp: Float = 2f,
    val opacity: Float = 1f,
    val fileName: String? = null,
    val zIndex: Int = 0,
    val locked: Boolean = false,
    val flipH: Boolean = false,
    val flipV: Boolean = false,
    val aspectLocked: Boolean = false,
    val dashStyle: StrokeDashStyle = StrokeDashStyle.SOLID,
    val cornerRadiusDp: Float = 8f,
    val hasShadow: Boolean = false,
    val arrowStyle: ArrowHeadStyle = ArrowHeadStyle.SINGLE,
    val maskShape: OverlayMaskShape = OverlayMaskShape.NONE,
    val tightFit: Boolean = false,
    val equationVariant: EquationVariant = EquationVariant.TEXTBOOK_LATEX,
)

data class PdfPageTransform(
    val sourcePageIndex: Int,
    val rotationDeg: Int = 0,
    val isBlank: Boolean = false,
)

data class FootnoteItem(
    val id: String = UUID.randomUUID().toString(),
    val index: Int,
    val text: String,
    val isEndnote: Boolean = false,
)

data class BookmarkItem(
    val id: String = UUID.randomUUID().toString(),
    val label: String,
    val blockId: String,
)

sealed class DocBlock {
    abstract val id: String

    data class Paragraph(
        override val id: String = UUID.randomUUID().toString(),
        val text: String = "",
        val spans: List<TextSpanRange> = emptyList(),
        val kind: ParagraphKind = ParagraphKind.NORMAL,
        val align: DocAlign = DocAlign.LEFT,
        val listType: ListType = ListType.NONE,
        val bulletGlyph: BulletGlyph = BulletGlyph.DOT,
        val numberingStyle: NumberingStyle = NumberingStyle.DECIMAL,
        val isChecked: Boolean = false,
        val indentLevel: Int = 0,
        val firstLineIndentDp: Float = 0f,
        val lineSpacingMultiplier: Float = 1.35f,
        val spaceBeforeDp: Float = 0f,
        val spaceAfterDp: Float = 6f,
        val defaultFontFamily: String = "Inter",
        val defaultFontSizeSp: Float = 14f,
        val shadingColorArgb: Int? = null,
        val borderStyle: ParagraphBorderStyle = ParagraphBorderStyle.NONE,
        val dropCap: Boolean = false,
        val locked: Boolean = false,
        val isRtl: Boolean = false,
        val keepWithNext: Boolean = false,
        val pageBreakBefore: Boolean = false,
        val letterSpacingSp: Float = 0f,
        val textEffect: TextEffectStyle = TextEffectStyle.NONE,
    ) : DocBlock()

    data class Table(
        override val id: String = UUID.randomUUID().toString(),
        val rows: List<List<TableCellData>>,
        val hasHeaderRow: Boolean = true,
        val stylePreset: TableStylePreset = TableStylePreset.BLUE_HEADER,
        val borderStyle: TableBorderStyle = TableBorderStyle.FULL_GRID,
        val repeatHeaderRow: Boolean = true,
        val rowHeightDp: Float = 0f,
        val borderWidthPt: Float = 0.8f,
        val bandedRows: Boolean = false,
        val bandedColumns: Boolean = false,
        val highlightFirstCol: Boolean = false,
        val hasTotalRow: Boolean = false,
    ) : DocBlock()

    data class Image(
        override val id: String = UUID.randomUUID().toString(),
        val fileName: String,
        val caption: String = "",
        val widthFraction: Float = 0.9f,
        val align: DocAlign = DocAlign.CENTER,
        val isDrawing: Boolean = false,
        val hasBorder: Boolean = false,
        val filterMode: ImageFilterMode = ImageFilterMode.ORIGINAL,
        val rotationDeg: Int = 0,
        val frameStyle: ImageFrameStyle = ImageFrameStyle.NONE,
        val autoFigureNumber: Boolean = false,
        val maskShape: OverlayMaskShape = OverlayMaskShape.NONE,
        val offsetXDp: Float = 0f,
        val offsetYDp: Float = 0f,
    ) : DocBlock()

    data class Divider(
        override val id: String = UUID.randomUUID().toString(),
        val style: DividerStyle = DividerStyle.SOLID,
    ) : DocBlock()

    data class PageBreak(
        override val id: String = UUID.randomUUID().toString(),
    ) : DocBlock()

    data class Chart(
        override val id: String = UUID.randomUUID().toString(),
        val chartType: ChartType = ChartType.BAR,
        val title: String = "Chart",
        val labels: List<String> = listOf("Q1", "Q2", "Q3", "Q4"),
        val series: List<ChartSeries> = listOf(
            ChartSeries("Series 1", listOf(28f, 45f, 38f, 62f), 0xFF2B579A.toInt())
        ),
        val showLegend: Boolean = true,
        val showValues: Boolean = true,
        val offsetXDp: Float = 0f,
        val offsetYDp: Float = 0f,
        val blockScale: Float = 1.0f,
    ) : DocBlock()

    data class Diagram(
        override val id: String = UUID.randomUUID().toString(),
        val diagramType: DiagramType = DiagramType.PROCESS,
        val title: String = "Diagram",
        val nodes: List<String> = listOf("Plan", "Build", "Review", "Ship"),
        val accentArgb: Int = 0xFF2B579A.toInt(),
        val offsetXDp: Float = 0f,
        val offsetYDp: Float = 0f,
        val blockScale: Float = 1.0f,
    ) : DocBlock()

    data class Equation(
        override val id: String = UUID.randomUUID().toString(),
        val formula: String = "E = mc^2",
        val label: String = "",
        val boxStyle: EquationBoxStyle = EquationBoxStyle.NONE,
        val align: EquationAlign = EquationAlign.CENTER,
        val scale: Float = 1.0f,
        val inkColorArgb: Int? = null,
        val isCompact: Boolean = false,
        val autoWrap: Boolean = true,
        val borderWidthDp: Float = 1.0f,
        val tightPadding: Boolean = false,
        val offsetXDp: Float = 0f,
        val offsetYDp: Float = 0f,
        val variant: EquationVariant = EquationVariant.TEXTBOOK_LATEX,
    ) : DocBlock()

    data class CodeBlockQr(
        override val id: String = UUID.randomUUID().toString(),
        val payload: String = "https://example.com",
        val isQr: Boolean = true,
        val caption: String = "",
        val offsetXDp: Float = 0f,
        val offsetYDp: Float = 0f,
        val blockScale: Float = 1.0f,
    ) : DocBlock()

    data class CoverPage(
        override val id: String = UUID.randomUUID().toString(),
        val style: CoverStyle = CoverStyle.MODERN_SLATE,
        val title: String = "Document Title",
        val subtitle: String = "Subtitle",
        val author: String = "Author",
        val dateText: String = "",
        val accentArgb: Int = 0xFF2B579A.toInt(),
    ) : DocBlock()

    data class TableOfContents(
        override val id: String = UUID.randomUUID().toString(),
        val title: String = "Table of Contents",
    ) : DocBlock()

    data class ListOfFigures(
        override val id: String = UUID.randomUUID().toString(),
        val title: String = "Tables & Figures",
    ) : DocBlock()

    data class Bibliography(
        override val id: String = UUID.randomUUID().toString(),
        val title: String = "References",
        val style: CitationStyle = CitationStyle.APA,
    ) : DocBlock()

    data class SectionBreak(
        override val id: String = UUID.randomUUID().toString(),
        val label: String = "Section Break (Next Page)",
        val orientationOverride: PageOrientation? = null,
        val columnsOverride: Int? = null,
    ) : DocBlock()

    data class WordArt(
        override val id: String = UUID.randomUUID().toString(),
        val text: String = "WordArt Heading",
        val style: WordArtStyle = WordArtStyle.GRADIENT_BLUE,
        val fontFamily: String = "Inter",
        val fontSizeSp: Float = 26f,
        val offsetXDp: Float = 0f,
        val offsetYDp: Float = 0f,
        val blockScale: Float = 1.0f,
    ) : DocBlock()

    data class FormField(
        override val id: String = UUID.randomUUID().toString(),
        val label: String = "Full Name",
        val fieldType: String = "LINE",
        val options: List<String> = emptyList(),
        val value: String = "",
    ) : DocBlock()

    data class McqGroup(
        override val id: String = UUID.randomUUID().toString(),
        val question: String = "Question text here?",
        val options: List<String> = listOf("Option 1", "Option 2", "Option 3", "Option 4"),
        val bengaliLabels: Boolean = false,
        val twoColumns: Boolean = true,
        val answerIndex: Int? = null,
    ) : DocBlock()

    data class IndexBlock(
        override val id: String = UUID.randomUUID().toString(),
        val title: String = "Index (A–Z)",
    ) : DocBlock()

    data class CrossRef(
        override val id: String = UUID.randomUUID().toString(),
        val targetBlockId: String,
        val label: String,
        val prefix: String = "See",
    ) : DocBlock()
}

data class PageDesignOverride(
    val pageColorArgb: Int? = null,
    val stationery: StationeryStyle? = null,
    val pageBorderStyle: PageBorderStyle? = null,
    val pageBorderColorArgb: Int? = null,
    val pageBorderWidthPt: Float? = null,
    val watermarkText: String? = null,
    val showGridlines: Boolean? = null,
)

data class PageSetup(
    val pageSize: PageSizePreset = PageSizePreset.A4,
    val customWidthPt: Int = 595,
    val customHeightPt: Int = 842,
    val useCustomSize: Boolean = false,
    val orientation: PageOrientation = PageOrientation.PORTRAIT,
    val margins: PageMarginsPreset = PageMarginsPreset.NORMAL,
    val useCustomMargins: Boolean = false,
    val marginTopPt: Float = 54f,
    val marginBottomPt: Float = 54f,
    val marginLeftPt: Float = 54f,
    val marginRightPt: Float = 54f,
    val pageColorArgb: Int? = null,
    val pageBorderStyle: PageBorderStyle = PageBorderStyle.NONE,
    val pageBorderColorArgb: Int = 0xFF2B579A.toInt(),
    val pageBorderWidthPt: Float = 1.5f,
    val columns: Int = 1,
    val stationery: StationeryStyle = StationeryStyle.BLANK,
    val headerText: String = "",
    val footerText: String = "",
    val differentFirstPage: Boolean = false,
    val showPageNumbers: Boolean = true,
    val pageNumberFormat: PageNumberFormat = PageNumberFormat.SIMPLE,
    val pageNumberAlign: PageNumberAlign = PageNumberAlign.RIGHT,
    val pageNumberStartAt: Int = 1,
    val pageNumberInHeader: Boolean = false,
    val watermarkText: String = "",
    val watermarkOpacity: Float = 0.08f,
    val watermarkAngleDeg: Float = -35f,
    val watermarkColorArgb: Int = 0xFF2B579A.toInt(),
    val watermarkScale: Float = 1.0f,
    val watermarkFontFamily: String = "Inter",
    val watermarkImageFileName: String? = null,
    val watermarkWashout: Boolean = true,
    val differentOddEvenHeaders: Boolean = false,
    val evenHeaderText: String = "",
    val evenFooterText: String = "",
    val mirrorMargins: Boolean = false,
    val themeId: String = "classic",
    val showRuler: Boolean = false,
    val showGridlines: Boolean = false,
    val showLineNumbers: Boolean = false,
    val showFormattingMarks: Boolean = false,
    val twoColumnHint: Boolean = false,
    val snapEnabled: Boolean = true,
    val gutterPt: Float = 0f,
    val gutterPosition: String = "LEFT",
    val hyphenationEnabled: Boolean = false,
    val pageDesignOverrides: Map<Int, PageDesignOverride> = emptyMap(),
) {
    fun effectiveForPage(pageIndex: Int): PageSetup {
        val ov = pageDesignOverrides[pageIndex] ?: return this
        return copy(
            pageColorArgb = ov.pageColorArgb ?: pageColorArgb,
            stationery = ov.stationery ?: stationery,
            pageBorderStyle = ov.pageBorderStyle ?: pageBorderStyle,
            pageBorderColorArgb = ov.pageBorderColorArgb ?: pageBorderColorArgb,
            pageBorderWidthPt = ov.pageBorderWidthPt ?: pageBorderWidthPt,
            watermarkText = ov.watermarkText ?: watermarkText,
            showGridlines = ov.showGridlines ?: showGridlines,
        )
    }

    fun headerForPage(pageNumber1Based: Int): String =
        if (differentOddEvenHeaders && pageNumber1Based % 2 == 0) evenHeaderText.ifBlank { headerText }
        else headerText

    fun footerForPage(pageNumber1Based: Int): String =
        if (differentOddEvenHeaders && pageNumber1Based % 2 == 0) evenFooterText.ifBlank { footerText }
        else footerText

    fun effLeftPtForPage(pageNumber1Based: Int): Float {
        val base = if (mirrorMargins && pageNumber1Based % 2 == 0) effRightPt() else effLeftPt()
        return if (gutterPosition == "LEFT" && mirrorMargins && pageNumber1Based % 2 == 0) base - gutterPt.coerceIn(0f, 72f) else base
    }

    fun effRightPtForPage(pageNumber1Based: Int): Float {
        val base = if (mirrorMargins && pageNumber1Based % 2 == 0) effLeftPt() else effRightPt()
        return if (gutterPosition == "LEFT" && mirrorMargins && pageNumber1Based % 2 == 0) base + gutterPt.coerceIn(0f, 72f) else base
    }

    fun effWidthPt(): Int {
        val base = if (useCustomSize) customWidthPt.coerceIn(280, 1200) else pageSize.widthPt
        val other = if (useCustomSize) customHeightPt.coerceIn(320, 1600) else pageSize.heightPt
        return if (orientation == PageOrientation.LANDSCAPE) other else base
    }
    fun effHeightPt(): Int {
        val base = if (useCustomSize) customWidthPt.coerceIn(280, 1200) else pageSize.widthPt
        val other = if (useCustomSize) customHeightPt.coerceIn(320, 1600) else pageSize.heightPt
        return if (orientation == PageOrientation.LANDSCAPE) base else other
    }
    fun effTopPt(): Float {
        val base = if (useCustomMargins) marginTopPt.coerceIn(14f, 180f) else margins.pt
        return base + if (gutterPosition == "TOP") gutterPt.coerceIn(0f, 72f) else 0f
    }
    fun effBottomPt(): Float = if (useCustomMargins) marginBottomPt.coerceIn(14f, 180f) else margins.pt
    fun effLeftPt(): Float {
        val base = if (useCustomMargins) marginLeftPt.coerceIn(14f, 180f) else margins.pt
        return base + if (gutterPosition == "LEFT") gutterPt.coerceIn(0f, 72f) else 0f
    }
    fun effRightPt(): Float = if (useCustomMargins) marginRightPt.coerceIn(14f, 180f) else margins.pt
}

data class DocComment(
    val id: String = UUID.randomUUID().toString(),
    val blockId: String,
    val author: String = "You",
    val text: String,
    val timestamp: Long = System.currentTimeMillis(),
    val resolved: Boolean = false,
)

data class WordDocument(
    val id: String = UUID.randomUUID().toString(),
    val title: String = "Untitled",
    val blocks: List<DocBlock> = listOf(DocBlock.Paragraph()),
    val pageSetup: PageSetup = PageSetup(),
    val comments: List<DocComment> = emptyList(),
    val footnotes: List<FootnoteItem> = emptyList(),
    val bookmarks: List<BookmarkItem> = emptyList(),
    val overlays: List<PageOverlayItem> = emptyList(),
    val inkStrokes: List<InkStroke> = emptyList(),
    val sourcePdfFile: String? = null,
    val pdfPageTransforms: List<PdfPageTransform> = emptyList(),
    val trackChangesEnabled: Boolean = false,
    val markedAsFinal: Boolean = false,
    val wordGoal: Int = 0,
    val pinHash: String? = null,
    val metadata: DocumentMetadata = DocumentMetadata(),
    val scratchpadNotes: String = "",
    val defaultEquationVariant: EquationVariant = EquationVariant.TEXTBOOK_LATEX,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
)

data class DocumentStats(
    val words: Int = 0,
    val characters: Int = 0,
    val charactersNoSpaces: Int = 0,
    val paragraphs: Int = 0,
    val sentences: Int = 0,
    val lines: Int = 0,
    val uniqueWords: Int = 0,
    val avgSentenceLength: Float = 0f,
    val readabilityScore: Int = 0,
    val topKeywords: List<Pair<String, Int>> = emptyList(),
    val tables: Int = 0,
    val images: Int = 0,
    val charts: Int = 0,
    val estimatedPages: Int = 1,
    val readingMinutes: Int = 1,
    val speakingMinutes: Int = 1,
)

data class ProofIssue(
    val blockId: String,
    val snippet: String,
    val kind: String,
)

data class FindMatch(
    val blockId: String,
    val blockIndex: Int,
    val start: Int,
    val end: Int,
)

data class DiffLine(
    val kind: DiffKind,
    val text: String,
)

enum class DiffKind { SAME, ADDED, REMOVED }

enum class TemplateKind(val title: String) {
    BLANK("Blank Page"),
}
