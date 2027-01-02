package com.example.data.util

import com.example.data.model.DocBlock
import com.example.data.model.PageSetup
import com.example.data.model.PageSizePreset
import com.example.data.model.TemplateKind
import com.example.data.model.WordDocument

object DocumentTemplates {

    fun create(
        kind: TemplateKind = TemplateKind.BLANK,
        defaultFont: String = "Inter",
        defaultPageSize: PageSizePreset = PageSizePreset.A4,
        customPageSetup: PageSetup? = null,
    ): WordDocument {
        val setup = customPageSetup ?: PageSetup(pageSize = defaultPageSize)
        return WordDocument(
            title = "Untitled",
            pageSetup = setup,
            blocks = listOf(DocBlock.Paragraph(defaultFontFamily = defaultFont)),
        )
    }
}
