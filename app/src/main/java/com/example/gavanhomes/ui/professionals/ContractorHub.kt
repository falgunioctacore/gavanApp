package com.example.gavanhomes.ui.professionals

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.gavanhomes.data.ApiClient
import com.example.gavanhomes.data.str
import com.example.gavanhomes.ui.common.AppToast
import com.example.gavanhomes.ui.common.Branding
import com.example.gavanhomes.ui.common.KitCard
import com.example.gavanhomes.ui.common.KitDanger
import com.example.gavanhomes.ui.common.KitGood
import com.example.gavanhomes.ui.common.KitInk
import com.example.gavanhomes.ui.common.KitMuted
import com.example.gavanhomes.ui.common.KitSoft
import com.example.gavanhomes.ui.common.Pill
import com.example.gavanhomes.ui.projects.form.Input
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

private fun rows(a: JSONArray?): List<JSONObject> = a?.let { (0 until it.length()).map { i -> it.getJSONObject(i) } } ?: emptyList()
private fun inr(v: Double) = "₹" + com.example.gavanhomes.ui.common.indian(v)
private val Amber = Color(0xFFC47A1A)

/**
 * Contractors, from the admin app (Contractor App spec v2): the dashboard (labour today, behind plan, to verify, payable), the live task photos to verify or send
 * back for rework, RA bills to approve / pay / reject, and the requests the contractors send from the Add sheet. Data: the contractor-hub routes.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ContractorHubSection(api: ApiClient, b: Branding) {
    val scope = rememberCoroutineScope()
    var tab by remember { mutableIntStateOf(0) }
    var dash by remember { mutableStateOf<JSONObject?>(null) }
    var proofs by remember { mutableStateOf<JSONObject?>(null) }
    var bills by remember { mutableStateOf<JSONObject?>(null) }
    var reqs by remember { mutableStateOf<JSONObject?>(null) }
    var orders by remember { mutableStateOf<JSONObject?>(null) }
    var q by remember { mutableStateOf("") }
    var attempt by remember { mutableIntStateOf(0) }
    var error by remember { mutableStateOf<String?>(null) }
    var ask by remember { mutableStateOf<Triple<String, JSONObject, String>?>(null) }   // action · row · title
    var text by remember { mutableStateOf("") }
    var text2 by remember { mutableStateOf("") }
    LaunchedEffect(attempt) {
        error = null
        try {
            withContext(Dispatchers.IO) {
                dash = api.get("/contractor-hub/dashboard"); proofs = api.get("/contractor-hub/proofs"); bills = api.get("/contractor-hub/bills?status=submitted,approved"); reqs = api.get("/contractor-hub/requests"); orders = api.get("/contractor-hub/work-orders")
            }
        } catch (e: Exception) { if (dash == null) error = e.message ?: "Could not load" else AppToast.show(e.message ?: "Could not load everything") }
    }
    fun call(path: String, body: JSONObject) = scope.launch {
        try { val r = withContext(Dispatchers.IO) { api.send("POST", path, body) }; AppToast.show(r.optString("message", "Done")); ask = null; text = ""; text2 = ""; attempt++ }
        catch (e: Exception) { AppToast.show(e.message ?: "Could not save") }
    }
    val t = dash?.optJSONObject("totals")
    val labels = listOf("Today", "To verify (${proofs?.optJSONArray("data")?.length() ?: 0})", "Bills (${bills?.optJSONArray("data")?.length() ?: 0})", "Requests", "Work orders (${orders?.optJSONArray("data")?.length() ?: 0})")
    Column(Modifier.fillMaxWidth().padding(bottom = 24.dp)) {
        Row(Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            labels.forEachIndexed { i, l ->
                Text(l, color = if (tab == i) Color.White else b.base, fontWeight = FontWeight.Bold, fontSize = 12.sp, maxLines = 1,
                    modifier = Modifier.clip(RoundedCornerShape(16.dp)).background(if (tab == i) b.base else b.base.copy(alpha = .1f)).clickable { tab = i; q = "" }.padding(horizontal = 12.dp, vertical = 8.dp))
            }
        }
        if (dash == null) { Text(error ?: "Loading…", color = KitMuted, modifier = Modifier.padding(20.dp)); return@Column }
        if (tab == 0 || tab == 2) Box(Modifier.padding(horizontal = 16.dp)) { Input("Search", q, { q = it }) }
        fun hit(vararg v: String?) = q.isBlank() || v.any { it?.contains(q.trim(), ignoreCase = true) == true }
        when (tab) {
            0 -> {
                ProCard("Today on site", "${t?.optInt("contractors") ?: 0} contractors") {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Tile("${t?.optInt("labour_today") ?: 0}", "Labour today", Modifier.weight(1f))
                        Tile("${t?.optInt("behind") ?: 0}", "Behind plan", Modifier.weight(1f), if ((t?.optInt("behind") ?: 0) > 0) KitDanger else KitInk)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Tile("${t?.optInt("to_verify") ?: 0}", "To verify", Modifier.weight(1f), Amber)
                        Tile(inr(t?.optDouble("payable") ?: 0.0), "Payable", Modifier.weight(1f), b.base)
                    }
                    if ((t?.optInt("no_report") ?: 0) > 0) Text("${t?.optInt("no_report")} contractor(s) have not sent today's report.", color = KitDanger, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
                rows(dash?.optJSONArray("data")).filter { hit(it.optString("name"), it.str("trade"), it.str("projects")) }.forEach { c ->
                    ProCard(c.optString("name"), listOfNotNull(c.str("trade"), if (c.optString("supply_type") == "with_material") "With material" else "Labour only").joinToString(" · ")) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("Labour ${c.optInt("labour_today")}/${c.optInt("labour_total")}", color = KitInk, fontSize = 13.sp, modifier = Modifier.weight(1f))
                            Pill(if (c.optBoolean("report_today")) "Report sent" else "No report", (if (c.optBoolean("report_today")) KitGood else KitDanger).copy(alpha = .14f), if (c.optBoolean("report_today")) KitGood else KitDanger)
                        }
                        Text("Done ${c.optDouble("done_pct")}% · plan ${c.optDouble("plan_pct")}%" + if (c.optBoolean("behind")) " · behind" else "", color = if (c.optBoolean("behind")) KitDanger else KitMuted, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                        Text("To verify ${c.optInt("to_verify")} · open bills ${c.optInt("bills_open")} · payable ${inr(c.optDouble("payable"))}", color = KitMuted, fontSize = 12.sp)
                    }
                }
            }
            1 -> {
                val can = proofs?.optJSONObject("can")?.optBoolean("act") == true
                val list = rows(proofs?.optJSONArray("data"))
                if (list.isEmpty()) ProCard("Nothing to verify") { Text("New task photos from contractors show up here.", color = KitMuted, fontSize = 13.sp) }
                list.forEach { p ->
                    ProCard(p.optString("task"), listOfNotNull(p.str("project"), p.str("contractor"), p.str("at")).joinToString(" · ")) {
                        Text(if (p.opt("inside_site") == true) "Photo taken inside the site boundary" else if (p.opt("inside_site") == false) "Outside the site boundary" else "Place not checked (no boundary set)", color = if (p.opt("inside_site") == true) KitGood else KitMuted, fontSize = 12.sp)
                        p.str("photo")?.let { Text("View photo: $it", color = b.base, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                        if (can) Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Btn("Verify", KitGood) { call("/contractor-hub/proofs/${p.optInt("id")}/verify", JSONObject().put("decision", "verified")) }
                            Btn("Rework", KitDanger) { text = ""; ask = Triple("rework", p, "What should be fixed?") }
                        }
                    }
                }
            }
            2 -> {
                val can = bills?.optJSONObject("can")?.optBoolean("act") == true
                val list = rows(bills?.optJSONArray("data")).filter { hit(it.optString("bill_no"), it.optString("contractor"), it.optString("status")) }
                if (list.isEmpty()) ProCard("No bill is waiting") { Text("RA bills sent by contractors show up here.", color = KitMuted, fontSize = 13.sp) }
                list.forEach { r ->
                    ProCard(r.optString("bill_no"), r.optString("contractor")) {
                        Text("Work ${inr(r.optDouble("work_done"))} − retention ${inr(r.optDouble("retention"))} − TDS ${inr(r.optDouble("tds"))} − penalty ${inr(r.optDouble("penalty"))} − recovery ${inr(r.optDouble("recovery"))}", color = KitMuted, fontSize = 12.sp)
                        Text("Net ${inr(r.optDouble("net"))} · ${r.optString("status")}", color = KitInk, fontWeight = FontWeight.ExtraBold, fontSize = 14.sp)
                        if (can) Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (r.optBoolean("can_approve")) Btn("Approve", KitGood) { text = ""; text2 = ""; ask = Triple("approve", r, "Approve ${r.optString("bill_no")}") }
                            if (r.optBoolean("can_pay")) Btn("Pay (UTR)", b.base) { text = ""; ask = Triple("pay", r, "Pay ${r.optString("bill_no")}") }
                            Btn("Reject", KitDanger) { text = ""; ask = Triple("reject", r, "Why reject this bill?") }
                        }
                        if (!r.optBoolean("can_approve") && !r.optBoolean("can_pay")) r.str("waiting_for")?.let { Text((if (r.optString("status") == "submitted") "Approval waits for: " else "Payment waits for: ") + it, color = Amber, fontWeight = FontWeight.SemiBold, fontSize = 12.sp) }
                    }
                }
            }
            4 -> {
                val can = orders?.optJSONObject("can")?.optBoolean("act") == true
                val list = rows(orders?.optJSONArray("data"))
                if (list.isEmpty()) ProCard("No work orders yet") { Text("Work orders created for contractors show up here.", color = KitMuted, fontSize = 13.sp) }
                list.forEachIndexed { i, w -> WorkOrderCard(api, b, w, can, i == 0) { attempt++ } }
            }
            else -> {
                val can = reqs?.optJSONObject("can")?.optBoolean("act") == true
                val list = rows(reqs?.optJSONArray("data"))
                if (list.isEmpty()) ProCard("No requests") { Text("Material requests, issues and plans from contractors show here.", color = KitMuted, fontSize = 13.sp) }
                list.forEach { r ->
                    ProCard(r.optString("title"), r.optString("contractor") + " · " + r.optString("kind")) {
                        r.str("note")?.let { Text(it, color = KitInk, fontSize = 13.sp) }
                        if (r.optString("kind") == "material" && !r.isNull("qty")) Text("Qty ${r.optString("qty")} ${r.optString("unit")}", color = KitMuted, fontSize = 12.sp)
                        if (r.optString("status") == "open") { if (can) Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { Btn("Done", KitGood) { text = ""; ask = Triple("done", r, "Reply to the contractor (optional)") }; Btn("Reject", KitDanger) { text = ""; ask = Triple("rejected", r, "Reply to the contractor") } } }
                        else Pill(r.optString("status").replaceFirstChar { it.uppercase() }, KitGood.copy(alpha = .14f), KitGood)
                    }
                }
            }
        }
    }
    ask?.let { (action, row, title) ->
        ModalBottomSheet(onDismissRequest = { ask = null }, containerColor = KitCard) {
            Column(Modifier.imePadding().navigationBarsPadding().padding(horizontal = 20.dp).padding(bottom = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(title, fontWeight = FontWeight.ExtraBold, fontSize = 18.sp, color = KitInk)
                when (action) {
                    "approve" -> { Input("Penalty to cut (₹)", text, { text = it.filter { c -> c.isDigit() || c == '.' } }); Input("Material recovery (₹)", text2, { text2 = it.filter { c -> c.isDigit() || c == '.' } }) }
                    "pay" -> Input("UTR / reference *", text, { text = it })
                    else -> Input(if (action == "done") "Reply" else "Reason *", text, { text = it }, singleLine = false)
                }
                Text("Save", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 16.sp, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(b.base).clickable {
                    val id = row.optInt("id")
                    when (action) {
                        "rework" -> if (text.isBlank()) AppToast.show("Say what to fix.") else call("/contractor-hub/proofs/$id/verify", JSONObject().put("decision", "rework").put("note", text.trim()))
                        "approve" -> call("/contractor-hub/bills/$id/decide", JSONObject().put("decision", "approve").put("penalty", text.toDoubleOrNull() ?: 0.0).put("recovery", text2.toDoubleOrNull() ?: 0.0))
                        "pay" -> if (text.isBlank()) AppToast.show("Enter the UTR.") else call("/contractor-hub/bills/$id/decide", JSONObject().put("decision", "pay").put("utr", text.trim()))
                        "reject" -> if (text.isBlank()) AppToast.show("Give a reason.") else call("/contractor-hub/bills/$id/decide", JSONObject().put("decision", "reject").put("reason", text.trim()))
                        else -> call("/contractor-hub/requests/$id/reply", JSONObject().put("status", action).put("reply", text.trim()))
                    }
                }.padding(vertical = 15.dp))
            }
        }
    }
}

/** One work order, collapsible like the website: contract value, measured % and the BOQ items and payment stages to edit. Saves to POST work-orders/{id}/boq. */
@Composable
private fun WorkOrderCard(api: ApiClient, b: Branding, w: JSONObject, can: Boolean, startOpen: Boolean, onSaved: () -> Unit) {
    val scope = rememberCoroutineScope()
    var open by remember { mutableStateOf(startOpen) }
    class It(var name: String, var unit: String, var qty: String, var rate: String, var done: String)
    class St(var title: String, var pct: String)
    fun num(d: Double) = if (d == 0.0) "" else d.toString().removeSuffix(".0")
    val items = remember(w) { mutableStateListOf<It>().also { l -> rows(w.optJSONArray("items")).forEach { l.add(It(it.optString("name"), it.optString("unit", "nos"), num(it.optDouble("qty")), num(it.optDouble("rate")), num(it.optDouble("done_qty")).ifBlank { "0" })) } } }
    val stages = remember(w) { mutableStateListOf<St>().also { l -> rows(w.optJSONArray("stages")).forEach { l.add(St(it.optString("title"), num(it.optDouble("percent")))) } } }
    var ret by remember(w) { mutableStateOf(num(w.optDouble("retention_percent", 5.0))) }
    var pen by remember(w) { mutableStateOf(num(w.optDouble("penalty_per_day", 0.0))) }
    val total = items.sumOf { (it.qty.toDoubleOrNull() ?: 0.0) * (it.rate.toDoubleOrNull() ?: 0.0) }
    val nq = items.sumOf { it.qty.toDoubleOrNull() ?: 0.0 }
    val nd = items.sumOf { minOf(it.done.toDoubleOrNull() ?: 0.0, it.qty.toDoubleOrNull() ?: 0.0) }
    val meas = if (nq > 0) Math.round(nd / nq * 100).toInt() else 0
    val pct = stages.sumOf { it.pct.toDoubleOrNull() ?: 0.0 }
    ProCard(w.optString("number"), listOfNotNull(w.str("contractor"), w.str("project")).joinToString(" · ")) {
        Row(Modifier.clickable { open = !open }, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Pill("${items.size} item" + (if (items.size == 1) "" else "s"), KitSoft, KitInk)
            Pill("$meas% measured", b.base.copy(alpha = .12f), b.base)
            Text(inr(total), color = KitInk, fontWeight = FontWeight.ExtraBold, fontSize = 15.sp, modifier = Modifier.weight(1f), textAlign = TextAlign.End)
            Text(if (open) "▴" else "▾", color = KitMuted, fontSize = 16.sp)
        }
        Box(Modifier.fillMaxWidth().height(3.dp).clip(RoundedCornerShape(2.dp)).background(KitSoft)) { Box(Modifier.fillMaxWidth(meas.coerceIn(0, 100) / 100f).height(3.dp).background(b.base)) }
        if (open) {
            Text("MEASUREMENT ITEMS (BOQ)", color = KitMuted, fontWeight = FontWeight.ExtraBold, fontSize = 11.sp)
            items.forEachIndexed { i, it ->
                Column(Modifier.clip(RoundedCornerShape(12.dp)).background(KitSoft).padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Input("Item", it.name, { v -> items[i] = It(v, it.unit, it.qty, it.rate, it.done) }, readOnly = !can)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Box(Modifier.weight(1f)) { Input("Unit", it.unit, { v -> items[i] = It(it.name, v, it.qty, it.rate, it.done) }, readOnly = !can) }
                        Box(Modifier.weight(1f)) { Input("Qty", it.qty, { v -> items[i] = It(it.name, it.unit, v.filter { c -> c.isDigit() || c == '.' }, it.rate, it.done) }, keyboard = KeyboardType.Decimal, readOnly = !can) }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Box(Modifier.weight(1f)) { Input("Rate (₹)", it.rate, { v -> items[i] = It(it.name, it.unit, it.qty, v.filter { c -> c.isDigit() || c == '.' }, it.done) }, keyboard = KeyboardType.Decimal, readOnly = !can) }
                        Box(Modifier.weight(1f)) { Input("Done qty", it.done, { v -> items[i] = It(it.name, it.unit, it.qty, it.rate, v.filter { c -> c.isDigit() || c == '.' }) }, keyboard = KeyboardType.Decimal, readOnly = !can) }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Amount " + inr((it.qty.toDoubleOrNull() ?: 0.0) * (it.rate.toDoubleOrNull() ?: 0.0)), color = KitInk, fontWeight = FontWeight.Bold, fontSize = 13.sp, modifier = Modifier.weight(1f))
                        if (can) Text("Remove", color = KitDanger, fontWeight = FontWeight.Bold, fontSize = 12.sp, modifier = Modifier.clickable { items.removeAt(i) })
                    }
                }
            }
            if (can) Btn("+ Add item", b.base) { items.add(It("", "nos", "", "", "0")) }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("PAYMENT STAGES", color = KitMuted, fontWeight = FontWeight.ExtraBold, fontSize = 11.sp, modifier = Modifier.weight(1f))
                Pill("${Math.round(pct * 10) / 10.0}% of contract", (if (Math.abs(pct - 100) < .01) KitGood else if (pct > 100) KitDanger else Amber).copy(alpha = .14f), if (Math.abs(pct - 100) < .01) KitGood else if (pct > 100) KitDanger else Amber)
            }
            stages.forEachIndexed { i, st ->
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.weight(2f)) { Input("Stage", st.title, { v -> stages[i] = St(v, st.pct) }, readOnly = !can) }
                    Box(Modifier.weight(1f)) { Input("%", st.pct, { v -> stages[i] = St(st.title, v.filter { c -> c.isDigit() || c == '.' }) }, keyboard = KeyboardType.Decimal, readOnly = !can) }
                    if (can) Text("✕", color = KitDanger, fontSize = 16.sp, modifier = Modifier.clickable { stages.removeAt(i) }.padding(4.dp))
                }
            }
            if (can) Btn("+ Add stage", b.base) { stages.add(St("", "")) }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Box(Modifier.weight(1f)) { Input("Retention %", ret, { ret = it.filter { c -> c.isDigit() || c == '.' } }, keyboard = KeyboardType.Decimal, readOnly = !can) }
                Box(Modifier.weight(1f)) { Input("Penalty / day late (₹)", pen, { pen = it.filter { c -> c.isDigit() || c == '.' } }, keyboard = KeyboardType.Decimal, readOnly = !can) }
            }
            if (can) Btn("Save work order", b.base) {
                val ji = JSONArray(); items.forEach { ji.put(JSONObject().put("name", it.name).put("unit", it.unit.ifBlank { "nos" }).put("qty", it.qty.toDoubleOrNull() ?: 0.0).put("rate", it.rate.toDoubleOrNull() ?: 0.0).put("done_qty", it.done.toDoubleOrNull() ?: 0.0)) }
                val js = JSONArray(); stages.forEach { js.put(JSONObject().put("title", it.title).put("percent", it.pct.toDoubleOrNull() ?: 0.0)) }
                if (items.any { it.name.isBlank() } || stages.any { it.title.isBlank() }) { AppToast.show("Give every item and stage a name."); return@Btn }
                scope.launch {
                    try { val r = withContext(Dispatchers.IO) { api.send("POST", "/contractor-hub/work-orders/${w.optInt("id")}/boq", JSONObject().put("items", ji).put("stages", js).put("retention_percent", ret.toDoubleOrNull() ?: 0.0).put("penalty_per_day", pen.toDoubleOrNull() ?: 0.0)) }; AppToast.show(r.optString("message", "Saved")); onSaved() }
                    catch (e: Exception) { AppToast.show(e.message ?: "Could not save") }
                }
            }
        }
    }
}

