package com.example.mintly

import android.app.DatePickerDialog
import android.widget.Toast
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.TextStyle as DateTextStyle
import java.util.Locale

// ---------- palette ----------
val Ink = Color(0xFF13201B)
val DeepGreen = Color(0xFF0F3D2E)
val Lime = Color(0xFFC3E6A0)
val Sky = Color(0xFFCCE2FF)
val Peach = Color(0xFFFFCDB1)
val Chip = Color(0xFFF1F3EF)
val Muted = Color(0xFF6B7770)
val Sand = Color(0xFFFFE9C9)
val Blue1 = Color(0xFF1D55B0)

// ---------- helpers ----------
fun inr(n: Long): String {
    val s = Math.abs(n).toString()
    val body = if (s.length <= 3) s else {
        val last3 = s.takeLast(3)
        var rest = s.dropLast(3)
        val parts = mutableListOf<String>()
        while (rest.length > 2) { parts.add(0, rest.takeLast(2)); rest = rest.dropLast(2) }
        if (rest.isNotEmpty()) parts.add(0, rest)
        parts.joinToString(",") + "," + last3
    }
    return (if (n < 0) "-" else "") + "₹" + body
}
fun monthLabel(m: YearMonth) = m.month.getDisplayName(DateTextStyle.FULL, Locale.ENGLISH) + " " + m.year
fun shortDate(d: LocalDate) = "${d.dayOfMonth} " + d.month.getDisplayName(DateTextStyle.SHORT, Locale.ENGLISH)
fun whenLabel(d: LocalDate): String {
    val t = LocalDate.now()
    return when (d) { t -> "Today"; t.minusDays(1) -> "Yesterday"; else -> shortDate(d) }
}
fun Txn.emoji(): String {
    val words = title.lowercase().split(" ")
    return when {
        words.any { it in setOf("coffee", "cafe", "starbucks") } -> "☕"
        words.any { it in setOf("uber", "ola", "cab") } -> "🚕"
        words.any { it in setOf("netflix", "spotify") } -> "🍿"
        words.any { it == "salary" } -> "💼"
        else -> cat.emoji
    }
}
fun Txn.tile(): Color = Color(cat.tile)

// ---------- building blocks ----------
@Composable
fun T(text: String, size: Int, w: FontWeight = FontWeight.Normal, color: Color = Ink,
      modifier: Modifier = Modifier, spacing: Float = 0f) =
    Text(text, modifier = modifier, color = color, fontSize = size.sp, fontWeight = w, letterSpacing = spacing.sp)

@Composable fun W(n: Int) = Spacer(Modifier.width(n.dp))
@Composable fun H(n: Int) = Spacer(Modifier.height(n.dp))

@Composable
fun Pill(text: String, modifier: Modifier = Modifier, bg: Color = Chip, fg: Color = Ink,
         size: Int = 14, onClick: (() -> Unit)? = null) {
    Box(
        modifier.clip(CircleShape).background(bg)
            .then(if (onClick != null) Modifier.clickable { onClick() } else Modifier)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center
    ) { T(text, size, FontWeight.SemiBold, fg) }
}

@Composable
fun CircleBtn(text: String, modifier: Modifier = Modifier, bg: Color = Chip, onClick: () -> Unit) {
    Box(modifier.size(44.dp).clip(CircleShape).background(bg).clickable { onClick() },
        contentAlignment = Alignment.Center) { T(text, 18, FontWeight.Bold) }
}

@Composable
fun DarkButton(text: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Box(modifier.fillMaxWidth().height(60.dp).clip(RoundedCornerShape(30.dp)).background(Ink)
        .clickable { onClick() }, contentAlignment = Alignment.Center) {
        T(text, 17, FontWeight.Bold, Color.White)
    }
}

@Composable
fun TopBar(title: String, back: () -> Unit, trailing: @Composable () -> Unit = { Spacer(Modifier.size(44.dp)) }) {
    Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        CircleBtn("←") { back() }
        Box(Modifier.weight(1f), contentAlignment = Alignment.Center) { T(title, 18, FontWeight.Bold) }
        trailing()
    }
}

