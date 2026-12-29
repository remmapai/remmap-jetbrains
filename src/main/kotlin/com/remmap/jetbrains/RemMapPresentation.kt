package com.remmap.jetbrains

import com.intellij.lang.annotation.HighlightSeverity
import com.intellij.openapi.util.TextRange
import com.intellij.openapi.editor.Document
import com.intellij.xml.util.XmlStringUtil

object RemMapPresentation {
    /** critical and high are errors, medium is a warning, low and info are weak warnings. */
    fun severity(s: String): HighlightSeverity = when (s.lowercase()) {
        "critical", "high" -> HighlightSeverity.ERROR
        "medium" -> HighlightSeverity.WARNING
        else -> HighlightSeverity.WEAK_WARNING
    }

    fun lineRange(document: Document, line: Int?, evidence: String?): TextRange {
        if (document.lineCount == 0) return TextRange(0, document.textLength)
        val idx = ((line ?: 1) - 1).coerceIn(0, document.lineCount - 1)
        val start = document.getLineStartOffset(idx)
        val end = document.getLineEndOffset(idx)
        val text = document.charsSequence.subSequence(start, end).toString()
        val ev = evidence?.trim().orEmpty()
        if (ev.isNotEmpty() && !ev.contains('\n')) {
            val at = text.indexOf(ev)
            if (at >= 0) return TextRange(start + at, start + at + ev.length)
        }
        var s = start
        while (s < end && document.charsSequence[s].isWhitespace()) s++
        var e = end
        while (e > s && document.charsSequence[e - 1].isWhitespace()) e--
        if (s >= e) {
            // Empty line: highlight one character if possible so the annotation is visible.
            return if (end < document.textLength) TextRange(start, end + 1) else TextRange(start, end)
        }
        return TextRange(s, e)
    }

    private fun esc(s: String) = XmlStringUtil.escapeString(s)

    fun tooltip(f: RemMapFinding): String {
        val sb = StringBuilder("<html><body>")
        sb.append("<b>RemMap ${esc(f.ruleId)}</b>")
        if (f.title.isNotBlank()) sb.append(": ${esc(f.title)}")
        sb.append(" <i>(${esc(f.severity)})</i>")
        if (f.message.isNotBlank()) sb.append("<br/>${esc(f.message)}")
        if (!f.remediation.isNullOrBlank()) sb.append("<br/><br/><b>Remediation:</b> ${esc(f.remediation!!)}")
        val maps = mutableListOf<String>()
        if (f.owaspAgentic.isNotEmpty()) maps += "OWASP Agentic " + f.owaspAgentic.joinToString(", ")
        if (f.owaspMcp.isNotEmpty()) maps += "OWASP MCP " + f.owaspMcp.joinToString(", ")
        if (f.mitreAtlas.isNotEmpty()) maps += "MITRE ATLAS " + f.mitreAtlas.joinToString(", ")
        if (f.cwe.isNotEmpty()) maps += f.cwe.joinToString(", ")
        if (maps.isNotEmpty()) sb.append("<br/><br/>${esc(maps.joinToString(" | "))}")
        if (!f.helpUri.isNullOrBlank()) sb.append("<br/><a href=\"${esc(f.helpUri!!)}\">${esc(f.helpUri!!)}</a>")
        sb.append("</body></html>")
        return sb.toString()
    }

    fun description(f: RemMapFinding): String {
        val head = "RemMap ${f.ruleId}" + if (f.title.isNotBlank()) ": ${f.title}" else ""
        return if (f.message.isNotBlank()) "$head. ${f.message}" else head
    }
}
