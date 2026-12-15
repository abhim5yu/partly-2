package com.partspicker.app

import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.atomic.AtomicInteger

/**
 * SoloCatalog's public MCP endpoint. Tool schemas are discovered at runtime so the app
 * does not hard-code undocumented request fields. Only the part number and returned name
 * are exposed to the caller; catalogue context is deliberately discarded.
 */
class SoloCatalogRepository {
    private val ids = AtomicInteger(1)

    fun findPartName(partNumber: String, apiKey: String): String? {
        require(apiKey.isNotBlank()) { "Add your SoloCatalog API key in Settings first." }
        val session = McpSession(apiKey)
        val tools = session.listTools()
        val selected = selectTool(tools)
        val schema = selected.optJSONObject("inputSchema")
            ?: throw IllegalStateException("SoloCatalog did not provide a lookup schema.")
        val properties = schema.optJSONObject("properties") ?: JSONObject()
        val required = schema.optJSONArray("required") ?: JSONArray()

        val makeKey = properties.keys().asSequence()
            .firstOrNull { it.matches(Regex("(?i).*(make|brand|manufacturer).*")) }
        if (makeKey != null) {
            for (make in listOf("Kia", "Hyundai")) {
                val args = buildArguments(properties, required, partNumber, make)
                val result = session.callTool(selected.getString("name"), args)
                val name = extractPartName(result, partNumber, make)
                if (!name.isNullOrBlank()) return name.trim()
            }
            return null
        }

        // Some SoloCatalog deployments expose lookup_part_number without a make argument.
        // In that case inspect the returned records and explicitly prefer Kia over Hyundai.
        val result = session.callTool(selected.getString("name"), buildArguments(properties, required, partNumber, ""))
        return extractPartName(result, partNumber, null)?.trim()
    }

    private fun selectTool(tools: JSONArray): JSONObject {
        val candidates = (0 until tools.length()).mapNotNull { tools.optJSONObject(it) }
        fun hasPartNumber(tool: JSONObject): Boolean {
            val props = tool.optJSONObject("inputSchema")?.optJSONObject("properties") ?: return false
            return props.keys().asSequence().any { it.matches(Regex("(?i).*(part.?number|partnumber|^pn$).*")) }
        }
        fun supportsBrand(tool: JSONObject): Boolean {
            val props = tool.optJSONObject("inputSchema")?.optJSONObject("properties") ?: return false
            return props.keys().asSequence().any { it.matches(Regex("(?i).*(make|brand|manufacturer).*")) }
        }
        return candidates.firstOrNull {
            it.optString("name") == "lookup_part_number" && hasPartNumber(it)
        } ?: candidates.firstOrNull {
            it.optString("name") == "search_parts" && supportsBrand(it)
        } ?: throw IllegalStateException(
            "SoloCatalog's current tools do not expose a make-specific part-number search. Lookup was not run."
        )
    }

    private fun buildArguments(
        properties: JSONObject,
        required: JSONArray,
        partNumber: String,
        make: String
    ): JSONObject {
        val args = JSONObject()
        val keys = properties.keys().asSequence().toList()
        val pnKey = keys.firstOrNull { it.matches(Regex("(?i).*(part.?number|partnumber|^pn$).*")) }
        val makeKey = keys.firstOrNull { it.matches(Regex("(?i).*(make|brand|manufacturer).*")) }
        val queryKey = keys.firstOrNull { it.matches(Regex("(?i).*(query|search|term).*")) }

        if (pnKey != null) args.put(pnKey, partNumber)
        if (makeKey != null) args.put(makeKey, make)
        if (queryKey != null && pnKey == null) args.put(queryKey, partNumber)

        for (i in 0 until required.length()) {
            val key = required.optString(i)
            if (args.has(key)) continue
            when {
                key.matches(Regex("(?i).*(part.?number|partnumber|^pn$).*")) -> args.put(key, partNumber)
                key.matches(Regex("(?i).*(make|brand|manufacturer).*")) -> args.put(key, make)
                key.matches(Regex("(?i).*(query|search|term).*")) -> args.put(key, partNumber)
                else -> throw IllegalStateException("SoloCatalog requires an unsupported lookup field: $key")
            }
        }
        if (args.length() == 0) throw IllegalStateException("SoloCatalog's lookup tool has no usable part-number field.")
        return args
    }

