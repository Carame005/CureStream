package com.curestream.mobile.log

import android.content.Context
import dagger.hilt.android.qualifiers.ApplicationContext
import org.json.JSONObject
import java.io.File
import java.time.Instant
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class JsonLogger @Inject constructor(
    @ApplicationContext context: Context,
) {
    private val dir = File(context.filesDir, "logs").apply { mkdirs() }
    private val file = File(dir, "curestream.log")
    private val sessionId = "sess_${UUID.randomUUID().toString().replace("-", "")}"

    @Synchronized
    fun log(level: String, component: String, operationId: String, message: String, result: String = "success") {
        if (file.exists() && file.length() > 20L * 1024 * 1024) {
            file.renameTo(File(dir, "curestream-${System.currentTimeMillis()}.log"))
        }
        val record = JSONObject()
            .put("timestamp", Instant.now().toString())
            .put("level", level)
            .put("component", component)
            .put("version", "0.1.0")
            .put("sessionId", sessionId)
            .put("operationId", operationId)
            .put("correlationId", "corr_${UUID.randomUUID().toString().take(8)}")
            .put("message", message)
            .put("result", result)
        file.appendText(record.toString() + "\n")
    }

    fun info(component: String, operationId: String, message: String) =
        log("INFO", component, operationId, message)

    fun error(component: String, operationId: String, message: String) =
        log("ERROR", component, operationId, message, "failure")

    fun recent(limit: Int = 30): List<String> {
        if (!file.exists()) return emptyList()
        return file.readLines().takeLast(limit).reversed()
    }

    fun logFile(): File = file
}
