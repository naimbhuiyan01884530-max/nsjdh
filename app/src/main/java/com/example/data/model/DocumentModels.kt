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
}

enum class RibbonTab(val label: String) {
    HOME("Home"),
    INSERT("Insert"),
    LAYOUT("Layout"),
    REVIEW("Review"),
    VIEW("View"),
}

enum class EditorViewMode(val label: String) {
    MOBILE("Mobile"),
    PRINT("Print Layout"),
    READING("Reading"),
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

enum class DocAlign {
    LEFT,
    CENTER,
    RIGHT,
    JUSTIFY,
}

enum class PageSizePreset(val label: String, val widthPt: Int, val heightPt: Int) {
    A4("A4", 595, 842),
    LETTER("Letter", 612, 792),
    LEGAL("Legal", 612, 1008),
    A5("A5", 420, 595),
}

enum class PageOrientation(val label: String) {
    PORTRAIT("Portrait"),
    LANDSCAPE("Landscape"),
}

enum class PageMarginsPreset(val label: String, val pt: Float) {
    NARROW("Narrow", 36f),
    MODERATE("Moderate", 54f),
    NORMAL("Normal", 72f),
    WIDE("Wide", 90f),
}

enum class TableStylePreset(val label: String) {
    CLASSIC("Classic"),
    BLUE_HEADER("Blue Header"),
    MINIMAL("Minimal"),
    STRIPED("Striped"),
}

enum class DividerStyle {
    SOLID,
    DASHED,
    THICK,
}

data class InlineStyle(
    val bold: Boolean = false,
    val italic: Boolean = false,
    val underline: Boolean = false,
    val strikethrough: Boolean = false,
    val superscript: Boolean = false,
    val subscript: Boolean = false,
    val colorArgb: Int? = null,
    val highlightArgb: Int? = null,
    val fontFamily: String? = null,
    val fontSizeSp: Float? = null,
    val linkUrl: String? = null,
) {
    fun isEmpty(): Boolean =
        !bold && !italic && !underline && !strikethrough &&
            !superscript && !subscript &&
            colorArgb == null && highlightArgb == null &&
            fontFamily == null && fontSizeSp == null && linkUrl == null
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
        val isChecked: Boolean = false,
        val indentLevel: Int = 0,
        val lineSpacingMultiplier: Float = 1.35f,
        val spaceAfterDp: Float = 6f,
        val defaultFontFamily: String = "Inter",
        val defaultFontSizeSp: Float = 14f,
        val shadingColorArgb: Int? = null,
    ) : DocBlock()

    data class Table(
        override val id: String = UUID.randomUUID().toString(),
        val rows: List<List<TableCellData>>,
        val hasHeaderRow: Boolean = true,
        val stylePreset: TableStylePreset = TableStylePreset.BLUE_HEADER,
    ) : DocBlock()

    data class Image(
        override val id: String = UUID.randomUUID().toString(),
        val fileName: String,
        val caption: String = "",
        val widthFraction: Float = 0.9f,
        val align: DocAlign = DocAlign.CENTER,
        val isDrawing: Boolean = false,
    ) : DocBlock()

    data class Divider(
        override val id: String = UUID.randomUUID().toString(),
        val style: DividerStyle = DividerStyle.SOLID,
    ) : DocBlock()

    data class PageBreak(
        override val id: String = UUID.randomUUID().toString(),
    ) : DocBlock()
}

data class PageSetup(
    val pageSize: PageSizePreset = PageSizePreset.A4,
    val orientation: PageOrientation = PageOrientation.PORTRAIT,
    val margins: PageMarginsPreset = PageMarginsPreset.NORMAL,
    val pageColorArgb: Int? = null, // null follows active app theme paper color
    val headerText: String = "",
    val footerText: String = "",
    val showPageNumbers: Boolean = true,
    val watermarkText: String = "",
    val showRuler: Boolean = false,
    val twoColumnHint: Boolean = false,
)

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
    val trackChangesEnabled: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
)

data class DocumentStats(
    val words: Int = 0,
    val characters: Int = 0,
    val charactersNoSpaces: Int = 0,
    val paragraphs: Int = 0,
    val sentences: Int = 0,
    val tables: Int = 0,
    val images: Int = 0,
    val estimatedPages: Int = 1,
    val readingMinutes: Int = 1,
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

enum class TemplateKind(val title: String) {
    BLANK("Blank"),
    LETTER("Letter"),
    RESUME("Resume"),
    MEETING_NOTES("Meeting"),
    REPORT("Report"),
    INVOICE("Invoice"),
    ESSAY("Essay"),
    CHECKLIST("Checklist"),
}
