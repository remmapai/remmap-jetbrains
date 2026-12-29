package com.remmap.jetbrains

import com.intellij.lang.annotation.HighlightSeverity
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import java.io.File

class RemMapPlatformTest : BasePlatformTestCase() {
    override fun setUp() {
        super.setUp()
        val s = RemMapSettings.getInstance().state
        s.enable = true
        s.executablePath = "remmap"
        s.disabledRules = ""
    }

    fun testDockerfileAnnotationsFromCli() {
        val text = File("src/test/fixtures/sample/Dockerfile").readText()
        myFixture.configureByText("Dockerfile", text)
        val infos = myFixture.doHighlighting().filter { it.description?.startsWith("RemMap ") == true }
        assertTrue("expected RemMap annotations, got none", infos.isNotEmpty())
        assertTrue(infos.any { it.severity == HighlightSeverity.WARNING || it.severity == HighlightSeverity.ERROR })
        val stored = RemMapFindingsService.getInstance(project).allFindings()
        assertTrue(stored.isNotEmpty())
    }

    fun testDisabledRuleIsHidden() {
        val text = File("src/test/fixtures/sample/Dockerfile").readText()
        myFixture.configureByText("Dockerfile", text)
        val all = myFixture.doHighlighting().mapNotNull { it.description }.filter { it.startsWith("RemMap ") }
        val firstRule = all.firstOrNull()?.removePrefix("RemMap ")?.substringBefore(":")?.substringBefore(".") ?: return
        RemMapSettings.getInstance().state.disabledRules = firstRule
        myFixture.configureByText("Dockerfile", text + "\n")
        val after = myFixture.doHighlighting().mapNotNull { it.description }.filter { it.startsWith("RemMap $firstRule") }
        assertTrue("disabled rule $firstRule still shown", after.isEmpty())
        RemMapSettings.getInstance().state.disabledRules = ""
    }

    fun testProjectScanGroupsFindingsByFile() {
        val root = File("src/test/fixtures/sample").absoluteFile
        val cli = RemMapCli.resolveCli("remmap")!!
        val result = RemMapCli.scanPath(cli, root, root)
        val targets = result.findings.mapNotNull { it.target }.toSet()
        assertTrue(targets.any { it.endsWith("mcp.json") })
        val abs = RemMapScanner.absoluteTarget("mcp.json", root, root)
        assertEquals(File(root, "mcp.json").canonicalPath, abs)
    }

    fun testMissingCliIsDetected() {
        RemMapSettings.getInstance().state.executablePath = "/nonexistent/remmap"
        assertNull(RemMapScanner.resolveCli())
        val text = File("src/test/fixtures/sample/Dockerfile").readText()
        myFixture.configureByText("Dockerfile", text)
        val infos = myFixture.doHighlighting().filter { it.description?.startsWith("RemMap ") == true }
        assertTrue(infos.isEmpty())
        RemMapSettings.getInstance().state.executablePath = "remmap"
    }

    fun testSettingsConfigurableRoundTrip() {
        val c = RemMapSettingsConfigurable()
        assertEquals("RemMap", c.displayName)
        c.createComponent()
        assertFalse(c.isModified)
        c.disposeUIResources()
    }

    fun testToolWindowPanelBuilds() {
        val panel = RemMapToolWindowPanel(project)
        assertTrue(panel.componentCount > 0)
        panel.dispose()
    }
}
