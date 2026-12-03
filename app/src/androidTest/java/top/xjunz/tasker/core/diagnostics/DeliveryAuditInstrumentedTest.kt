/*
 * Copyright (c) 2026 AutoTask platform.
 *
 * Emulator-level checks for the delivery audit path: durable run append and the
 * diagnostics zip. JVM tests cover parsing/redaction; this proves Android file
 * and zip plumbing.
 */

package top.xjunz.tasker.core.diagnostics

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import top.xjunz.tasker.Preferences
import top.xjunz.tasker.core.logging.FileLogSink
import top.xjunz.tasker.engine.task.TaskSnapshot
import top.xjunz.tasker.engine.task.XTask
import top.xjunz.tasker.ui.platform.data.RunStore
import java.io.File
import java.util.zip.ZipFile

@RunWith(AndroidJUnit4::class)
class DeliveryAuditInstrumentedTest {

    @Test
    fun runStoreRecordWritesDurableJsonl() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val file = File(context.filesDir, "runs/runs.jsonl")
        file.delete()

        val task = XTask().apply {
            metadata = XTask.Metadata("Diagnostics test", XTask.TYPE_ONESHOT, checksum = 42L)
        }
        val snapshot = TaskSnapshot("instrumented-run", 42L, 1_000L).apply {
            endTimestamp = 2_000L
            isSuccessful = true
            log = "started\nAuthorization: Bearer secret-token\nfinished"
        }

        RunStore.record(task, snapshot)

        assertTrue(file.exists())
        val lines = file.readLines()
        assertTrue(lines.any { it.contains("instrumented-run") })
        assertTrue(lines.none { it.contains("secret-token") })
        // Keep this record so the night run can force-stop/restart and verify
        // the Logs page reads it back from disk. Instrumentation cleanup is not
        // part of the proof.
    }

    @Test
    fun fileLogSinkPrunesExpiredFile() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        FileLogSink.init(context)
        val old = File(context.filesDir, "logs/autotask-2000-01-01.log").apply {
            parentFile?.mkdirs()
            writeText("old\n")
            setLastModified(0L)
        }
        assertTrue(old.exists())
        FileLogSink.pruneNow()
        assertFalse(old.exists())
    }

    @Test
    fun llmKeyLivesOnlyInEncryptedPrefs() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val key = "sk-instrumented-secret-123456"
        Preferences.llmApiKey = key
        assertTrue(Preferences.llmApiKey == key)

        val global = File(context.dataDir, "shared_prefs/global.xml")
        val globalText = if (global.exists()) global.readText() else ""
        assertFalse(globalText.contains(key))
        val secure = File(context.dataDir, "shared_prefs/secure_global.xml")
        assertTrue(secure.exists())
    }

    @Test
    fun diagnosticsZipContainsManifestAndNoPlainKey() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val zip = DiagnosticsExporter.createZip(context)
        try {
            ZipFile(zip).use { zf ->
                val names = zf.entries().asSequence().map { it.name }.toList()
                assertTrue(names.contains("README.txt"))
                assertTrue(names.contains("meta.json"))
                assertTrue(names.contains("config/settings.json"))
                val settings = zf.getInputStream(zf.getEntry("config/settings.json"))
                    .bufferedReader().readText()
                assertTrue(!settings.contains("sk-live"))
            }
        } finally {
            zip.delete()
        }
    }
}
