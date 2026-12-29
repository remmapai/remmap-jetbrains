package com.remmap.jetbrains

import com.intellij.openapi.components.Service
import com.intellij.openapi.project.Project
import com.intellij.util.messages.Topic
import java.util.concurrent.ConcurrentHashMap

/** Per-project store of the latest remmap findings, keyed by absolute file path. */
@Service(Service.Level.PROJECT)
class RemMapFindingsService(private val project: Project) {
    fun interface Listener {
        fun findingsChanged()
    }

    private val byFile = ConcurrentHashMap<String, List<RemMapFinding>>()

    @Volatile
    var lastStatus: String = "No scan yet. Use Tools | RemMap | Scan Project."

    @Volatile
    var projectScanDone: Boolean = false

    fun findingsFor(path: String): List<RemMapFinding> = byFile[normalize(path)] ?: emptyList()

    fun allFindings(): List<Pair<String, RemMapFinding>> =
        byFile.entries.sortedBy { it.key }.flatMap { e -> e.value.map { e.key to it } }

    fun putFile(path: String, findings: List<RemMapFinding>) {
        val key = normalize(path)
        if (findings.isEmpty()) byFile.remove(key) else byFile[key] = findings
        notifyChanged()
    }

    /** Replace everything with the results of a project scan. */
    fun replaceAll(grouped: Map<String, List<RemMapFinding>>, status: String) {
        byFile.clear()
        grouped.forEach { (k, v) -> if (v.isNotEmpty()) byFile[normalize(k)] = v }
        lastStatus = status
        projectScanDone = true
        notifyChanged()
    }

    fun clear(status: String) {
        byFile.clear()
        lastStatus = status
        notifyChanged()
    }

    fun setStatus(status: String) {
        lastStatus = status
        notifyChanged()
    }

    private fun notifyChanged() {
        if (!project.isDisposed) project.messageBus.syncPublisher(TOPIC).findingsChanged()
    }

    companion object {
        val TOPIC: Topic<Listener> = Topic.create("RemMap findings changed", Listener::class.java)

        fun normalize(path: String): String =
            (try { java.io.File(path).canonicalPath } catch (e: Exception) { path }).replace('\\', '/')

        fun getInstance(project: Project): RemMapFindingsService = project.getService(RemMapFindingsService::class.java)
    }
}
