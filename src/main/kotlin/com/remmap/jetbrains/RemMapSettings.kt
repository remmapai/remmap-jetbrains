package com.remmap.jetbrains

import com.intellij.openapi.application.ApplicationManager
import com.intellij.openapi.components.PersistentStateComponent
import com.intellij.openapi.components.Service
import com.intellij.openapi.components.State
import com.intellij.openapi.components.Storage

@Service(Service.Level.APP)
@State(name = "RemMapSettings", storages = [Storage("remmap.xml")])
class RemMapSettings : PersistentStateComponent<RemMapSettings.State> {
    class State {
        var enable: Boolean = true
        var executablePath: String = "remmap"
        var disabledRules: String = ""
        var modules: String = ""
        var disableModules: String = ""
        var profile: String = ""
    }

    private var state = State()

    override fun getState(): State = state
    override fun loadState(s: State) { state = s }

    fun disabledRuleSet(): Set<String> =
        state.disabledRules.split(',', ' ', '\n').map { it.trim().uppercase() }.filter { it.isNotEmpty() }.toSet()

    companion object {
        fun getInstance(): RemMapSettings = ApplicationManager.getApplication().getService(RemMapSettings::class.java)
    }
}
