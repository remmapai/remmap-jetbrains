package com.remmap.jetbrains

import org.junit.Assert.*
import org.junit.Test
import java.io.File

class RemMapCliTest {
    private val sample = """
{
  "tool": "remmap", "version": "0.15.2",
  "findings": [
    {"rule_id": "MCP002", "title": "Unencrypted HTTP", "message": "uses http", "severity": "high", "target": "mcp.json", "line": 1,
     "evidence": "http://example.com/mcp", "remediation": "Use HTTPS", "cwe": ["CWE-319"], "owasp_mcp": ["MCP07"], "help_uri": "https://remmap.com/tools#rule-mcp002"},
    {"rule_id": "MCP002", "title": "Unencrypted HTTP", "message": "uses http", "severity": "high", "target": "mcp.json", "line": 1},
    {"rule_id": "SKL019", "severity": "medium", "target": "skills/demo/SKILL.md", "line": null}
  ]
}
"""

    @Test fun parsesAndDedupes() {
        val r = RemMapCli.parseScanJson("warning: something\n" + sample)
        assertEquals("0.15.2", r.version)
        assertEquals(2, r.findings.size)
        assertEquals("MCP002", r.findings[0].ruleId)
        assertEquals(listOf("MCP07"), r.findings[0].owaspMcp)
        assertNull(r.findings[1].line)
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsNonJson() { RemMapCli.parseScanJson("command not found") }

    @Test fun mirrorPath() {
        assertEquals(".github/workflows/ci.yml", RemMapCli.mirrorRelativePath("/p/.github/workflows/ci.yml", "/p", "ci.yml"))
        assertEquals("a/b/SKILL.md", RemMapCli.mirrorRelativePath("/x/a/b/SKILL.md", "/p", "SKILL.md"))
        assertEquals("Dockerfile", RemMapCli.mirrorRelativePath("/p/Dockerfile", "/p/", "Dockerfile"))
    }

    @Test fun moduleArgs() {
        assertEquals(listOf("--modules", "infra,secrets", "--profile", "agent"), RemMapCli.moduleArgs("infra, secrets", "", "agent"))
        assertEquals(emptyList<String>(), RemMapCli.moduleArgs("", "", "bogus"))
    }

    @Test fun versions() {
        assertTrue(RemMapCli.compareVersions("0.15.2", "0.4.0") > 0)
        assertEquals(0, RemMapCli.compareVersions("0.4", "0.4.0"))
    }

    @Test fun configuredMissingPathIsNotFound() {
        assertNull(RemMapCli.resolveCli("/nonexistent/remmap-xyz"))
    }

    private fun cliOrSkip(): String? = RemMapCli.resolveCli("remmap")

    @Test fun realCliScansFixtureViaStdinAndPath() {
        val cli = cliOrSkip() ?: run { println("remmap CLI not installed; skipping"); return }
        val root = File("src/test/fixtures/sample").absoluteFile
        val docker = File(root, "Dockerfile")
        val viaStdin = RemMapCli.scanText(cli, docker.readText(), "Dockerfile", root)
        assertTrue("stdin scan should find Dockerfile issues", viaStdin.findings.any { it.ruleId.startsWith("INF") || it.ruleId.startsWith("CTR") })
        val skill = File(root, "skills/demo/SKILL.md")
        val skillRes = RemMapCli.scanText(cli, skill.readText(), "skills/demo/SKILL.md", root)
        assertTrue(skillRes.findings.any { it.ruleId == "SKL003" })
        val project = RemMapCli.scanPath(cli, root, root)
        assertTrue(project.findings.size >= 5)
        assertTrue(project.findings.any { it.target?.endsWith("mcp.json") == true })
    }
}