@Composable
fun ProgressPill(frac: Float, track: Color, fill: Color, modifier: Modifier, label: String? = null) {
    Box(modifier.clip(CircleShape).background(track)) {
        Box(Modifier.fillMaxHeight().fillMaxWidth(frac.coerceIn(0.02f, 1f)).clip(CircleShape).background(fill))
        if (label != null) T(label, 14, FontWeight.Bold, Ink, Modifier.align(Alignment.CenterStart).padding(start = 14.dp))
    }
}

@Composable
fun MiniLine(values: List<Long>, line: Color, modifier: Modifier) {
    Canvas(modifier) {
        if (values.size < 2) return@Canvas
        val mx = (values.maxOrNull() ?: 1L).coerceAtLeast(1L).toFloat()
        val stepX = size.width / (values.size - 1)
        fun y(v: Long) = size.height - (v / mx) * size.height * 0.75f - size.height * 0.12f
        val path = Path(); val fill = Path()
        values.forEachIndexed { i, v ->
            val x = i * stepX
            if (i == 0) { path.moveTo(x, y(v)); fill.moveTo(x, size.height); fill.lineTo(x, y(v)) }
            else { path.lineTo(x, y(v)); fill.lineTo(x, y(v)) }
        }
        fill.lineTo(size.width, size.height); fill.close()
        drawPath(fill, line.copy(alpha = 0.15f))
        drawPath(path, line, style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
        drawCircle(line, 5.dp.toPx(), Offset(size.width, y(values.last())))
    }
}

@Composable
fun MonthPicker(s: AppState, bg: Color) {
    var open by remember { mutableStateOf(false) }
    Box {
        Pill("${monthLabel(s.month)}  ▾", bg = bg) { open = true }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            (0..11).map { YearMonth.now().minusMonths(it.toLong()) }.forEach { m ->
                DropdownMenuItem(text = { Text(monthLabel(m)) }, onClick = { s.month = m; open = false })
            }
        }
    }
}

@Composable
fun TxnRow(t: Txn, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).clickable { onClick() }.padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(52.dp).clip(RoundedCornerShape(16.dp)).background(t.tile()), contentAlignment = Alignment.Center) {
            T(t.emoji(), 26)
        }
        W(12)
        Column(Modifier.weight(1f)) {
            T(t.title, 16, FontWeight.Bold)
            T("${t.cat.label} · ${whenLabel(t.date)}", 13, color = Muted)
        }
        T((if (t.isIncome) "+" else "−") + inr(t.amount), 17, FontWeight.ExtraBold,
            if (t.isIncome) Color(0xFF2E8B3A) else Ink)
    }
}

@Composable fun Rule() = Box(Modifier.fillMaxWidth().height(1.dp).background(Chip))

