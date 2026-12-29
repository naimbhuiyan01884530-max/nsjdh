package com.example.data.util

import com.example.data.model.DividerStyle
import com.example.data.model.DocAlign
import com.example.data.model.DocBlock
import com.example.data.model.InlineStyle
import com.example.data.model.ListType
import com.example.data.model.PageSetup
import com.example.data.model.PageSizePreset
import com.example.data.model.ParagraphKind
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
    ): WordDocument {
        val setup = PageSetup(pageSize = defaultPageSize)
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
                    p("Address Line • Phone • Email", ParagraphKind.SUBTITLE, defaultFont),
                    DocBlock.Divider(style = DividerStyle.SOLID),
                    p("Date: ", ParagraphKind.NORMAL, defaultFont),
                    p("Recipient Name\nOrganization\nAddress", ParagraphKind.NORMAL, defaultFont),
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
                    p("City, Country  •  email@example.com  •  +00 000 000 0000", ParagraphKind.SUBTITLE, defaultFont, align = DocAlign.CENTER),
                    DocBlock.Divider(style = DividerStyle.THICK),
                    p("Summary", ParagraphKind.HEADING_2, defaultFont),
                    p("Brief overview of experience, strengths, and career focus.", ParagraphKind.NORMAL, defaultFont),
                    p("Experience", ParagraphKind.HEADING_2, defaultFont),
                    p("Job Title — Company", ParagraphKind.HEADING_3, defaultFont),
                    p("Key achievement or responsibility", ParagraphKind.NORMAL, defaultFont, listType = ListType.BULLET),
                    p("Measured result or project delivered", ParagraphKind.NORMAL, defaultFont, listType = ListType.BULLET),
                    p("Education", ParagraphKind.HEADING_2, defaultFont),
                    p("Degree — Institution (Year)", ParagraphKind.NORMAL, defaultFont),
                    p("Skills", ParagraphKind.HEADING_2, defaultFont),
                    DocBlock.Table(
                        rows = listOf(
                            listOf(TableCellData("Core", true), TableCellData("Tools", true), TableCellData("Languages", true)),
                            listOf(TableCellData("Skill 1"), TableCellData("Tool 1"), TableCellData("English")),
                            listOf(TableCellData("Skill 2"), TableCellData("Tool 2"), TableCellData("Bengali")),
                        ),
                        stylePreset = TableStylePreset.MINIMAL,
                    ),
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
                            listOf(TableCellData("Location", true), TableCellData("")),
                        ),
                        hasHeaderRow = false,
                        stylePreset = TableStylePreset.CLASSIC,
                    ),
                    p("Agenda", ParagraphKind.HEADING_2, defaultFont),
                    p("Topic 1", ParagraphKind.NORMAL, defaultFont, listType = ListType.NUMBERED),
                    p("Topic 2", ParagraphKind.NORMAL, defaultFont, listType = ListType.NUMBERED),
                    p("Decisions", ParagraphKind.HEADING_2, defaultFont),
                    p("Summary of agreed decisions", ParagraphKind.NORMAL, defaultFont, listType = ListType.BULLET),
                    p("Action Items", ParagraphKind.HEADING_2, defaultFont),
                    p("Assign owner and due date", ParagraphKind.NORMAL, defaultFont, listType = ListType.CHECKLIST),
                    p("Follow-up meeting scheduled", ParagraphKind.NORMAL, defaultFont, listType = ListType.CHECKLIST),
                ),
            )

            TemplateKind.REPORT -> WordDocument(
                title = "Report",
                pageSetup = setup.copy(headerText = "Report", showPageNumbers = true),
                blocks = listOf(
                    p("Report Title", ParagraphKind.TITLE, defaultFont),
                    p("Subtitle  •  Author  •  Date", ParagraphKind.SUBTITLE, defaultFont),
                    DocBlock.Divider(style = DividerStyle.SOLID),
                    p("1. Executive Summary", ParagraphKind.HEADING_1, defaultFont),
                    p("Concise summary of findings and recommendations.", ParagraphKind.NORMAL, defaultFont),
                    p("2. Key Findings", ParagraphKind.HEADING_1, defaultFont),
                    DocBlock.Table(
                        rows = listOf(
                            listOf(TableCellData("Metric", true), TableCellData("Current", true), TableCellData("Target", true)),
                            listOf(TableCellData("Item A"), TableCellData("—"), TableCellData("—")),
                            listOf(TableCellData("Item B"), TableCellData("—"), TableCellData("—")),
                        ),
                        stylePreset = TableStylePreset.BLUE_HEADER,
                    ),
                    p("3. Conclusion", ParagraphKind.HEADING_1, defaultFont),
                    p("Next steps and closing notes.", ParagraphKind.NORMAL, defaultFont),
                ),
            )

            TemplateKind.INVOICE -> WordDocument(
                title = "Invoice",
                pageSetup = setup.copy(showPageNumbers = false),
                blocks = listOf(
                    p("INVOICE", ParagraphKind.TITLE, defaultFont),
                    DocBlock.Table(
                        rows = listOf(
                            listOf(TableCellData("From", true), TableCellData("Bill To", true)),
                            listOf(TableCellData("Business Name\nAddress"), TableCellData("Client Name\nAddress")),
                        ),
                        stylePreset = TableStylePreset.MINIMAL,
                    ),
                    DocBlock.Table(
                        rows = listOf(
                            listOf(TableCellData("Invoice #", true), TableCellData("Date", true), TableCellData("Due Date", true)),
                            listOf(TableCellData("001"), TableCellData("—"), TableCellData("—")),
                        ),
                        stylePreset = TableStylePreset.CLASSIC,
                    ),
                    DocBlock.Table(
                        rows = listOf(
                            listOf(TableCellData("Description", true), TableCellData("Qty", true), TableCellData("Rate", true), TableCellData("Amount", true)),
                            listOf(TableCellData("Service"), TableCellData("1"), TableCellData("0.00"), TableCellData("0.00")),
                            listOf(TableCellData("Total", true), TableCellData(""), TableCellData(""), TableCellData("0.00", true, DocAlign.RIGHT)),
                        ),
                        stylePreset = TableStylePreset.BLUE_HEADER,
                    ),
                    p("Payment Terms", ParagraphKind.CALLOUT, defaultFont),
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
                    p("References", ParagraphKind.HEADING_2, defaultFont),
                    p("1. ", ParagraphKind.NORMAL, defaultFont),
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
        text = text,
        kind = kind,
        align = align,
        listType = listType,
        lineSpacingMultiplier = lineSpacing,
        spaceAfterDp = spaceAfter,
        defaultFontFamily = if (kind == ParagraphKind.CODE) "JetBrains Mono" else font,
        defaultFontSizeSp = kind.defaultSizeSp,
        spans = if (kind.isBoldDefault && text.isNotEmpty()) {
            listOf(TextSpanRange(0, text.length, InlineStyle(bold = true)))
        } else emptyList(),
    )
}
