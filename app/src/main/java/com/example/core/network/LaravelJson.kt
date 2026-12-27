package com.example.core.network

/**
 * Safe extraction helpers for Laravel 13 JSON response envelopes.
 * Handles both `{ "data": ... }` and top-level payloads, as well as numeric vs string IDs.
 */
object LaravelJson {

    @Suppress("UNCHECKED_CAST")
    fun asMap(value: Any?): Map<String, Any?>? = value as? Map<String, Any?>

    @Suppress("UNCHECKED_CAST")
    fun asList(value: Any?): List<Any?>? = value as? List<Any?>

    fun unwrapDataMap(root: Map<String, Any?>?): Map<String, Any?> {
        if (root == null) return emptyMap()
        return asMap(root["data"]) ?: root
    }

    fun unwrapDataList(root: Map<String, Any?>?): List<Map<String, Any?>> {
        if (root == null) return emptyList()
        val data = root["data"]
        val rawList: List<Any?> = when (data) {
            is List<*> -> data
            is Map<*, *> -> {
                val nested = asMap(data)
                val candidateKeys = listOf(
                    "data", "items", "records", "rows", "list",
                    "branches", "businesses", "alerts", "products",
                    "categories", "brands", "stocks", "movements",
                    "transfers", "adjustments", "sales", "invoices",
                    "returns", "purchases", "customers", "suppliers",
                    "journals", "accounts", "transactions", "employees",
                    "departments", "applications", "balances", "payslips",
                    "notifications", "plans",
                )
                candidateKeys.firstNotNullOfOrNull { key -> asList(nested?.get(key)) }
                    ?: nested?.values?.firstNotNullOfOrNull { value -> asList(value) }
                    ?: emptyList()
            }
            else -> root.values.firstNotNullOfOrNull { value -> asList(value) } ?: emptyList()
        }
        return rawList.mapNotNull { asMap(it) }
    }

    fun stringOf(map: Map<String, Any?>?, vararg keys: String): String? {
        if (map == null) return null
        for (key in keys) {
            val raw = map[key] ?: continue
            val str = when (raw) {
                is String -> raw.trim()
                is Number -> formatWholeOrDecimal(raw)
                is Boolean -> raw.toString()
                else -> null
            }
            if (!str.isNullOrBlank()) return str
        }
        return null
    }

    fun boolOf(map: Map<String, Any?>?, vararg keys: String): Boolean? {
        if (map == null) return null
        for (key in keys) {
            when (val raw = map[key]) {
                is Boolean -> return raw
                is Number -> return raw.toInt() != 0
                is String -> when (raw.trim().lowercase()) {
                    "true", "1", "yes" -> return true
                    "false", "0", "no" -> return false
                }
            }
        }
        return null
    }

    fun intOf(map: Map<String, Any?>?, vararg keys: String): Int? {
        if (map == null) return null
        for (key in keys) {
            when (val raw = map[key]) {
                is Number -> return raw.toInt()
                is String -> raw.trim().toIntOrNull()?.let { return it }
            }
        }
        return null
    }

    fun doubleOf(map: Map<String, Any?>?, vararg keys: String): Double? {
        if (map == null) return null
        for (key in keys) {
            when (val raw = map[key]) {
                is Number -> return raw.toDouble()
                is String -> raw.trim().replace(",", "").toDoubleOrNull()?.let { return it }
            }
        }
        return null
    }

    fun stringListOf(map: Map<String, Any?>?, vararg keys: String): List<String> {
        if (map == null) return emptyList()
        for (key in keys) {
            val raw = map[key] ?: continue
            val list = asList(raw) ?: continue
            val extracted = list.mapNotNull { item ->
                when (item) {
                    is String -> item.trim().takeIf { it.isNotEmpty() }
                    is Map<*, *> -> stringOf(asMap(item), "name", "slug", "key", "code")
                    else -> null
                }
            }
            if (extracted.isNotEmpty()) return extracted
        }
        return emptyList()
    }

    fun formatWholeOrDecimal(number: Number): String {
        val d = number.toDouble()
        return if (d % 1.0 == 0.0) {
            d.toLong().toString()
        } else {
            String.format(java.util.Locale.US, "%.2f", d)
        }
    }
}