// ---------- bottom bar ----------
@Composable
fun BottomBar(current: Screen, nav: (Screen) -> Unit, modifier: Modifier) {
    Row(modifier.clip(RoundedCornerShape(36.dp)).background(Ink).padding(8.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        NavItem("🏠  Home", current is Screen.Home) { nav(Screen.Home) }
        NavItem("📊  Spending", current is Screen.Spending) { nav(Screen.Spending) }
        Box(Modifier.size(48.dp).clip(CircleShape).background(Lime).clickable { nav(Screen.Add) },
            contentAlignment = Alignment.Center) { T("+", 28, FontWeight.Bold, Ink) }
    }
}

@Composable
fun NavItem(label: String, selected: Boolean, onClick: () -> Unit) {
    Box(Modifier.clip(CircleShape).background(if (selected) Color.White.copy(alpha = .18f) else Color.Transparent)
        .clickable { onClick() }.padding(horizontal = 16.dp, vertical = 12.dp), contentAlignment = Alignment.Center) {
        T(label, 14, FontWeight.SemiBold, Color.White)
    }
}

// =====================================================================
//  HOME
// =====================================================================
@Composable
fun HomeScreen(s: AppState, open: (Screen) -> Unit) {
    var showSave by remember { mutableStateOf(false) }
    var showData by remember { mutableStateOf(false) }
    val recent = s.txns.sortedWith(compareByDescending<Txn> { it.day }.thenByDescending { it.id }).take(5)

    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 130.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item { Header { showData = true } }
        item { HeroCard(s) }
        item {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                SpendCard(s, Modifier.weight(1f)) { open(Screen.Spending) }
                SaveCard(s, Modifier.weight(1f)) { showSave = true }
            }
        }
        item {
            Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                T("Recent activity", 22, FontWeight.ExtraBold)
                Spacer(Modifier.weight(1f))
                T("See all", 15, FontWeight.Bold, DeepGreen, Modifier.clickable { open(Screen.All) })
            }
        }
        if (recent.isEmpty()) item { T("No activity yet — tap + to add your first one.", 15, color = Muted) }
        items(recent, key = { it.id }) { t ->
            Column { TxnRow(t) { open(Screen.Detail(t.id)) }; Rule() }
        }
    }
    if (showSave) SavingsDialog(s) { showSave = false }
    if (showData) DataDialog(s) { showData = false }
}

@Composable
fun Header(onAvatar: () -> Unit) {
    val ctx = LocalContext.current
    Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(46.dp).clip(RoundedCornerShape(14.dp)).background(DeepGreen), contentAlignment = Alignment.Center) { T("🌿", 24) }
        W(10)
        T("mintly", 28, FontWeight.ExtraBold)
        Spacer(Modifier.weight(1f))
        CircleBtn("🔔") { Toast.makeText(ctx, "You're all caught up ✨", Toast.LENGTH_SHORT).show() }
        W(10)
        Box(Modifier.size(44.dp).clip(CircleShape).background(Color(0xFFF8C9A0)).clickable { onAvatar() },
            contentAlignment = Alignment.Center) { T("😊", 24) }
    }
}

@Composable
fun HeroCard(s: AppState) {
    val m = s.month
    Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(32.dp)).background(Lime).padding(20.dp)) {
        Box(Modifier.align(Alignment.TopEnd)) {
            T("👛", 72, modifier = Modifier.padding(top = 6.dp, end = 4.dp))
            Box(Modifier.align(Alignment.TopStart).offset(x = (-14).dp, y = (-6).dp).size(40.dp)
                .clip(CircleShape).background(Color(0xFFF7B731)), contentAlignment = Alignment.Center) {
                T("₹", 22, FontWeight.ExtraBold, Color(0xFF8A5A00))
            }
        }
        Column {
            Row(verticalAlignment = Alignment.CenterVertically) {
                T("Available now", 16, FontWeight.SemiBold)
                W(8)
                T(if (s.hideBalance) "🙈" else "👁", 18, modifier = Modifier.clickable { s.hideBalance = !s.hideBalance })
            }
            H(6)
            T(if (s.hideBalance) "₹ ••••••" else inr(s.available(m)), 40, FontWeight.ExtraBold)
            H(10)
            MonthPicker(s, Color.White.copy(alpha = .45f))
            Box(Modifier.padding(vertical = 16.dp).fillMaxWidth().height(1.dp).background(Ink.copy(alpha = .12f)))
            Row(Modifier.fillMaxWidth()) {
                Flow("↙", "Income", s.income(m), Modifier.weight(1f))
                Flow("↗", "Expenses", s.expense(m), Modifier.weight(1f))
            }
        }
    }
}

@Composable
fun Flow(icon: String, label: String, amount: Long, modifier: Modifier) {
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(40.dp).clip(CircleShape).background(Color.White.copy(alpha = .6f)), contentAlignment = Alignment.Center) {
            T(icon, 18, FontWeight.Bold)
        }
        W(10)
        Column { T(label, 13, color = Muted); T(inr(amount), 18, FontWeight.Bold) }
    }
}

