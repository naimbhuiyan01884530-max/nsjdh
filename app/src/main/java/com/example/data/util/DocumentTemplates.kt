package com.example.data.util

import com.example.data.model.ChartSeries
import com.example.data.model.ChartType
import com.example.data.model.CitationStyle
import com.example.data.model.CoverStyle
import com.example.data.model.DividerStyle
import com.example.data.model.DocAlign
import com.example.data.model.DocBlock
import com.example.data.model.InlineStyle
import com.example.data.model.ListType
import com.example.data.model.PageBorderStyle
import com.example.data.model.PageOrientation
import com.example.data.model.PageSetup
import com.example.data.model.PageSizePreset
import com.example.data.model.ParagraphKind
import com.example.data.model.TableBorderStyle
import com.example.data.model.TableCellData
import com.example.data.model.TableStylePreset
import com.example.data.model.TemplateKind
import com.example.data.model.TextSpanRange
import com.example.data.model.WordDocument

object DocumentTemplates {

    fun create(
        kind: TemplateKind,
        defaultFont: String = "Inter",
        defaultPageSize: PageSizePreset = PageSizePreset.A4,
        customPageSetup: PageSetup? = null,
    ): WordDocument {
        val setup = customPageSetup ?: PageSetup(pageSize = defaultPageSize)
        return when (kind) {
            TemplateKind.BLANK -> WordDocument(
                title = "Untitled",
                pageSetup = setup,
                blocks = listOf(DocBlock.Paragraph(defaultFontFamily = defaultFont)),
            )

            TemplateKind.LETTER -> WordDocument(
                title = "Letter",
                pageSetup = setup,
                blocks = listOf(
                    p("Your Name", ParagraphKind.HEADING_1, defaultFont),
                    p("Address  •  Phone  •  Email", ParagraphKind.SUBTITLE, defaultFont),
                    DocBlock.Divider(style = DividerStyle.SOLID),
                    p("Date: ", ParagraphKind.NORMAL, defaultFont),
                    p("Recipient\nOrganization\nAddress", ParagraphKind.NORMAL, defaultFont),
                    p("Dear Recipient,", ParagraphKind.NORMAL, defaultFont, spaceAfter = 10f),
                    p("", ParagraphKind.NORMAL, defaultFont, spaceAfter = 10f),
                    p("Sincerely,\n\nYour Name", ParagraphKind.NORMAL, defaultFont),
                ),
            )

            TemplateKind.RESUME -> WordDocument(
                title = "Resume",
                pageSetup = setup.copy(showPageNumbers = false),
                blocks = listOf(
                    p("Full Name", ParagraphKind.TITLE, defaultFont, align = DocAlign.CENTER),
                    p("City  •  email@example.com  •  +00 000 000 0000", ParagraphKind.SUBTITLE, defaultFont, align = DocAlign.CENTER),
                    DocBlock.Divider(style = DividerStyle.THICK),
                    p("Summary", ParagraphKind.HEADING_2, defaultFont),
                    p("Key strengths and career focus.", ParagraphKind.NORMAL, defaultFont),
                    p("Experience", ParagraphKind.HEADING_2, defaultFont),
                    p("Role — Company", ParagraphKind.HEADING_3, defaultFont),
                    p("Key responsibility", ParagraphKind.NORMAL, defaultFont, listType = ListType.BULLET),
                    p("Education", ParagraphKind.HEADING_2, defaultFont),
                    p("Degree — Institution", ParagraphKind.NORMAL, defaultFont),
                ),
            )

            TemplateKind.MEETING_NOTES -> WordDocument(
                title = "Meeting Notes",
                pageSetup = setup,
                blocks = listOf(
                    p("Meeting Notes", ParagraphKind.TITLE, defaultFont),
                    DocBlock.Table(
                        rows = listOf(
                            listOf(TableCellData("Date", true), TableCellData("")),
                            listOf(TableCellData("Attendees", true), TableCellData("")),
                        ),
                        hasHeaderRow = false,
                        stylePreset = TableStylePreset.CLASSIC,
                    ),
                    p("Agenda", ParagraphKind.HEADING_2, defaultFont),
                    p("Topic 1", ParagraphKind.NORMAL, defaultFont, listType = ListType.NUMBERED),
                    p("Action Items", ParagraphKind.HEADING_2, defaultFont),
                    p("Task", ParagraphKind.NORMAL, defaultFont, listType = ListType.CHECKLIST),
                ),
            )

            TemplateKind.REPORT -> WordDocument(
                title = "Report",
                pageSetup = setup.copy(headerText = "Report", showPageNumbers = true),
                blocks = listOf(
                    DocBlock.CoverPage(style = CoverStyle.CORPORATE, title = "Annual Report", subtitle = "Summary", author = "Author"),
                    DocBlock.PageBreak(),
                    DocBlock.TableOfContents(),
                    DocBlock.PageBreak(),
                    p("1. Overview", ParagraphKind.HEADING_1, defaultFont),
                    p("Key findings.", ParagraphKind.NORMAL, defaultFont),
                    DocBlock.Chart(
                        chartType = ChartType.BAR,
                        title = "Performance",
                        labels = listOf("Q1", "Q2", "Q3", "Q4"),
                        series = listOf(ChartSeries("Actual", listOf(35f, 52f, 48f, 70f), 0xFF2B579A.toInt())),
                    ),
                ),
            )

            TemplateKind.INVOICE -> WordDocument(
                title = "Invoice",
                pageSetup = setup.copy(showPageNumbers = false),
                blocks = listOf(
                    p("INVOICE", ParagraphKind.TITLE, defaultFont),
                    DocBlock.Table(
                        rows = listOf(
                            listOf(TableCellData("Item", true), TableCellData("Qty", true), TableCellData("Amount", true)),
                            listOf(TableCellData("Service"), TableCellData("1"), TableCellData("100")),
                            listOf(TableCellData("Total", true), TableCellData(""), TableCellData("=SUM()", true)),
                        ),
                        stylePreset = TableStylePreset.BLUE_HEADER,
                    ),
                    DocBlock.CodeBlockQr(payload = "INV-001", isQr = true, caption = "INV-001"),
                ),
            )

            TemplateKind.ESSAY -> WordDocument(
                title = "Essay",
                pageSetup = setup.copy(showPageNumbers = true),
                blocks = listOf(
                    p("Essay Title", ParagraphKind.TITLE, defaultFont, align = DocAlign.CENTER),
                    p("Author Name", ParagraphKind.SUBTITLE, defaultFont, align = DocAlign.CENTER),
                    p("Introduction", ParagraphKind.HEADING_2, defaultFont),
                    p("", ParagraphKind.NORMAL, defaultFont, lineSpacing = 1.6f),
                    p("Body", ParagraphKind.HEADING_2, defaultFont),
                    p("", ParagraphKind.NORMAL, defaultFont, lineSpacing = 1.6f),
                    p("Conclusion", ParagraphKind.HEADING_2, defaultFont),
                    p("", ParagraphKind.NORMAL, defaultFont, lineSpacing = 1.6f),
                ),
            )

            TemplateKind.CHECKLIST -> WordDocument(
                title = "Checklist",
                pageSetup = setup.copy(showPageNumbers = false),
                blocks = listOf(
                    p("Checklist", ParagraphKind.TITLE, defaultFont),
                    p("Task 1", ParagraphKind.NORMAL, defaultFont, listType = ListType.CHECKLIST),
                    p("Task 2", ParagraphKind.NORMAL, defaultFont, listType = ListType.CHECKLIST),
                    p("Task 3", ParagraphKind.NORMAL, defaultFont, listType = ListType.CHECKLIST),
                ),
            )

            TemplateKind.CONTRACT -> WordDocument(
                title = "Agreement",
                pageSetup = setup.copy(showPageNumbers = true, showLineNumbers = true),
                blocks = listOf(
                    p("SERVICE AGREEMENT", ParagraphKind.TITLE, defaultFont, align = DocAlign.CENTER),
                    p("1. Scope", ParagraphKind.HEADING_2, defaultFont),
                    p("Parties agree to the terms listed below.", ParagraphKind.NORMAL, defaultFont),
                    p("2. Payment Terms", ParagraphKind.HEADING_2, defaultFont),
                    p("Payment schedule and obligations.", ParagraphKind.NORMAL, defaultFont),
                    DocBlock.Divider(style = DividerStyle.SOLID),
                    DocBlock.Table(
                        rows = listOf(
                            listOf(TableCellData("Party A", true), TableCellData("Party B", true)),
                            listOf(TableCellData("Signature:\nDate:"), TableCellData("Signature:\nDate:")),
                        ),
                        stylePreset = TableStylePreset.MINIMAL,
                    ),
                ),
            )

            TemplateKind.LESSON_PLAN -> WordDocument(
                title = "Lesson Plan",
                pageSetup = setup,
                blocks = listOf(
                    p("Lesson Plan", ParagraphKind.TITLE, defaultFont),
                    DocBlock.Table(
                        rows = listOf(
                            listOf(TableCellData("Subject", true), TableCellData("Grade", true), TableCellData("Duration", true)),
                            listOf(TableCellData(""), TableCellData(""), TableCellData("45 min")),
                        ),
                        stylePreset = TableStylePreset.STRIPED,
                    ),
                    p("Objectives", ParagraphKind.HEADING_2, defaultFont),
                    p("Objective 1", ParagraphKind.NORMAL, defaultFont, listType = ListType.BULLET),
                    p("Activities", ParagraphKind.HEADING_2, defaultFont),
                    p("Step 1", ParagraphKind.NORMAL, defaultFont, listType = ListType.NUMBERED),
                ),
            )

            TemplateKind.RESEARCH_PAPER -> WordDocument(
                title = "Research Paper",
                pageSetup = setup.copy(showPageNumbers = true, columns = 1),
                blocks = listOf(
                    DocBlock.CoverPage(style = CoverStyle.ACADEMIC, title = "Paper Title", subtitle = "Abstract", author = "Author"),
                    DocBlock.PageBreak(),
                    DocBlock.TableOfContents(),
                    DocBlock.PageBreak(),
                    p("1. Introduction", ParagraphKind.HEADING_1, defaultFont),
                    p("", ParagraphKind.NORMAL, defaultFont),
                    p("2. Methodology", ParagraphKind.HEADING_1, defaultFont),
                    DocBlock.Equation(formula = "f(x) = \\sum_{i=1}^{N} (x_i - \\mu)^2 / N", label = ""),
                    p("3. Results", ParagraphKind.HEADING_1, defaultFont),
                    DocBlock.ListOfFigures(),
                    DocBlock.Bibliography(style = CitationStyle.APA),
                ),
            )

            TemplateKind.CERTIFICATE -> WordDocument(
                title = "Certificate of Achievement",
                pageSetup = setup.copy(
                    orientation = PageOrientation.LANDSCAPE,
                    showPageNumbers = false,
                    pageBorderStyle = PageBorderStyle.DOUBLE,
                    pageBorderWidthPt = 3f,
                ),
                blocks = listOf(
                    p("CERTIFICATE OF ACHIEVEMENT", ParagraphKind.TITLE, defaultFont, align = DocAlign.CENTER, spaceAfter = 14f),
                    p("This certifies that", ParagraphKind.SUBTITLE, defaultFont, align = DocAlign.CENTER, spaceAfter = 10f),
                    p("[Recipient Full Name]", ParagraphKind.HEADING_1, defaultFont, align = DocAlign.CENTER, spaceAfter = 14f),
                    p("has successfully completed the program with distinction and demonstrated outstanding dedication.", ParagraphKind.NORMAL, defaultFont, align = DocAlign.CENTER, spaceAfter = 28f),
                    DocBlock.Table(
                        rows = listOf(
                            listOf(TableCellData("_______________________", align = DocAlign.CENTER), TableCellData("_______________________", align = DocAlign.CENTER)),
                            listOf(TableCellData("Authorized Signature", bold = true, align = DocAlign.CENTER), TableCellData("Date", bold = true, align = DocAlign.CENTER)),
                        ),
                        hasHeaderRow = false,
                        borderStyle = TableBorderStyle.NONE,
                    ),
                ),
            )
        }
    }

    private fun p(
        text: String,
        kind: ParagraphKind,
        font: String,
        align: DocAlign = DocAlign.LEFT,
        listType: ListType = ListType.NONE,
        lineSpacing: Float = 1.35f,
        spaceAfter: Float = 6f,
    ): DocBlock.Paragraph = DocBlock.Paragraph(
        text = text, kind = kind, align = align, listType = listType,
        lineSpacingMultiplier = lineSpacing, spaceAfterDp = spaceAfter,
        defaultFontFamily = if (kind == ParagraphKind.CODE) "JetBrains Mono" else font,
        defaultFontSizeSp = kind.defaultSizeSp,
        spans = if (kind.isBoldDefault && text.isNotEmpty()) listOf(TextSpanRange(0, text.length, InlineStyle(bold = true))) else emptyList(),
    )
}
