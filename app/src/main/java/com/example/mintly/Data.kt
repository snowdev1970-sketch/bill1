package com.example.mintly

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate
import java.time.YearMonth

enum class Cat(val label: String, val emoji: String, val tile: Long, val dot: Long) {
    FOOD("Food & dining", "🍽️", 0xFFFFE3C2, 0xFFE08A2E),
    TRANSPORT("Transport", "🚗", 0xFFD6E6FF, 0xFF3D86F0),
    SHOPPING("Shopping", "🛍️", 0xFFFFD9E4, 0xFFEE7C9B),
    HOUSING("Housing", "🏠", 0xFFD5EFE3, 0xFF2E8B6B),
    ENTERTAINMENT("Entertainment", "🎬", 0xFFE6DCFA, 0xFF8A6BE0),
    INCOME("Income", "💰", 0xFFDDF3C6, 0xFF6BAA3A)
}

data class Txn(
    val id: Long, val title: String, val cat: Cat,
    val amount: Long, val day: Long, val method: String
)

val Txn.isIncome: Boolean get() = cat == Cat.INCOME
val Txn.date: LocalDate get() = LocalDate.ofEpochDay(day)

sealed class Screen {
    object Home : Screen()
    object Spending : Screen()
    object All : Screen()
    object Add : Screen()
    data class Detail(val id: Long) : Screen()
}

class AppState(ctx: Context) {
    private val prefs = ctx.getSharedPreferences("mintly", 0)
    val txns = mutableStateListOf<Txn>()
    var budget by mutableStateOf(40000L)
    var opening by mutableStateOf(0L)
    var goalName by mutableStateOf("My goal")
    var goalTarget by mutableStateOf(10000L)
    var goalSaved by mutableStateOf(0L)
    var month by mutableStateOf(YearMonth.now())
    var hideBalance by mutableStateOf(false)

    init { load() }

    private fun load() {
        val raw = prefs.getString("data", null)
        if (raw == null) { seed(); return }
        val o = JSONObject(raw)
        budget = o.getLong("budget"); opening = o.getLong("opening")
        goalName = o.getString("goalName"); goalTarget = o.getLong("goalTarget"); goalSaved = o.getLong("goalSaved")
        txns.clear()
        val a = o.getJSONArray("txns")
        for (i in 0 until a.length()) {
            val t = a.getJSONObject(i)
            txns.add(Txn(t.getLong("id"), t.getString("title"), Cat.valueOf(t.getString("cat")),
                t.getLong("amt"), t.getLong("day"), t.getString("method")))
        }
    }

    fun save() {
        val arr = JSONArray()
        txns.forEach {
            arr.put(JSONObject().put("id", it.id).put("title", it.title).put("cat", it.cat.name)
                .put("amt", it.amount).put("day", it.day).put("method", it.method))
        }
        val o = JSONObject().put("budget", budget).put("opening", opening).put("goalName", goalName)
            .put("goalTarget", goalTarget).put("goalSaved", goalSaved).put("txns", arr)
        prefs.edit().putString("data", o.toString()).apply()
    }

    /** Demo data so the app looks alive on first launch. */
    fun seed() {
        txns.clear()
        val today = LocalDate.now()
        val first = today.withDayOfMonth(1).toEpochDay()
        val t0 = today.toEpochDay()
        var n = 1L
        fun add(title: String, cat: Cat, amt: Long, off: Int, method: String) {
            txns.add(Txn(n++, title, cat, amt, maxOf(first, t0 - off), method))
        }
        add("Salary", Cat.INCOME, 82500, 100, "Bank")
        add("Rent", Cat.HOUSING, 16500, 100, "Bank")
        add("Groceries", Cat.FOOD, 1850, 9, "UPI")
        add("Ola", Cat.TRANSPORT, 500, 9, "UPI")
        add("Amazon", Cat.SHOPPING, 1000, 6, "Card")
        add("Metro recharge", Cat.TRANSPORT, 300, 5, "UPI")
        add("Swiggy", Cat.FOOD, 620, 4, "UPI")
        add("Netflix", Cat.ENTERTAINMENT, 869, 3, "Card")
        add("Zomato", Cat.FOOD, 540, 3, "UPI")
        add("Myntra", Cat.SHOPPING, 1340, 1, "Card")
        add("Uber", Cat.TRANSPORT, 265, 0, "UPI")
        add("Blue Tokai Coffee", Cat.FOOD, 340, 0, "UPI")
        budget = 40000L; opening = 74860L
        goalName = "Camera fund"; goalTarget = 60000L; goalSaved = 36000L
        save()
    }

    fun resetDemo() { prefs.edit().clear().apply(); seed() }

    fun clearAll() {
        txns.clear(); opening = 0L; goalSaved = 0L; goalName = "My goal"; goalTarget = 10000L
        save()
    }

    fun nextId(): Long = (txns.maxOfOrNull { it.id } ?: 0L) + 1L
    fun add(t: Txn) { txns.add(t); save() }
    fun remove(id: Long) { txns.removeAll { it.id == id }; save() }

    fun monthTxns(m: YearMonth) = txns.filter { YearMonth.from(it.date) == m }
    fun income(m: YearMonth): Long = monthTxns(m).filter { it.isIncome }.sumOf { it.amount }
    fun expense(m: YearMonth): Long = monthTxns(m).filter { !it.isIncome }.sumOf { it.amount }
    fun available(m: YearMonth): Long {
        val end = m.atEndOfMonth().toEpochDay()
        return opening + txns.filter { it.day <= end }.sumOf { if (it.isIncome) it.amount else -it.amount }
    }
    fun spentOn(d: LocalDate): Long =
        txns.filter { !it.isIncome && it.day == d.toEpochDay() }.sumOf { it.amount }
    fun byCategory(m: YearMonth): List<Pair<Cat, Long>> =
        Cat.values().filter { it != Cat.INCOME }.map { c -> c to monthTxns(m).filter { it.cat == c }.sumOf { it.amount } }
}
