package com.metrolist.shared.api.innertube.cipher

import com.metrolist.shared.youtube.logging.YtLogger
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray

/**
 * Runs yt-dlp's embedded JS solver (EJS) inside QuickJS — needed when the player uses
 * VM/table-driven ciphers that regex-based extraction cannot handle.
 *
 * @see <a href="https://github.com/yt-dlp/ejs">yt-dlp/ejs</a>
 */
internal class EjsChallengeSolver(
    private val engine: QuickJsEngine,
) {
    companion object {
        private const val TAG = "EjsChallengeSolver"
        private val payloadJson = Json { encodeDefaults = false }
    }

    data class SolveResult(
        val sigByChallenge: Map<String, String>,
        val nByChallenge: Map<String, String>,
        val preprocessedPlayer: String?,
    )

    private val initMutex = Mutex()
    private var bootstrapped = false

    private val preprocessedMutex = Mutex()
    private val preprocessedByPlayerUrl = mutableMapOf<String, String>()

    /** Ensures EJS lib/core are evaluated once (safe to call before loading parser _solve* scripts). */
    suspend fun ensureLoaded() {
        ensureBootstrapped()
    }

    private suspend fun ensureBootstrapped() {
        initMutex.withLock {
            if (bootstrapped) return
            engine.initialize()
            engine.setupYoutubeGlobals()
            val lib = readYtEjsSolverScript("yt.solver.lib.min.js")
            val core = readYtEjsSolverScript("yt.solver.core.min.js")
            engine.evaluate(lib)
            engine.evaluate("Object.assign(globalThis, lib);")
            engine.evaluate(core)
            bootstrapped = true
        }
    }

    /**
     * @param requestOrder pairs of ("sig"|"n") to distinct challenge strings for that request.
     */
    suspend fun solve(
        playerUrl: String,
        fullPlayerJs: String,
        requestOrder: List<Pair<String, List<String>>>,
    ): SolveResult {
        if (requestOrder.isEmpty() || requestOrder.all { it.second.isEmpty() }) {
            return SolveResult(emptyMap(), emptyMap(), null)
        }

        return try {
            ensureBootstrapped()
            val preprocessed =
                preprocessedMutex.withLock { preprocessedByPlayerUrl[playerUrl] }

            val payload =
                buildJsonObject {
                    if (preprocessed != null) {
                        put("type", "preprocessed")
                        put("preprocessed_player", preprocessed)
                    } else {
                        put("type", "player")
                        put("player", fullPlayerJs)
                        put("output_preprocessed", true)
                    }
                    putJsonArray("requests") {
                        for ((kind, challenges) in requestOrder) {
                            if (challenges.isEmpty()) continue
                            add(
                                buildJsonObject {
                                    put("type", kind)
                                    putJsonArray("challenges") {
                                        for (c in challenges) {
                                            add(JsonPrimitive(c))
                                        }
                                    }
                                },
                            )
                        }
                    }
                }

            val jsonText = payloadJson.encodeToString(JsonElement.serializer(), payload)
            val payloadLit = QuickJsEngine.jsStringLiteral(jsonText)
            // jsc() may return objects QuickJS JSON.stringify cannot handle (circular refs);
            // copy only plain string fields into a new tree before stringify.
            val js =
                """
                (function() {
                  try {
                    var payload = JSON.parse($payloadLit);
                    var r = jsc(payload);
                    if (!r) return JSON.stringify({"type":"error","error":"jsc returned null"});
                    if (r.type === "error")
                      return JSON.stringify({"type":"error","error":String(r.error != null ? r.error : "")});
                    
                    // Create a completely clean output object to avoid any potential 
                    // hidden circular references from the EJS engine's internal state.
                    var out = {"type":"result", "responses": []};
                    
                    if (r.preprocessed_player) {
                      out.preprocessed_player = String(r.preprocessed_player);
                    }
                    
                    if (r.responses && Array.isArray(r.responses)) {
                      for (var i = 0; i < r.responses.length; i++) {
                        var resp = r.responses[i];
                        if (!resp) continue;
                        
                        if (resp.type === "error") {
                          out.responses.push({"type":"error", "error": String(resp.error || "unknown")});
                        } else {
                          var cleanData = {};
                          if (resp.data) {
                             for (var key in resp.data) {
                               if (Object.prototype.hasOwnProperty.call(resp.data, key)) {
                                 cleanData[key] = String(resp.data[key]);
                               }
                             }
                          }
                          out.responses.push({"type":"result", "data": cleanData});
                        }
                      }
                    }
                    return JSON.stringify(out);
                  } catch (e) {
                    return JSON.stringify({"type":"error","error": String(e.message) + "\n" + String(e.stack)});
                  }
                })()
                """.trimIndent()
            val raw = engine.evaluate(js).trim()
            parseOutput(playerUrl, raw, requestOrder)
        } catch (e: Exception) {
            YtLogger.w(TAG, "EJS solve failed playerUrl=$playerUrl: ${e.message}")
            SolveResult(emptyMap(), emptyMap(), null)
        }
    }

    private suspend fun parseOutput(
        playerUrl: String,
        raw: String,
        requestOrder: List<Pair<String, List<String>>>,
    ): SolveResult {
        val root =
            try {
                Json.parseToJsonElement(raw).jsonObject
            } catch (e: Exception) {
                YtLogger.w(TAG, "EJS output not JSON: ${raw.take(200)}… err=$e")
                return SolveResult(emptyMap(), emptyMap(), null)
            }

        if (root["type"]?.jsonPrimitive?.content != "result") {
            val err = root["error"]?.jsonPrimitive?.contentOrNull ?: raw.take(120)
            YtLogger.w(TAG, "EJS top-level error: $err")
            return SolveResult(emptyMap(), emptyMap(), null)
        }

        val preprocessed =
            root["preprocessed_player"]?.jsonPrimitive?.contentOrNull?.takeIf { it.isNotBlank() }
        if (preprocessed != null) {
            preprocessedMutex.withLock { preprocessedByPlayerUrl[playerUrl] = preprocessed }
        }

        val responses = root["responses"]?.jsonArray ?: JsonArray(emptyList())
        val nonEmptyRequests = requestOrder.filter { it.second.isNotEmpty() }
        if (responses.size != nonEmptyRequests.size) {
            YtLogger.w(
                TAG,
                "EJS responses size mismatch expected=${nonEmptyRequests.size} got=${responses.size}",
            )
        }

        val sigMap = mutableMapOf<String, String>()
        val nMap = mutableMapOf<String, String>()
        nonEmptyRequests.forEachIndexed { i, (kind, _) ->
            if (responses.size <= i) return@forEachIndexed
            val resp = responses[i].jsonObject
            when (resp["type"]?.jsonPrimitive?.content) {
                "result" -> {
                    val dataObj = resp["data"]?.jsonObject ?: return@forEachIndexed
                    val m =
                        dataObj.entries.associate { entry ->
                            entry.key to entry.value.jsonPrimitive.content
                        }
                    when (kind) {
                        "sig" -> sigMap.putAll(m)
                        "n" -> nMap.putAll(m)
                    }
                }

                else -> {
                    val err = resp["error"]?.jsonPrimitive?.contentOrNull ?: resp.toString()
                    YtLogger.w(TAG, "EJS request kind=$kind error: $err")
                }
            }
        }

        return SolveResult(sigMap, nMap, preprocessed)
    }
}
