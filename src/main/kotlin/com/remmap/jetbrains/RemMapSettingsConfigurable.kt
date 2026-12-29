package com.remmap.jetbrains

import com.intellij.openapi.fileChooser.FileChooserDescriptorFactory
import com.intellij.openapi.options.Configurable
import com.intellij.openapi.ui.ComboBox
import com.intellij.openapi.ui.TextFieldWithBrowseButton
import com.intellij.ui.components.JBCheckBox
import com.intellij.ui.components.JBLabel
import com.intellij.ui.components.JBTextField
import com.intellij.util.ui.FormBuilder
import javax.swing.JComponent
import javax.swing.JPanel

class RemMapSettingsConfigurable : Configurable {
    private var panel: JPanel? = null
    private val enabled = JBCheckBox("Enable inline RemMap annotations")
    private val cliPath = TextFieldWithBrowseButton()
    private val disabledRules = JBTextField()
    private val modules = JBTextField()
    private val disableModules = JBTextField()
    private val profile = ComboBox(arrayOf("", "agent", "enterprise", "network", "full"))
    private val detected = JBLabel()

    override fun getDisplayName(): String = "RemMap"

    override fun createComponent(): JComponent {
        cliPath.addBrowseFolderListener(null, FileChooserDescriptorFactory.singleFile())
        val p = FormBuilder.createFormBuilder()
            .addComponent(enabled)
            .addLabeledComponent("remmap CLI path:", cliPath)
            .addTooltip("Path to the remmap CLI executable (0.4.0 or newer). Leave as 'remmap' to search PATH and common install locations.")
            .addComponentToRightColumn(detected)
            .addLabeledComponent("Disabled rules:", disabledRules)
            .addTooltip("Comma-separated flagship rule IDs to hide, for example INF001, SKL003. Run 'remmap rules' to list them.")
            .addLabeledComponent("Modules:", modules)
            .addTooltip("Comma-separated flagship modules to enable: ai-security, finops, redteam, compliance, infra, network, supply-chain, deps, secrets, runtime. Requires remmap 0.14.0 or newer.")
            .addLabeledComponent("Disabled modules:", disableModules)
            .addLabeledComponent("Profile:", profile)
            .addTooltip("Named module preset: agent, enterprise, network, or full. Requires remmap 0.14.0 or newer.")
            .addComponentFillVertically(JPanel(), 0)
            .panel
        panel = p
        reset()
        return p
    }

    private fun refreshDetected() {
        val found = RemMapCli.resolveCli(cliPath.text)
        detected.text = if (found != null) "Found: $found" else "RemMap: CLI not found. " + RemMapCli.INSTALL_GUIDANCE
    }

    override fun isModified(): Boolean {
        val s = RemMapSettings.getInstance().state
        return enabled.isSelected != s.enable ||
            cliPath.text.trim() != s.executablePath ||
            disabledRules.text.trim() != s.disabledRules ||
            modules.text.trim() != s.modules ||
            disableModules.text.trim() != s.disableModules ||
            (profile.selectedItem as? String ?: "") != s.profile
    }

    override fun apply() {
        val s = RemMapSettings.getInstance().state
        s.enable = enabled.isSelected
        s.executablePath = cliPath.text.trim().ifEmpty { "remmap" }
        s.disabledRules = disabledRules.text.trim()
        s.modules = modules.text.trim()
        s.disableModules = disableModules.text.trim()
        s.profile = profile.selectedItem as? String ?: ""
        RemMapScanner.resetMissingNotice()
        refreshDetected()
    }

    override fun reset() {
        val s = RemMapSettings.getInstance().state
        enabled.isSelected = s.enable
        cliPath.text = s.executablePath
        disabledRules.text = s.disabledRules
        modules.text = s.modules
        disableModules.text = s.disableModules
        profile.selectedItem = s.profile
        refreshDetected()
    }

    override fun disposeUIResources() { panel = null }
}