@Composable
fun SpendCard(s: AppState, modifier: Modifier, onClick: () -> Unit) {
    val spent = s.expense(s.month)
    val pct = if (s.budget > 0) spent * 100 / s.budget else 0L
    val today = LocalDate.now()
    val values = (9 downTo 0).map { s.spentOn(today.minusDays(it.toLong())) }
    Column(modifier.height(190.dp).clip(RoundedCornerShape(28.dp)).background(Sky).clickable { onClick() }.padding(16.dp)) {
        Row { T("Spending", 16, FontWeight.SemiBold); Spacer(Modifier.weight(1f)); T("↗", 18, FontWeight.Bold) }
        H(8)
        T(inr(spent), 24, FontWeight.ExtraBold)
        T("$pct% of budget", 13, color = Muted)
        Spacer(Modifier.weight(1f))
        MiniLine(values, Blue1, Modifier.fillMaxWidth().height(56.dp))
    }
}

@Composable
fun SaveCard(s: AppState, modifier: Modifier, onClick: () -> Unit) {
    val frac = if (s.goalTarget > 0) s.goalSaved.toFloat() / s.goalTarget else 0f
    Column(modifier.height(190.dp).clip(RoundedCornerShape(28.dp)).background(Peach).clickable { onClick() }.padding(16.dp)) {
        Row { T("Savings", 16, FontWeight.SemiBold); Spacer(Modifier.weight(1f)); T("↗", 18, FontWeight.Bold) }
        H(8)
        T(inr(s.goalSaved), 24, FontWeight.ExtraBold)
        T(s.goalName, 13, color = Muted)
        Spacer(Modifier.weight(1f))
        Row(verticalAlignment = Alignment.CenterVertically) {
            ProgressPill(frac, Color.White.copy(alpha = .65f), Color(0xFFFFB38A),
                Modifier.weight(1f).height(38.dp), "${(frac * 100).toInt()}%")
            W(6)
            T("📷", 40)
        }
    }
}

@Composable
fun SavingsDialog(s: AppState, close: () -> Unit) {
    var name by remember { mutableStateOf(s.goalName) }
    var saved by remember { mutableStateOf(s.goalSaved.toString()) }
    var target by remember { mutableStateOf(s.goalTarget.toString()) }
    val num = KeyboardOptions(keyboardType = KeyboardType.Number)
    AlertDialog(
        onDismissRequest = close,
        title = { Text("Savings goal") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(name, { name = it }, label = { Text("Goal name") }, singleLine = true)
                OutlinedTextField(saved, { saved = it.filter(Char::isDigit).take(9) }, label = { Text("Saved so far (₹)") }, singleLine = true, keyboardOptions = num)
                OutlinedTextField(target, { target = it.filter(Char::isDigit).take(9) }, label = { Text("Goal amount (₹)") }, singleLine = true, keyboardOptions = num)
            }
        },
        confirmButton = {
            TextButton({
                s.goalName = name.ifBlank { "My goal" }
                s.goalSaved = saved.toLongOrNull() ?: 0L
                s.goalTarget = (target.toLongOrNull() ?: 1L).coerceAtLeast(1L)
                s.save(); close()
            }) { Text("Save") }
        },
        dismissButton = { TextButton(close) { Text("Cancel") } }
    )
}

@Composable
fun DataDialog(s: AppState, close: () -> Unit) {
    AlertDialog(
        onDismissRequest = close,
        title = { Text("Your data") },
        text = {
            Column {
                Text("Everything is stored only on this phone.")
                TextButton({ s.resetDemo(); close() }) { Text("Load demo data") }
                TextButton({ s.clearAll(); close() }) { Text("Clear everything & start fresh", color = Color(0xFFD32F2F)) }
            }
        },
        confirmButton = { TextButton(close) { Text("Close") } }
    )
}

