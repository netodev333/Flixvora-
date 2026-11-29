package com.flixvora.data.parse

import org.json.JSONArray
import org.json.JSONObject

/**
 * The official API returns untyped payloads for a few routes (staff-info,
 * match-detail) and their exact shape is not documented. These helpers walk
 * whatever nested structure comes back and pull the objects that matter,
 * instead of guessing a schema and dropping the response.
 */
object JsonDigger {

    fun parse(raw: String): JSONObject? = runCatching { JSONObject(raw) }.getOrNull()

    fun collectObjects(node: Any?, depth: Int = 0): List<JSONObject> {
        if (depth > 6) return emptyList()
        val out = mutableListOf<JSONObject>()
        when (node) {
            is JSONObject -> {
                out += node
                node.keys().forEach { key -> out += collectObjects(node.opt(key), depth + 1) }
            }
            is JSONArray -> for (i in 0 until node.length()) out += collectObjects(node.opt(i), depth + 1)
        }
        return out
    }

    fun objectsWith(json: JSONObject?, anyOf: List<String>): List<JSONObject> {
        if (json == null) return emptyList()
        return collectObjects(json).filter { obj -> anyOf.any { obj.has(it) && !obj.isNull(it) } }
    }

    fun scalarFields(obj: JSONObject, skip: Set<String> = emptySet()): Map<String, String> {
        val out = linkedMapOf<String, String>()
        obj.keys().forEach { key ->
            if (key in skip) return@forEach
            when (val value = obj.opt(key)) {
                is String -> if (value.isNotBlank() && !value.startsWith("http")) out[key] = value
                is Number, is Boolean -> out[key] = value.toString()
                is JSONObject -> value.optString("name").takeIf { it.isNotBlank() && value.length() <= 4 }
                    ?.let { out[key] = it }
            }
        }
        return out
    }
}
