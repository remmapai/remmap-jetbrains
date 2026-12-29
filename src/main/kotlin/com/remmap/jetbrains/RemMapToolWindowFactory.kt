package com.remmap.jetbrains

import com.intellij.openapi.actionSystem.ActionManager
import com.intellij.openapi.actionSystem.DefaultActionGroup
import com.intellij.openapi.application.ApplicationManager
import com.intellij.openapi.fileEditor.OpenFileDescriptor
import com.intellij.openapi.project.DumbAware
import com.intellij.openapi.project.Project
import com.intellij.openapi.vfs.LocalFileSystem
import com.intellij.openapi.wm.ToolWindow
import com.intellij.openapi.wm.ToolWindowFactory
import com.intellij.ui.components.JBLabel
import com.intellij.ui.components.JBScrollPane
import com.intellij.ui.content.ContentFactory
import com.intellij.ui.table.JBTable
import java.awt.BorderLayout
import java.awt.event.MouseAdapter
import java.awt.event.MouseEvent
import java.io.File
import javax.swing.JPanel
import javax.swing.ListSelectionModel
import javax.swing.table.AbstractTableModel

class RemMapToolWindowFactory : ToolWindowFactory, DumbAware {
    override fun createToolWindowContent(project: Project, toolWindow: ToolWindow) {
        val panel = RemMapToolWindowPanel(project)
        val content = ContentFactory.getInstance().createContent(panel, "", false)
        content.setDisposer(panel)
        toolWindow.contentManager.addContent(content)
    }
}

class RemMapToolWindowPanel(private val project: Project) : JPanel(BorderLayout()), com.intellij.openapi.Disposable {
    private val status = JBLabel()
    private val rows = mutableListOf<Pair<String, RemMapFinding>>()
    private val model = object : AbstractTableModel() {
        private val cols = arrayOf("Severity", "Rule", "File", "Line", "Message")
        override fun getRowCount() = rows.size
        override fun getColumnCount() = cols.size
        override fun getColumnName(c: Int) = cols[c]
        override fun getValueAt(r: Int, c: Int): Any {
            val (path, f) = rows[r]
            return when (c) {
                0 -> f.severity
                1 -> f.ruleId
                2 -> relative(path)
                3 -> f.line ?: ""
                else -> f.message.ifBlank { f.title }
            }
        }
    }
    private val table = JBTable(model)

    init {
        val group = DefaultActionGroup().apply {
            add(ScanProjectAction())
            add(ScanCurrentFileAction())
            add(ClearFindingsAction())
        }
        val toolbar = ActionManager.getInstance().createActionToolbar("RemMapToolWindow", group, false)
        toolbar.targetComponent = this
        val top = JPanel(BorderLayout())
        top.add(toolbar.component, BorderLayout.WEST)
        status.border = javax.swing.BorderFactory.createEmptyBorder(0, 8, 0, 8)
        top.add(status, BorderLayout.CENTER)
        add(top, BorderLayout.NORTH)

        table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION)
        table.autoCreateRowSorter = true
        table.emptyText.text = "No RemMap findings. Run Scan Project or Scan Current File."
        table.columnModel.getColumn(0).preferredWidth = 70
        table.columnModel.getColumn(1).preferredWidth = 70
        table.columnModel.getColumn(2).preferredWidth = 220
        table.columnModel.getColumn(3).preferredWidth = 50
        table.columnModel.getColumn(4).preferredWidth = 600
        table.addMouseListener(object : MouseAdapter() {
            override fun mouseClicked(e: MouseEvent) {
                if (e.clickCount == 2) navigate()
            }
        })
        table.inputMap.put(javax.swing.KeyStroke.getKeyStroke("ENTER"), "remmap.open")
        table.actionMap.put("remmap.open", object : javax.swing.AbstractAction() {
            override fun actionPerformed(e: java.awt.event.ActionEvent) = navigate()
        })
        add(JBScrollPane(table), BorderLayout.CENTER)

        project.messageBus.connect(this).subscribe(RemMapFindingsService.TOPIC, RemMapFindingsService.Listener { refresh() })
        refresh()
    }

    private fun relative(path: String): String {
        val base = project.basePath?.let { RemMapFindingsService.normalize(it) } ?: return path
        return if (path.startsWith("$base/")) path.substring(base.length + 1) else path
    }

    private fun refresh() {
        ApplicationManager.getApplication().invokeLater {
            if (project.isDisposed) return@invokeLater
            val service = RemMapFindingsService.getInstance(project)
            rows.clear()
            rows.addAll(service.allFindings())
            status.text = service.lastStatus
            model.fireTableDataChanged()
        }
    }

    private fun navigate() {
        val viewRow = table.selectedRow
        if (viewRow < 0) return
        val row = table.convertRowIndexToModel(viewRow)
        val (path, f) = rows.getOrNull(row) ?: return
        val vf = LocalFileSystem.getInstance().refreshAndFindFileByIoFile(File(path)) ?: return
        val line = ((f.line ?: 1) - 1).coerceAtLeast(0)
        OpenFileDescriptor(project, vf, line, 0).navigate(true)
    }

    override fun dispose() {}
}