// =====================================================================
//  ALL ACTIVITY
// =====================================================================
@Composable
fun AllScreen(s: AppState, back: () -> Unit, open: (Screen) -> Unit) {
    val all = s.txns.sortedWith(compareByDescending<Txn> { it.day }.thenByDescending { it.id })
    Column(Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        TopBar("All activity", back)
        LazyColumn(contentPadding = PaddingValues(bottom = 130.dp)) {
            items(all, key = { it.id }) { t -> Column { TxnRow(t) { open(Screen.Detail(t.id)) }; Rule() } }
        }
    }
}

// =====================================================================
//  SPENDING
// =====================================================================
@Composable
fun SpendingScreen(s: AppState, open: (Screen) -> Unit) {
    val today = LocalDate.now()
    var weekEnd by remember { mutableStateOf(today) }
    var sel by remember { mutableStateOf(today) }
    var editBudget by remember { mutableStateOf(false) }

    val days = (6 downTo 0).map { weekEnd.minusDays(it.toLong()) }
    val amounts = days.map { s.spentOn(it) }
    val maxA = (amounts.maxOrNull() ?: 0L).coerceAtLeast(1L)
    val selAmount = s.spentOn(sel)
    val selList = s.txns.filter { !it.isIncome && it.day == sel.toEpochDay() }.sortedByDescending { it.id }
    val selMonthSpent = s.expense(YearMonth.from(sel))
    val pctMonth = if (selMonthSpent > 0) selAmount * 100 / selMonthSpent else 0L
    val spent = s.expense(s.month)
    val left = s.budget - spent
    val frac = if (s.budget > 0) spent.toFloat() / s.budget else 0f

    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 130.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                T("Spending", 34, FontWeight.ExtraBold)
                Spacer(Modifier.weight(1f))
                MonthPicker(s, Chip)
            }
        }
        item {
            Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(32.dp)).background(Sky).padding(20.dp)) {
                T("YOUR DAILY RHYTHM", 11, FontWeight.Bold, Blue1, spacing = 1.5f)
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        H(6)
                        T(whenLabel(sel), 15, color = Muted)
                        T(inr(selAmount), 44, FontWeight.ExtraBold)
                        T("${selList.size} purchase${if (selList.size == 1) "" else "s"} · $pctMonth% of this month", 13, color = Muted)
                    }
                    T("☕", 60)
                }
                H(18)
                Row(Modifier.fillMaxWidth()) {
                    days.forEachIndexed { i, d ->
                        DayBar(d, amounts[i], maxA, d == sel, Modifier.weight(1f).padding(horizontal = 2.dp)) { sel = d }
                    }
                }
                H(14)
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    CircleBtn("‹", bg = Color.White.copy(alpha = .6f)) { weekEnd = weekEnd.minusDays(7); sel = weekEnd }
                    Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                        T("${shortDate(days.first())} — ${shortDate(days.last())}", 13, FontWeight.Bold)
                    }
                    CircleBtn("›", bg = Color.White.copy(alpha = if (weekEnd >= today) .25f else .6f)) {
                        if (weekEnd < today) {
                            weekEnd = minOf(today, weekEnd.plusDays(7)); sel = weekEnd
                        }
                    }
                }
            }
        }
        item {
            Column {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        T("MONTHLY SPENDING", 11, FontWeight.Bold, Muted, spacing = 1.2f)
                        T(inr(spent), 30, FontWeight.ExtraBold)
                    }
                    Pill("Budget ${inr(s.budget)}  ✎") { editBudget = true }
                }
                H(10)
                ProgressPill(frac, Chip, DeepGreen, Modifier.fillMaxWidth().height(8.dp))
                H(6)
                if (left >= 0) T("${inr(left)} left in your budget", 13, color = Muted)
                else T("${inr(-left)} over your budget", 13, FontWeight.Bold, Color(0xFFD32F2F))
            }
        }
        item { T(if (sel == today) "Today's purchases" else "Purchases · ${shortDate(sel)}", 22, FontWeight.ExtraBold) }
        if (selList.isEmpty()) item { T("Nothing spent on this day 🎉", 15, color = Muted) }
        items(selList, key = { it.id }) { t -> Column { TxnRow(t) { open(Screen.Detail(t.id)) }; Rule() } }
        item {
            Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                T("The bigger picture", 22, FontWeight.ExtraBold)
                Spacer(Modifier.weight(1f))
                T("This month", 14, color = Muted)
            }
        }
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                s.byCategory(s.month).chunked(2).forEach { row ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        row.forEach { (c, a) -> CatChip(c, a, Modifier.weight(1f)) }
                        if (row.size == 1) Spacer(Modifier.weight(1f))
                    }
                }
            }
        }
    }
    if (editBudget) BudgetDialog(s) { editBudget = false }
}

