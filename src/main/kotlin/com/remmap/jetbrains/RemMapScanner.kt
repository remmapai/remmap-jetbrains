package com.remmap.jetbrains

import com.intellij.notification.NotificationAction
import com.intellij.notification.NotificationGroupManager
import com.intellij.notification.NotificationType
import com.intellij.openapi.fileEditor.FileDocumentManager
import com.intellij.openapi.options.ShowSettingsUtil
import com.intellij.openapi.project.Project
import com.intellij.openapi.vfs.VirtualFile
import java.io.File

/** Runs the remmap CLI for a project and maps results onto files. */
object RemMapScanner {
    @Volatile
    private var missingNotified = false

    fun resolveCli(): String? = RemMapCli.resolveCli(RemMapSettings.getInstance().state.executablePath)

    fun extraArgs(): List<String> {
        val s = RemMapSettings.getInstance().state
        return RemMapCli.moduleArgs(s.modules, s.disableModules, s.profile)
    }

    fun filterDisabled(findings: List<RemMapFinding>): List<RemMapFinding> {
        val disabled = RemMapSettings.getInstance().disabledRuleSet()
        return if (disabled.isEmpty()) findings else findings.filter { it.ruleId.uppercase() !in disabled }
    }

    fun notifyMissingCli(project: Project?) {
        if (missingNotified) return
        missingNotified = true
        val configured = RemMapSettings.getInstance().state.executablePath
        val where = if (configured.isBlank() || configured == "remmap") "on PATH or in the usual install locations" else "at the configured path"
        NotificationGroupManager.getInstance().getNotificationGroup("RemMap")
            .createNotification(
                "RemMap: CLI not found",
                "The remmap CLI was not found $where. " + RemMapCli.INSTALL_GUIDANCE,
                NotificationType.WARNING,
            )
            .addAction(NotificationAction.createSimpleExpiring("Open RemMap Settings") {
                ShowSettingsUtil.getInstance().showSettingsDialog(project, RemMapSettingsConfigurable::class.java)
            })
            .notify(project)
    }

    fun notifyError(project: Project?, message: String) {
        NotificationGroupManager.getInstance().getNotificationGroup("RemMap")
            .createNotification("RemMap", message, NotificationType.WARNING)
            .notify(project)
    }

    fun resetMissingNotice() { missingNotified = false }

    /** Resolve a finding target (relative to the scan root, or absolute) to an absolute path. */
    fun absoluteTarget(target: String?, root: File, fallback: File): String {
        if (target.isNullOrBlank()) return fallback.absolutePath
        val t = target.removePrefix("./")
        val f = File(t)
        val abs = if (f.isAbsolute) f else File(root, t)
        return try { abs.canonicalPath } catch (e: Exception) { abs.absolutePath }
    }

    /** Scan the whole project directory. Runs on a background thread. */
    fun scanProject(project: Project): String {
        val service = RemMapFindingsService.getInstance(project)
        val cli = resolveCli()
        if (cli == null) {
            notifyMissingCli(project)
            service.setStatus("RemMap: CLI not found. " + RemMapCli.INSTALL_GUIDANCE)
            return service.lastStatus
        }
        val base = project.basePath ?: return "Project has no base directory."
        val root = File(base)
        val result = RemMapCli.scanPath(cli, root, root, extraArgs())
        val grouped = HashMap<String, MutableList<RemMapFinding>>()
        for (f in filterDisabled(result.findings)) {
            grouped.getOrPut(absoluteTarget(f.target, root, root)) { mutableListOf() }.add(f)
        }
        val total = grouped.values.sumOf { it.size }
        val status = "Project scan: $total finding(s) in ${grouped.size} file(s)" +
            (result.version?.let { " (remmap $it)" } ?: "")
        service.replaceAll(grouped, status)
        return status
    }

    /** Scan one file, using the current editor text (including unsaved edits) when it is open. */
    fun scanFile(project: Project, file: VirtualFile): String {
        val service = RemMapFindingsService.getInstance(project)
        val cli = resolveCli()
        if (cli == null) {
            notifyMissingCli(project)
            service.setStatus("RemMap: CLI not found. " + RemMapCli.INSTALL_GUIDANCE)
            return service.lastStatus
        }
        val text = FileDocumentManager.getInstance().getCachedDocument(file)?.text
            ?: String(file.contentsToByteArray(), file.charset)
        val findings = scanText(cli, text, file.path, project.basePath)
        service.putFile(file.path, findings)
        val status = "${file.name}: ${findings.size} finding(s)"
        service.lastStatus = status
        return status
    }

    fun scanText(cli: String, text: String, filePath: String, basePath: String?): List<RemMapFinding> {
        val name = File(filePath).name
        val rel = RemMapCli.mirrorRelativePath(filePath, basePath, name)
        val cwd = basePath?.let { File(it) }?.takeIf { it.isDirectory }
        val result = RemMapCli.scanText(cli, text, rel, cwd, extraArgs())
        return filterDisabled(result.findings).filter { it.target.isNullOrBlank() || File(it.target!!).name == name }
    }
}
