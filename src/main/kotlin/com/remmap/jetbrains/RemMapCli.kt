package com.remmap.jetbrains

import com.google.gson.JsonParser
import java.io.File
import java.nio.file.Files
import java.nio.file.Path
import java.util.concurrent.TimeUnit

/** One finding as returned by `remmap scan <target> --format json`. */
data class RemMapFinding(
    val ruleId: String,
    val severity: String,
    val title: String,
    val message: String,
    val target: String?,
    val line: Int?,
    val evidence: String?,
    val remediation: String?,
    val cwe: List<String>,
    val owaspAgentic: List<String>,
    val owaspMcp: List<String>,
    val mitreAtlas: List<String>,
    val helpUri: String?,
)

data class RemMapScanResult(val version: String?, val findings: List<RemMapFinding>)

class CliNotFoundException(message: String) : Exception(message)
class CliFailedException(message: String) : Exception(message)

/**
 * Thin, offline bridge to the installed remmap CLI.
 * The plugin never bundles or re-implements rules: every finding comes from the CLI.
 * It makes no network requests of its own.
 */
object RemMapCli {
    const val MIN_CLI_VERSION = "0.4.0"
    const val INSTALL_GUIDANCE =
        "Install the remmap CLI with one of: uv tool install remmap | pipx install remmap | " +
            "brew install remmapai/tap/remmap | pip install remmap. Then set its path in Settings | Tools | RemMap " +
            "if it is not on PATH."

    private val isWindows = System.getProperty("os.name").lowercase().contains("win")

    fun searchDirs(env: Map<String, String> = System.getenv(), home: String = System.getProperty("user.home")): List<String> {
        val dirs = (env["PATH"] ?: env["Path"] ?: "").split(File.pathSeparator).filter { it.isNotBlank() }.toMutableList()
        if (isWindows) {
            env["USERPROFILE"]?.let { dirs += "$it\\.local\\bin" }
            env["APPDATA"]?.let { dirs += "$it\\Python\\Scripts" }
            dirs += "$home\\scoop\\shims"
        } else {
            dirs += listOf("$home/.local/bin", "/opt/homebrew/bin", "/usr/local/bin", "/usr/bin")
        }
        return dirs.distinct()
    }

    private fun isExecutable(p: Path): Boolean = Files.isRegularFile(p) && (isWindows || Files.isExecutable(p))

    /**
     * Locate the remmap executable. IDEs started from the GUI often have a short PATH,
     * so common per-user and package-manager locations are checked after PATH.
     */
    fun resolveCli(configured: String?, env: Map<String, String> = System.getenv(), home: String = System.getProperty("user.home")): String? {
        val wanted = (configured ?: "").trim()
        if (wanted.isNotEmpty() && wanted != "remmap") {
            val expanded = if (wanted.startsWith("~")) home + wanted.substring(1) else wanted
            val p = Path.of(expanded)
            return if (isExecutable(p)) p.toString() else null
        }
        val names = if (isWindows) listOf("remmap.exe", "remmap.cmd", "remmap.bat") else listOf("remmap")
        for (dir in searchDirs(env, home)) {
            for (n in names) {
                val c = try { Path.of(dir, n) } catch (e: Exception) { continue }
                if (isExecutable(c)) return c.toString()
            }
        }
        return null
    }

    data class RunResult(val code: Int, val stdout: String, val stderr: String, val timedOut: Boolean)

    fun run(cli: String, args: List<String>, cwd: File? = null, stdin: String? = null, timeoutSec: Long = 120): RunResult {
        val pb = ProcessBuilder(listOf(cli) + args)
        if (cwd != null) pb.directory(cwd)
        pb.environment()["PYTHONIOENCODING"] = "utf-8"
        pb.environment()["PYTHONUTF8"] = "1"
        pb.environment()["NO_COLOR"] = "1"
        val proc = try {
            pb.start()
        } catch (e: java.io.IOException) {
            throw CliNotFoundException("remmap executable not found: $cli")
        }
        val out = StringBuilder()
        val err = StringBuilder()
        val tOut = Thread { proc.inputStream.bufferedReader(Charsets.UTF_8).use { out.append(it.readText()) } }
        val tErr = Thread { proc.errorStream.bufferedReader(Charsets.UTF_8).use { err.append(it.readText()) } }
        tOut.isDaemon = true; tErr.isDaemon = true
        tOut.start(); tErr.start()
        proc.outputStream.use { os -> if (stdin != null) os.write(stdin.toByteArray(Charsets.UTF_8)) }
        val finished = proc.waitFor(timeoutSec, TimeUnit.SECONDS)
        if (!finished) {
            proc.destroyForcibly()
            tOut.join(2000); tErr.join(2000)
            return RunResult(-1, out.toString(), err.toString(), true)
        }
        tOut.join(5000); tErr.join(5000)
        return RunResult(proc.exitValue(), out.toString(), err.toString(), false)
    }

    fun version(cli: String): String? {
        val r = run(cli, listOf("--version"), timeoutSec = 20)
        return Regex("(\\d+\\.\\d+(?:\\.\\d+)?)").find(r.stdout + " " + r.stderr)?.groupValues?.get(1)
    }