@Composable
fun DayBar(day: LocalDate, amount: Long, maxA: Long, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val frac = amount.toFloat() / maxA
    val target = if (amount == 0L) 8.dp else (30 + 110 * frac).dp
    val h by animateDpAsState(target, tween(450), label = "bar")
    val color = when {
        amount == 0L -> Color(0xFFB5CDF2)
        frac >= .66f -> Blue1
        frac >= .33f -> Color(0xFF3F83E8)
        else -> Color(0xFF7FB0F5)
    }
    Column(
        modifier.clip(RoundedCornerShape(26.dp))
            .background(if (selected) Color.White.copy(alpha = .55f) else Color.Transparent)
            .clickable { onClick() }.padding(vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(Modifier.height(142.dp), contentAlignment = Alignment.BottomCenter) {
            Box(Modifier.width(34.dp).height(h).clip(CircleShape).background(color))
        }
        H(10)
        T(day.dayOfWeek.getDisplayName(DateTextStyle.NARROW, Locale.ENGLISH), 12, color = Muted)
        H(6)
        Box(Modifier.size(28.dp).clip(CircleShape).background(if (selected) Ink else Color.Transparent),
            contentAlignment = Alignment.Center) {
            T("${day.dayOfMonth}", 13, FontWeight.Bold, if (selected) Color.White else Ink)
        }
    }
}

@Composable
fun CatChip(c: Cat, amount: Long, modifier: Modifier) {
    Row(modifier.clip(RoundedCornerShape(22.dp)).background(Chip).padding(horizontal = 14.dp, vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(9.dp).clip(CircleShape).background(Color(c.dot)))
        W(8)
        T(c.label, 12, modifier = Modifier.weight(1f))
        T(inr(amount), 12, FontWeight.Bold)
    }
}

@Composable
fun BudgetDialog(s: AppState, close: () -> Unit) {
    var v by remember { mutableStateOf(s.budget.toString()) }
    AlertDialog(
        onDismissRequest = close,
        title = { Text("Monthly budget") },
        text = {
            OutlinedTextField(v, { v = it.filter(Char::isDigit).take(9) }, singleLine = true,
                prefix = { Text("₹") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
        },
        confirmButton = { TextButton({ s.budget = (v.toLongOrNull() ?: 1L).coerceAtLeast(1L); s.save(); close() }) { Text("Save") } },
        dismissButton = { TextButton(close) { Text("Cancel") } }
    )
}

// =====================================================================
//  TRANSACTION DETAIL
// =====================================================================
@Composable
fun DetailScreen(s: AppState, id: Long, back: () -> Unit) {
    val t = s.txns.firstOrNull { it.id == id }
    if (t == null) { LaunchedEffect(Unit) { back() }; return }
    var menu by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp)) {
        TopBar("Transaction", back) {
            Box {
                CircleBtn("⋯") { menu = true }
                DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                    DropdownMenuItem(text = { Text("Delete") }, onClick = { s.remove(t.id); back() })
                }
            }
        }
        H(8)
        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(32.dp)).background(t.tile()).padding(vertical = 28.dp, horizontal = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally) {
            Box {
                T(t.emoji(), 90)
                T("✨", 24, modifier = Modifier.align(Alignment.TopEnd))
            }
            H(12)
            T(t.title, 22, FontWeight.SemiBold)
            H(4)
            T((if (t.isIncome) "+" else "−") + inr(t.amount), 46, FontWeight.ExtraBold)
            H(12)
            Pill(t.cat.label, bg = Color.White.copy(alpha = .7f))
        }
        H(8)
        InfoRow("Date") { T("${t.date.dayOfMonth} ${shortDate(t.date).substringAfter(' ')} ${t.date.year}", 16, FontWeight.Bold) }
        InfoRow("Payment method") { T(t.method, 16, FontWeight.Bold) }
        InfoRow("Status") { Pill(if (t.isIncome) "✓ Received" else "✓ Paid", bg = Color(0xFFCDEFB5), size = 14) }
        H(24)
        DarkButton("Done") { back() }
    }
}

