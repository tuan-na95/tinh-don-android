package com.tinhdon.app.data

import android.content.Context
import com.tinhdon.app.model.OrderEntry
import com.tinhdon.app.model.SavedOrder
import org.json.JSONArray
import org.json.JSONObject

class OrderHistoryStore(context: Context) {

    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun loadCurrentEntries(): List<OrderEntry> {
        val raw = prefs.getString(KEY_CURRENT_ENTRIES, null) ?: return emptyList()
        return runCatching { decodeEntries(JSONArray(raw)) }.getOrDefault(emptyList())
    }

    fun saveCurrentEntries(entries: List<OrderEntry>) {
        prefs.edit().putString(KEY_CURRENT_ENTRIES, encodeEntries(entries).toString()).apply()
    }

    fun loadSavedOrders(): List<SavedOrder> {
        val raw = prefs.getString(KEY_SAVED_ORDERS, null) ?: return emptyList()
        return runCatching {
            val array = JSONArray(raw)
            buildList {
                for (i in 0 until array.length()) {
                    val obj = array.getJSONObject(i)
                    val entries = decodeEntries(obj.getJSONArray("entries"))
                    add(
                        SavedOrder(
                            id = obj.getString("id"),
                            timestampMillis = obj.getLong("timestampMillis"),
                            entries = entries,
                            total = obj.getDouble("total")
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    fun saveOrder(order: SavedOrder): List<SavedOrder> {
        val updated = (listOf(order) + loadSavedOrders()).take(MAX_HISTORY_ITEMS)
        persistSavedOrders(updated)
        return updated
    }

    fun deleteSavedOrder(orderId: String): List<SavedOrder> {
        val updated = loadSavedOrders().filterNot { it.id == orderId }
        persistSavedOrders(updated)
        return updated
    }

    fun clearHistory() {
        prefs.edit().remove(KEY_SAVED_ORDERS).apply()
    }

    private fun persistSavedOrders(orders: List<SavedOrder>) {
        val array = JSONArray()
        for (order in orders) {
            val obj = JSONObject().apply {
                put("id", order.id)
                put("timestampMillis", order.timestampMillis)
                put("total", order.total)
                put("entries", encodeEntries(order.entries))
            }
            array.put(obj)
        }
        prefs.edit().putString(KEY_SAVED_ORDERS, array.toString()).apply()
    }

    private fun encodeEntries(entries: List<OrderEntry>): JSONArray {
        val arr = JSONArray()
        for (entry in entries) {
            arr.put(
                JSONObject().apply {
                    put("id", entry.id)
                    put("amount", entry.amount)
                    put("expression", entry.expression)
                    put("label", entry.label)
                    put("fromCamera", entry.fromCamera)
                }
            )
        }
        return arr
    }

    private fun decodeEntries(array: JSONArray): List<OrderEntry> {
        return buildList {
            for (i in 0 until array.length()) {
                val obj = array.getJSONObject(i)
                add(
                    OrderEntry(
                        id = obj.getString("id"),
                        amount = obj.getDouble("amount"),
                        expression = obj.optString("expression", ""),
                        label = obj.optString("label", ""),
                        fromCamera = obj.optBoolean("fromCamera", false)
                    )
                )
            }
        }
    }

    companion object {
        private const val PREFS_NAME = "tinh_don_storage"
        private const val KEY_CURRENT_ENTRIES = "current_entries"
        private const val KEY_SAVED_ORDERS = "saved_orders"
        private const val MAX_HISTORY_ITEMS = 50
    }
}