@Composable
private fun Tile(value: String, label: String, modifier: Modifier, c: Color = KitInk) {
    Column(modifier.clip(RoundedCornerShape(14.dp)).background(KitSoft).padding(12.dp)) {
        Text(value, color = c, fontWeight = FontWeight.ExtraBold, fontSize = 20.sp, maxLines = 1)
        Text(label, color = KitMuted, fontSize = 11.sp)
    }
}

@Composable
private fun Btn(label: String, c: Color, onClick: () -> Unit) {
    Text(label, color = Color.White, fontWeight = FontWeight.ExtraBold, fontSize = 12.sp, modifier = Modifier.clip(RoundedCornerShape(14.dp)).background(c).clickable { onClick() }.padding(horizontal = 14.dp, vertical = 7.dp))
}

/**
 * Suppliers, from the admin app (Supplier App spec v2): spend by supplier, invoices to check with the 3-way match (approve / return), the questions and issues
 * suppliers send, and the default terms per material category. Data: the supplier-hub routes.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun SupplierHubSection(api: ApiClient, b: Branding) {
    val scope = rememberCoroutineScope()
    var tab by remember { mutableIntStateOf(0) }
    var dash by remember { mutableStateOf<JSONObject?>(null) }
    var invs by remember { mutableStateOf<JSONObject?>(null) }
    var reqs by remember { mutableStateOf<JSONObject?>(null) }
    var terms by remember { mutableStateOf<JSONObject?>(null) }
    var attempt by remember { mutableIntStateOf(0) }
    var error by remember { mutableStateOf<String?>(null) }
    var ask by remember { mutableStateOf<Triple<String, JSONObject, String>?>(null) }
    var text by remember { mutableStateOf("") }
    LaunchedEffect(attempt) {
        error = null
        try { withContext(Dispatchers.IO) { dash = api.get("/supplier-hub/dashboard"); invs = api.get("/supplier-hub/invoices?status=pending,approved"); reqs = api.get("/supplier-hub/requests"); terms = api.get("/supplier-hub/terms") } }
        catch (e: Exception) { if (dash == null) error = e.message ?: "Could not load" }
    }
    fun call(path: String, body: JSONObject) = scope.launch {
        try { val r = withContext(Dispatchers.IO) { api.send("POST", path, body) }; AppToast.show(r.optString("message", "Done")); ask = null; text = ""; attempt++ } catch (e: Exception) { AppToast.show(e.message ?: "Could not save") }
    }
    val t = dash?.optJSONObject("totals")
    val labels = listOf("Spend", "Invoices (${invs?.optJSONArray("data")?.length() ?: 0})", "Requests", "Terms")
    Column(Modifier.fillMaxWidth().padding(bottom = 24.dp)) {
        Row(Modifier.padding(horizontal = 16.dp, vertical = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            labels.forEachIndexed { i, l -> Text(l, color = if (tab == i) Color.White else b.base, fontWeight = FontWeight.Bold, fontSize = 12.sp, maxLines = 1, modifier = Modifier.clip(RoundedCornerShape(16.dp)).background(if (tab == i) b.base else b.base.copy(alpha = .1f)).clickable { tab = i }.padding(horizontal = 12.dp, vertical = 8.dp)) }
        }
        if (dash == null) { Text(error ?: "Loading…", color = KitMuted, modifier = Modifier.padding(20.dp)); return@Column }
        when (tab) {
            0 -> {
                ProCard("Purchase spend", "${t?.optInt("suppliers") ?: 0} suppliers") {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { Tile(inr(t?.optDouble("po_value") ?: 0.0), "PO value", Modifier.weight(1f)); Tile("${t?.optInt("checking") ?: 0}", "Invoices to check", Modifier.weight(1f), Amber) }
                    if ((t?.optInt("mismatch") ?: 0) > 0) Text("${t?.optInt("mismatch")} invoice(s) flagged by the 3-way match.", color = KitDanger, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
                rows(dash?.optJSONArray("data")).forEach { s -> ProCard(s.optString("name")) { Text("PO ${inr(s.optDouble("po_value"))} · invoiced ${inr(s.optDouble("invoiced"))} · checking ${s.optInt("checking")}" + if (s.optInt("mismatch") > 0) " · mismatch ${s.optInt("mismatch")}" else "", color = KitMuted, fontSize = 12.sp) } }
            }
            1 -> {
                val can = invs?.optJSONObject("can")?.optBoolean("act") == true
                val list = rows(invs?.optJSONArray("data"))
                if (list.isEmpty()) ProCard("No invoice is waiting") { Text("Supplier invoices appear here for the 3-way match.", color = KitMuted, fontSize = 13.sp) }
                list.forEach { r ->
                    ProCard((r.str("invoice_no") ?: "Invoice") + " · " + (r.str("supplier") ?: ""), r.str("po")) {
                        Text("${inr(r.optDouble("amount"))} · ${r.optString("status")}" + (r.str("due_date")?.let { " · due $it" } ?: ""), color = KitInk, fontWeight = FontWeight.ExtraBold, fontSize = 14.sp)
                        Text(if (r.optString("match") == "mismatch") "3-way match flagged: ${r.optString("match_note")}" else "3-way match OK (PO rate × GRN qty = invoice)", color = if (r.optString("match") == "mismatch") KitDanger else KitGood, fontSize = 12.sp)
                        if (!r.optBoolean("has_eway")) Text("E-way bill copy missing", color = Amber, fontSize = 12.sp)
                        if (can && r.optString("status") == "pending") Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Btn("Approve", KitGood) { call("/supplier-hub/invoices/${r.optInt("id")}/decide", JSONObject().put("decision", "approve").put("override", r.optString("match") == "mismatch")) }
                            Btn("Return", KitDanger) { text = ""; ask = Triple("return", r, "Why return this invoice?") }
                        }
                    }
                }
            }
            2 -> {
                val can = reqs?.optJSONObject("can")?.optBoolean("act") == true
                val list = rows(reqs?.optJSONArray("data"))
                if (list.isEmpty()) ProCard("No questions or issues") { Text("Supplier questions about requests to quote and issues show here.", color = KitMuted, fontSize = 13.sp) }
                list.forEach { r ->
                    ProCard(r.optString("title"), r.optString("supplier") + " · " + r.optString("kind")) {
                        r.str("note")?.let { Text(it, color = KitInk, fontSize = 13.sp) }
                        if (r.optString("status") == "open") { if (can) Btn("Reply", b.base) { text = ""; ask = Triple("reply", r, "Your answer") } } else Text("Answered: ${r.optString("reply")}", color = KitGood, fontSize = 12.sp)
                    }
                }
            }
            else -> {
                val d = terms?.optJSONObject("data")
                val def = d?.optJSONObject("defaults")
                ProCard("Default terms", "Printed on every request to quote and PO") {
                    def?.let { x -> listOf("payment_term" to "Payment", "advance" to "Advance", "clock_start" to "Clock starts", "retention" to "Retention", "late_penalty" to "Late penalty").forEach { (k, l) -> Text("$l: ${x.optString(k)}", color = KitInk, fontSize = 13.sp) } }
                    Text("Reply ${def?.optInt("reply_hours")} h · replacement ${def?.optInt("replacement_days")} days · collect ${def?.optInt("collect_days")} days · dispute ${def?.optInt("dispute_days")} working days", color = KitMuted, fontSize = 12.sp)
                }
                d?.optJSONObject("categories")?.let { c -> c.keys().forEach { k -> ProCard("Terms — $k") { val x = c.getJSONObject(k); x.keys().forEach { kk -> Text("${kk.replace('_', ' ')}: ${x.optString(kk)}", color = KitInk, fontSize = 13.sp) } } } }
            }
        }
    }
    ask?.let { (action, row, title) ->
        ModalBottomSheet(onDismissRequest = { ask = null }, containerColor = KitCard) {
            Column(Modifier.imePadding().navigationBarsPadding().padding(horizontal = 20.dp).padding(bottom = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(title, fontWeight = FontWeight.ExtraBold, fontSize = 18.sp, color = KitInk)
                Input("Reason / answer *", text, { text = it }, singleLine = false)
                Text("Send", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 16.sp, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(b.base).clickable {
                    if (text.isBlank()) { AppToast.show("Write something first."); return@clickable }
                    if (action == "return") call("/supplier-hub/invoices/${row.optInt("id")}/decide", JSONObject().put("decision", "return").put("reason", text.trim()))
                    else call("/supplier-hub/requests/${row.optInt("id")}/reply", JSONObject().put("reply", text.trim()).put("share", row.optString("kind") == "question"))
                }.padding(vertical = 15.dp))
            }
        }
    }
}
