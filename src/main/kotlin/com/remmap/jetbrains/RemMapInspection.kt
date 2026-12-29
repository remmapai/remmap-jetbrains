package com.remmap.jetbrains

import com.intellij.codeInspection.InspectionManager
import com.intellij.codeInspection.LocalInspectionTool
import com.intellij.codeInspection.ProblemDescriptor
import com.intellij.codeInspection.ProblemHighlightType
import com.intellij.lang.annotation.HighlightSeverity
import com.intellij.psi.PsiFile

/**
 * Batch inspection (Code | Inspect Code) that reports remmap findings for each file.
 * On the fly, the external annotator already shows the same findings, so this inspection
 * only reports during batch runs to avoid duplicate highlights.
 */
class RemMapInspection : LocalInspectionTool() {
    override fun checkFile(file: PsiFile, manager: InspectionManager, isOnTheFly: Boolean): Array<ProblemDescriptor>? {
        if (isOnTheFly) return null
        if (!RemMapSettings.getInstance().state.enable) return null
        val vf = file.virtualFile ?: return null
        if (!vf.isInLocalFileSystem || vf.fileType.isBinary) return null
        val cli = RemMapScanner.resolveCli() ?: return null
        val project = file.project
        val findings = try {
            RemMapScanner.scanText(cli, file.text, vf.path, project.basePath)
        } catch (e: Exception) {
            return null
        }
        if (findings.isEmpty()) return null
        val document = file.viewProvider.document
        val problems = mutableListOf<ProblemDescriptor>()
        for (f in findings) {
            val type = when (RemMapPresentation.severity(f.severity)) {
                HighlightSeverity.ERROR -> ProblemHighlightType.GENERIC_ERROR
                HighlightSeverity.WARNING -> ProblemHighlightType.GENERIC_ERROR_OR_WARNING
                else -> ProblemHighlightType.WEAK_WARNING
            }
            val line = ((f.line ?: 1) - 1).coerceAtLeast(0)
            val element = if (document != null && document.lineCount > 0) {
                val offset = document.getLineStartOffset(line.coerceAtMost(document.lineCount - 1))
                file.findElementAt(offset) ?: file
            } else file
            problems += manager.createProblemDescriptor(element, RemMapPresentation.description(f), null as com.intellij.codeInspection.LocalQuickFix?, type, true)
        }
        return problems.toTypedArray()
    }
}
