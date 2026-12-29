package com.remmap.jetbrains

import com.intellij.lang.annotation.AnnotationHolder
import com.intellij.lang.annotation.ExternalAnnotator
import com.intellij.openapi.editor.Document
import com.intellij.openapi.util.TextRange
import com.intellij.psi.PsiFile

/**
 * Runs the remmap CLI on the current editor text (including unsaved edits) and shows
 * each finding as an editor annotation. Results also feed the RemMap tool window.
 */
class RemMapExternalAnnotator : ExternalAnnotator<RemMapExternalAnnotator.Info, RemMapExternalAnnotator.Result>() {
    data class Info(val path: String, val text: String, val basePath: String?, val project: com.intellij.openapi.project.Project)
    data class Result(val path: String, val findings: List<RemMapFinding>, val missingCli: Boolean, val error: String?)

    override fun collectInformation(file: PsiFile): Info? {
        if (!RemMapSettings.getInstance().state.enable) return null
        val project = file.project
        if (project.isDefault) return null
        val vf = file.virtualFile ?: return null
        if (!vf.isInLocalFileSystem || vf.fileType.isBinary) return null
        if (vf.length > 2_000_000) return null
        val text = file.viewProvider.document?.text ?: file.text
        return Info(vf.path, text, project.basePath, project)
    }

    override fun doAnnotate(info: Info): Result {
        val cli = RemMapScanner.resolveCli()
            ?: return Result(info.path, emptyList(), missingCli = true, error = null)
        return try {
            Result(info.path, RemMapScanner.scanText(cli, info.text, info.path, info.basePath), false, null)
        } catch (e: CliNotFoundException) {
            Result(info.path, emptyList(), true, null)
        } catch (e: Exception) {
            Result(info.path, emptyList(), false, e.message ?: "remmap scan failed")
        }
    }

    override fun apply(file: PsiFile, annotationResult: Result, holder: AnnotationHolder) {
        val project = file.project
        val service = RemMapFindingsService.getInstance(project)
        if (annotationResult.missingCli) {
            RemMapScanner.notifyMissingCli(project)
            return
        }
        if (annotationResult.error != null) {
            service.setStatus("RemMap: ${annotationResult.error}")
            return
        }
        val document: Document = file.viewProvider.document ?: return
        for (f in annotationResult.findings) {
            val range: TextRange = RemMapPresentation.lineRange(document, f.line, f.evidence)
            if (range.isEmpty && document.textLength == 0) continue
            holder.newAnnotation(RemMapPresentation.severity(f.severity), RemMapPresentation.description(f))
                .range(range)
                .tooltip(RemMapPresentation.tooltip(f))
                .create()
        }
        service.putFile(annotationResult.path, annotationResult.findings)
    }
}
