package com.remmap.jetbrains

import com.intellij.openapi.actionSystem.ActionUpdateThread
import com.intellij.openapi.actionSystem.AnAction
import com.intellij.openapi.actionSystem.AnActionEvent
import com.intellij.openapi.actionSystem.CommonDataKeys
import com.intellij.openapi.application.ApplicationManager
import com.intellij.openapi.progress.ProgressIndicator
import com.intellij.openapi.progress.Task
import com.intellij.openapi.project.DumbAware
import com.intellij.openapi.project.Project
import com.intellij.openapi.fileEditor.FileEditorManager
import com.intellij.psi.PsiManager
import com.intellij.openapi.wm.ToolWindowManager
import com.intellij.codeInsight.daemon.DaemonCodeAnalyzer

private fun showToolWindow(project: Project) {
    ToolWindowManager.getInstance(project).getToolWindow("RemMap")?.show()
}

private fun refreshHighlights(project: Project) {
    ApplicationManager.getApplication().invokeLater {
        if (project.isDisposed) return@invokeLater
        val daemon = DaemonCodeAnalyzer.getInstance(project)
        val psiManager = PsiManager.getInstance(project)
        for (vf in FileEditorManager.getInstance(project).openFiles) {
            psiManager.findFile(vf)?.let { daemon.restart(it) }
        }
    }
}

class ScanProjectAction : AnAction(), DumbAware {
    override fun getActionUpdateThread(): ActionUpdateThread = ActionUpdateThread.BGT
    override fun update(e: AnActionEvent) { e.presentation.isEnabled = e.project != null }

    override fun actionPerformed(e: AnActionEvent) {
        val project = e.project ?: return
        showToolWindow(project)
        RemMapFindingsService.getInstance(project).setStatus("Scanning project with remmap...")
        object : Task.Backgroundable(project, "RemMap: scanning project", true) {
            override fun run(indicator: ProgressIndicator) {
                indicator.isIndeterminate = true
                try {
                    RemMapScanner.scanProject(project)
                } catch (ex: Exception) {
                    RemMapFindingsService.getInstance(project).setStatus("RemMap scan failed: ${ex.message}")
                    RemMapScanner.notifyError(project, "Scan failed: ${ex.message}")
                }
                refreshHighlights(project)
            }
        }.queue()
    }
}

class ScanCurrentFileAction : AnAction(), DumbAware {
    override fun getActionUpdateThread(): ActionUpdateThread = ActionUpdateThread.BGT
    override fun update(e: AnActionEvent) {
        e.presentation.isEnabled = e.project != null && e.getData(CommonDataKeys.VIRTUAL_FILE)?.isInLocalFileSystem == true
    }

    override fun actionPerformed(e: AnActionEvent) {
        val project = e.project ?: return
        val file = e.getData(CommonDataKeys.VIRTUAL_FILE) ?: return
        showToolWindow(project)
        object : Task.Backgroundable(project, "RemMap: scanning ${file.name}", true) {
            override fun run(indicator: ProgressIndicator) {
                indicator.isIndeterminate = true
                try {
                    RemMapScanner.scanFile(project, file)
                } catch (ex: Exception) {
                    RemMapFindingsService.getInstance(project).setStatus("RemMap scan failed: ${ex.message}")
                    RemMapScanner.notifyError(project, "Scan failed: ${ex.message}")
                }
                refreshHighlights(project)
            }
        }.queue()
    }
}

class ClearFindingsAction : AnAction(), DumbAware {
    override fun getActionUpdateThread(): ActionUpdateThread = ActionUpdateThread.BGT
    override fun actionPerformed(e: AnActionEvent) {
        val project = e.project ?: return
        RemMapFindingsService.getInstance(project).clear("Findings cleared.")
    }
}