    private fun extractPartName(result: JSONObject, requestedPartNumber: String, preferredMake: String?): String? {
        val wanted = requestedPartNumber.trim().replace(Regex("\\s+"), "").uppercase()
        val candidates = ArrayList<Pair<String, String>>()

        fun visit(value: Any?) {
            when (value) {
                is JSONObject -> {
                    val pn = sequenceOf("part_number", "partNumber", "number", "pn")
                        .map { value.optString(it, "") }
                        .firstOrNull { it.isNotBlank() }
                        .orEmpty().replace(Regex("\\s+"), "").uppercase()
                    val name = sequenceOf("part_name", "partName", "part_name_en", "partNameEn")
                        .map { value.optString(it, "") }
                        .firstOrNull { it.isNotBlank() }
                    val make = sequenceOf("make", "brand", "manufacturer", "marque")
                        .map { value.optString(it, "") }
                        .firstOrNull { it.isNotBlank() }.orEmpty()
                    if (!name.isNullOrBlank() && (pn.isBlank() || pn == wanted)) candidates.add(make to name.trim())
                    if (pn == wanted) {
                        val pairedName = value.optString("name", "").trim()
                        if (pairedName.isNotBlank()) candidates.add(make to pairedName)
                    }
                    val it = value.keys()
                    while (it.hasNext()) visit(value.opt(it.next()))
                }
                is JSONArray -> for (i in 0 until value.length()) visit(value.opt(i))
                is String -> {
                    val text = value.trim()
                    if (text.startsWith("{") || text.startsWith("[")) {
                        try { visit(if (text.startsWith("{")) JSONObject(text) else JSONArray(text)) } catch (_: Exception) { }
                    }
                }
            }
        }
        visit(result.opt("structuredContent"))
        visit(result.opt("content"))
        visit(result)
        val kia = candidates.firstOrNull { it.first.equals("Kia", ignoreCase = true) }?.second
        val hyundai = candidates.firstOrNull { it.first.equals("Hyundai", ignoreCase = true) }?.second
        return when {
            preferredMake.equals("Kia", ignoreCase = true) -> kia ?: candidates.firstOrNull { it.first.equals("Kia", true) }?.second
            preferredMake.equals("Hyundai", ignoreCase = true) -> hyundai
            else -> kia ?: hyundai
        }
    }

    private inner class McpSession(private val apiKey: String) {
        private var sessionId: String? = null

        fun listTools(): JSONArray {
            val init = JSONObject()
                .put("protocolVersion", "2025-03-26")
                .put("capabilities", JSONObject())
                .put("clientInfo", JSONObject().put("name", "PartsPicker").put("version", "1.0"))
            request("initialize", init)
            request("notifications/initialized", JSONObject(), notification = true)
            val response = request("tools/list", JSONObject())
            return response.optJSONObject("result")?.optJSONArray("tools")
                ?: throw IllegalStateException("SoloCatalog did not return its available tools.")
        }

        fun callTool(name: String, arguments: JSONObject): JSONObject {
            val params = JSONObject().put("name", name).put("arguments", arguments)
            val response = request("tools/call", params)
            val result = response.optJSONObject("result")
                ?: throw IllegalStateException("SoloCatalog returned an empty lookup response.")
            if (result.optBoolean("isError")) {
                val message = result.optJSONArray("content")?.optJSONObject(0)?.optString("text")
                throw IllegalStateException(message?.takeIf { it.isNotBlank() } ?: "SoloCatalog lookup failed.")
            }
            return result
        }

        private fun request(method: String, params: JSONObject, notification: Boolean = false): JSONObject {
            val id = ids.getAndIncrement()
            val body = JSONObject().put("jsonrpc", "2.0").put("method", method)
            if (!notification) body.put("id", id)
            if (method != "notifications/initialized") body.put("params", params)
            val connection = (URL("https://solocatalog.com/mcp").openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = 15000
                readTimeout = 25000
                doOutput = true
                setRequestProperty("Authorization", "Bearer $apiKey")
                setRequestProperty("Content-Type", "application/json")
                setRequestProperty("Accept", "application/json, text/event-stream")
                sessionId?.let { setRequestProperty("Mcp-Session-Id", it) }
                setRequestProperty("MCP-Protocol-Version", "2025-03-26")
            }
            try {
                connection.outputStream.use { it.write(body.toString().toByteArray(Charsets.UTF_8)) }
                sessionId = connection.getHeaderField("Mcp-Session-Id") ?: sessionId
                val status = connection.responseCode
                val stream = if (status in 200..299) connection.inputStream else connection.errorStream
                val raw = stream?.use { input ->
                    BufferedReader(InputStreamReader(input, Charsets.UTF_8)).readText()
                }.orEmpty()
                if (status !in 200..299) {
                    val message = when (status) {
                        401, 403 -> "SoloCatalog rejected this API key. Check the key in Settings."
                        429 -> "SoloCatalog rate limit reached. Try again later."
                        else -> "SoloCatalog request failed (HTTP $status)."
                    }
                    throw IllegalStateException(message)
                }
                val jsonText = raw.lineSequence()
                    .firstOrNull { it.startsWith("data:") }
                    ?.removePrefix("data:")?.trim()
                    ?: raw.trim()
                if (notification) return JSONObject()
                val response = JSONObject(jsonText)
                val error = response.optJSONObject("error")
                if (error != null) throw IllegalStateException(error.optString("message", "SoloCatalog MCP error."))
                return response
            } finally {
                connection.disconnect()
            }
        }
    }
}