@Composable
fun InfoRow(label: String, content: @Composable () -> Unit) {
    Column {
        Row(Modifier.fillMaxWidth().padding(vertical = 16.dp), verticalAlignment = Alignment.CenterVertically) {
            T(label, 16)
            Spacer(Modifier.weight(1f))
            content()
        }
        Rule()
    }
}

// =====================================================================
//  ADD TRANSACTION
// =====================================================================
@Composable
fun AddScreen(s: AppState, back: () -> Unit) {
    val ctx = LocalContext.current
    var income by remember { mutableStateOf(false) }
    var title by remember { mutableStateOf("") }
    var amt by remember { mutableStateOf("") }
    var cat by remember { mutableStateOf(Cat.FOOD) }
    var method by remember { mutableStateOf("UPI") }
    var date by remember { mutableStateOf(LocalDate.now()) }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp).imePadding()) {
        TopBar("New transaction", back)
        H(12)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Pill("Expense", bg = if (!income) DeepGreen else Chip, fg = if (!income) Color.White else Ink) { income = false; cat = Cat.FOOD }
            Pill("Income", bg = if (income) DeepGreen else Chip, fg = if (income) Color.White else Ink) { income = true; cat = Cat.INCOME }
        }
        H(16)
        OutlinedTextField(amt, { amt = it.filter(Char::isDigit).take(9) }, Modifier.fillMaxWidth(),
            label = { Text("Amount") }, prefix = { Text("₹") }, singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
        H(10)
        OutlinedTextField(title, { title = it }, Modifier.fillMaxWidth(),
            label = { Text("What was it for? (e.g. Blue Tokai Coffee)") }, singleLine = true)
        H(16)
        T("Category", 15, FontWeight.Bold)
        H(8)
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            val cats = if (income) listOf(Cat.INCOME) else Cat.values().filter { it != Cat.INCOME }
            cats.forEach { c ->
                Pill("${c.emoji} ${c.label}", bg = if (cat == c) DeepGreen else Chip, fg = if (cat == c) Color.White else Ink) { cat = c }
            }
        }
        H(16)
        T("Paid with", 15, FontWeight.Bold)
        H(8)
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("UPI", "Card", "Cash", "Bank").forEach { m ->
                Pill(m, bg = if (method == m) DeepGreen else Chip, fg = if (method == m) Color.White else Ink) { method = m }
            }
        }
        H(16)
        T("Date", 15, FontWeight.Bold)
        H(8)
        Pill("📅  ${whenLabel(date)} · ${shortDate(date)} ${date.year}") {
            DatePickerDialog(ctx, { _, y, mo, d -> date = LocalDate.of(y, mo + 1, d) },
                date.year, date.monthValue - 1, date.dayOfMonth).show()
        }
        H(28)
        DarkButton("Save") {
            val a = amt.toLongOrNull() ?: 0L
            if (a <= 0L) {
                Toast.makeText(ctx, "Enter an amount first", Toast.LENGTH_SHORT).show()
                return@DarkButton
            }
            s.add(Txn(s.nextId(), title.trim().ifBlank { cat.label }, cat, a, date.toEpochDay(), method))
            s.month = YearMonth.from(date)
            back()
        }
    }
}