    fun compareVersions(a: String, b: String): Int {
        val pa = a.split(".").map { it.toIntOrNull() ?: 0 }
        val pb = b.split(".").map { it.toIntOrNull() ?: 0 }
        for (i in 0 until maxOf(pa.size, pb.size)) {
            val d = (pa.getOrNull(i) ?: 0) - (pb.getOrNull(i) ?: 0)
            if (d != 0) return d
        }
        return 0
    }

    /** Extra arguments for module selection (requires remmap 0.14.0 or newer). */
    fun moduleArgs(modules: String, disableModules: String, profile: String): List<String> {
        val args = mutableListOf<String>()
        if (modules.isNotBlank()) { args += "--modules"; args += modules.split(",").map { it.trim() }.filter { it.isNotEmpty() }.joinToString(",") }
        if (disableModules.isNotBlank()) { args += "--disable-modules"; args += disableModules.split(",").map { it.trim() }.filter { it.isNotEmpty() }.joinToString(",") }
        if (profile.trim() in setOf("agent", "enterprise", "network", "full")) { args += "--profile"; args += profile.trim() }
        return args
    }

    fun scanPath(cli: String, target: File, cwd: File?, extraArgs: List<String> = emptyList()): RemMapScanResult {
        val r = run(cli, listOf("scan", target.absolutePath, "--format", "json", "--fail-on", "none") + extraArgs, cwd)
        return parseOrThrow(r)
    }

    /**
     * Scan editor text (including unsaved edits) through stdin, passing the project-relative path
     * as the virtual filename so path-dependent detections (for example .github/workflows/) apply.
     */
    fun scanText(cli: String, text: String, virtualName: String, cwd: File?, extraArgs: List<String> = emptyList()): RemMapScanResult {
        val r = run(cli, listOf("scan", "-", "--filename", virtualName, "--format", "json", "--fail-on", "none") + extraArgs, cwd, stdin = text)
        return parseOrThrow(r)
    }

    private fun parseOrThrow(r: RunResult): RemMapScanResult {
        if (r.timedOut) throw CliFailedException("remmap scan timed out")
        try {
            return parseScanJson(r.stdout)
        } catch (e: Exception) {
            val detail = (r.stderr.ifBlank { r.stdout }).trim().take(400)
            throw CliFailedException("remmap scan failed (exit ${r.code})" + if (detail.isNotEmpty()) ": $detail" else "")
        }
    }

    private fun com.google.gson.JsonObject.str(k: String): String? =
        if (has(k) && !get(k).isJsonNull && get(k).isJsonPrimitive) get(k).asString else null

    private fun com.google.gson.JsonObject.list(k: String): List<String> =
        if (has(k) && get(k).isJsonArray) getAsJsonArray(k).mapNotNull { if (it.isJsonPrimitive) it.asString else null } else emptyList()

    fun parseScanJson(stdout: String): RemMapScanResult {
        val start = stdout.indexOf('{')
        if (start < 0) throw IllegalArgumentException("remmap did not return JSON output")
        val obj = JsonParser.parseString(stdout.substring(start)).asJsonObject
        val findings = mutableListOf<RemMapFinding>()
        if (obj.has("findings") && obj.get("findings").isJsonArray) {
            for (el in obj.getAsJsonArray("findings")) {
                if (!el.isJsonObject) continue
                val f = el.asJsonObject
                val line = if (f.has("line") && !f.get("line").isJsonNull) f.get("line").asInt else null
                findings += RemMapFinding(
                    ruleId = f.str("rule_id") ?: "REMMAP",
                    severity = (f.str("severity") ?: "info").lowercase(),
                    title = f.str("title") ?: "",
                    message = f.str("message") ?: "",
                    target = f.str("target"),
                    line = line,
                    evidence = f.str("evidence"),
                    remediation = f.str("remediation"),
                    cwe = f.list("cwe"),
                    owaspAgentic = f.list("owasp_agentic"),
                    owaspMcp = f.list("owasp_mcp"),
                    mitreAtlas = f.list("mitre_atlas"),
                    helpUri = f.str("help_uri"),
                )
            }
        }
        return RemMapScanResult(obj.str("version"), dedupe(findings))
    }

    /** Drop exact duplicate findings (same rule, target, line, and message). */
    fun dedupe(findings: List<RemMapFinding>): List<RemMapFinding> {
        val seen = HashSet<String>()
        return findings.filter { seen.add("${it.ruleId}|${it.target ?: ""}|${it.line ?: ""}|${it.message}") }
    }

    /**
     * Relative path used as the virtual filename. Some flagship detections depend on parent folders
     * (for example .github/workflows/), so the path below the project folder is preserved.
     */
    fun mirrorRelativePath(fsPath: String, projectRoot: String?, fallbackName: String): String {
        var rel: String? = null
        if (projectRoot != null) {
            val root = projectRoot.trimEnd('/', '\\')
            if (fsPath.startsWith("$root/") || fsPath.startsWith("$root\\")) rel = fsPath.substring(root.length + 1)
        }
        if (rel.isNullOrEmpty()) {
            val parts = fsPath.split('/', '\\').filter { it.isNotEmpty() && !Regex("^[A-Za-z]:$").matches(it) }
            rel = parts.takeLast(3).joinToString("/")
        }
        val safe = rel.split('/', '\\').filter { it.isNotEmpty() && it != "." && it != ".." }.joinToString("/")
        return safe.ifEmpty { fallbackName }
    }
}
