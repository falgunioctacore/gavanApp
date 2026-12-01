package com.example.gavanhomes.ui.cp

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.gavanhomes.data.ApiClient
import com.example.gavanhomes.data.ApiException
import com.example.gavanhomes.data.str
import com.example.gavanhomes.ui.common.AppToast
import com.example.gavanhomes.ui.common.Branding
import com.example.gavanhomes.ui.common.KitCard
import com.example.gavanhomes.ui.common.KitDanger
import com.example.gavanhomes.ui.common.KitGood
import com.example.gavanhomes.ui.common.KitInk
import com.example.gavanhomes.ui.common.KitMuted
import com.example.gavanhomes.ui.common.KitPage
import com.example.gavanhomes.ui.common.KitSoft
import com.example.gavanhomes.ui.common.SwalConfirm
import com.example.gavanhomes.ui.inventory.InvAmber
import com.example.gavanhomes.ui.projects.form.Input
import com.example.gavanhomes.ui.projects.form.PickerField
import com.example.gavanhomes.ui.tasks.Card
import com.example.gavanhomes.ui.tasks.Fact
import com.example.gavanhomes.ui.tasks.Pick
import com.example.gavanhomes.ui.tasks.objs
import com.example.gavanhomes.ui.tasks.prettyDay
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject

/** "₹1,23,456" / "₹1,23,456.50" */
internal fun inr(v: Double): String {
    val f = java.text.NumberFormat.getNumberInstance(java.util.Locale("en", "IN"))
    f.maximumFractionDigits = 2
    f.minimumFractionDigits = if (v == Math.floor(v)) 0 else 2
    return "₹" + f.format(v)
}

@Composable
private fun SmallButton(text: String, tint: Color, enabled: Boolean = true, onClick: () -> Unit) {
    Text(text, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp,
        modifier = Modifier.clip(RoundedCornerShape(12.dp)).background(if (enabled) tint else KitMuted).clickable(enabled = enabled) { onClick() }.padding(horizontal = 14.dp, vertical = 9.dp))
}

@Composable
private fun Loading(error: String?, b: Branding, retry: () -> Unit) {
    Box(Modifier.fillMaxWidth().padding(36.dp), contentAlignment = Alignment.Center) {
        if (error == null) com.example.gavanhomes.ui.common.EstateLoader(b.base) else com.example.gavanhomes.ui.common.EstateError(error, color = b.base, modifier = Modifier.padding(8.dp), onRetry = retry)
    }
}

/** One payout: what was earned, the TDS taken, how it stands — and Approve / Reject for the person who may decide it. */
@Composable
private fun PaymentRow(api: ApiClient, p: JSONObject, withPartner: Boolean, onChanged: () -> Unit) {
    val scope = rememberCoroutineScope()
    var reject by remember { mutableStateOf(false) }
    var reason by remember { mutableStateOf("") }
    var approve by remember { mutableStateOf(false) }
    val status = p.optString("status")
    val tint = when (status) { "approved" -> KitGood; "pending" -> InvAmber; else -> KitDanger }
    fun decide(body: JSONObject) = scope.launch {
        try { val r = withContext(Dispatchers.IO) { api.send("POST", "/cp-center/${p.optInt("cp_id")}/payments/${p.optInt("id")}/decide", body) }; AppToast.show(r.optString("message", "Saved")); onChanged() }
        catch (e: Exception) { AppToast.show(e.message ?: "Could not save") }
    }
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(KitSoft).padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(if (withPartner) p.str("partner") ?: "Partner" else prettyDay(p.str("date")) ?: "", color = KitInk, fontWeight = FontWeight.ExtraBold, fontSize = 14.sp, modifier = Modifier.weight(1f))
            Text(when (status) { "approved" -> "Paid"; "pending" -> "Waiting"; else -> "Rejected" }, color = tint, fontWeight = FontWeight.ExtraBold, fontSize = 11.sp)
        }
        Text("${inr(p.optDouble("amount"))} commission − ${inr(p.optDouble("tds"))} TDS = ${inr(p.optDouble("net"))}", color = KitInk, fontSize = 13.sp)
        Text(listOfNotNull(if (withPartner) prettyDay(p.str("date")) else null, p.str("mode"), p.str("reference"), p.str("project"), p.str("by")?.let { "by $it" }).joinToString(" · "), color = KitMuted, fontSize = 11.5.sp)
        p.str("reason")?.let { Text("Rejected: $it", color = KitDanger, fontSize = 12.sp) }
        if (p.optBoolean("can_decide")) Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 4.dp)) {
            SmallButton("Approve", KitGood) { approve = true }
            SmallButton("Reject", KitDanger) { reject = !reject }
        }
        if (reject) {
            Input("Reason for rejecting", reason, { reason = it })
            SmallButton("Reject this payment", KitDanger, reason.isNotBlank()) { reject = false; decide(JSONObject().put("decision", "reject").put("reason", reason.trim())) }
        }
    }
    if (approve) SwalConfirm(title = "Approve this payment?", text = "${inr(p.optDouble("net"))} is paid and the voucher goes into the accounts.", confirmText = "Approve",
        onConfirm = { approve = false; decide(JSONObject().put("decision", "approve")) }, onCancel = { approve = false })
}

/** The payable list across all partners. Data: GET /cp-center/commissions. */
@Composable
internal fun CommissionTab(api: ApiClient, b: Branding, onOpen: (Int) -> Unit) {
    var d by remember { mutableStateOf<JSONObject?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var attempt by remember { mutableIntStateOf(0) }
    LaunchedEffect(attempt) { error = null; try { d = withContext(Dispatchers.IO) { api.detail("/cp-center/commissions") } } catch (e: Exception) { error = e.message ?: "Could not load" } }
    val x = d ?: return Loading(error, b) { attempt++ }
    val t = x.optJSONObject("totals") ?: JSONObject()
    Card("Commission", "All partners") {
        Fact("Earned", inr(t.optDouble("earned"))); Fact("Paid", inr(t.optDouble("paid"))); Fact("Waiting for approval", inr(t.optDouble("waiting")))
        Fact("Payable now", inr(t.optDouble("payable"))); Fact("TDS deducted", inr(t.optDouble("tds")))
    }
    val pending = x.objs("pending")
    if (pending.isNotEmpty()) {
        Text("Waiting for approval", color = KitInk, fontWeight = FontWeight.ExtraBold, fontSize = 15.sp)
        pending.forEach { p -> PaymentRow(api, p, true) { attempt++ } }
    }
    Text("Payable list", color = KitInk, fontWeight = FontWeight.ExtraBold, fontSize = 15.sp)
    val rows = x.objs("partners")
    if (rows.isEmpty()) Text("No commission yet. It appears when a booking from a partner's lead is approved.", color = KitMuted, fontSize = 13.sp)
    rows.forEach { r ->
        Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(KitCard).clickable { onOpen(r.optInt("cp_id")) }.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(listOfNotNull(r.str("code"), r.str("name")).joinToString(" · "), color = KitInk, fontWeight = FontWeight.ExtraBold, fontSize = 14.sp)
                Text(r.optString("rule") + if (r.optBoolean("has_pan")) "" else " · No PAN", color = if (r.optBoolean("has_pan")) KitMuted else KitDanger, fontSize = 12.sp)
                Text("Earned ${inr(r.optDouble("earned"))} · paid ${inr(r.optDouble("paid"))}", color = KitMuted, fontSize = 12.sp)
            }
            Column(horizontalAlignment = Alignment.End) { Text(inr(r.optDouble("payable")), color = InvAmber, fontWeight = FontWeight.ExtraBold, fontSize = 15.sp); Text("payable", color = KitMuted, fontSize = 11.sp) }
        }
    }
}

/** A partner's commission on their page: rule, balance, bookings, payments, pay out. Data: GET /cp-center/{id}/commission. */
@Composable
internal fun PartnerCommission(api: ApiClient, b: Branding, id: Int, version: Int, onChanged: () -> Unit) {
    var d by remember(id) { mutableStateOf<JSONObject?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var attempt by remember { mutableIntStateOf(0) }
    var rule by remember { mutableStateOf(false) }
    var pay by remember { mutableStateOf(false) }
    LaunchedEffect(id, version, attempt) { error = null; try { d = withContext(Dispatchers.IO) { api.detail("/cp-center/$id/commission") } } catch (e: Exception) { error = e.message ?: "Could not load" } }
    val x = d ?: return Loading(error, b) { attempt++ }
    val can = x.optJSONObject("can") ?: JSONObject()
    val bal = x.optJSONObject("balance") ?: JSONObject()
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(KitCard).padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Commission", fontWeight = FontWeight.ExtraBold, color = KitInk, fontSize = 15.sp)
        Fact("Rule", x.optJSONObject("rule")?.optString("text"))
        Fact("Earned", inr(bal.optDouble("earned"))); Fact("Paid", inr(bal.optDouble("paid"))); Fact("Waiting for approval", inr(bal.optDouble("waiting")))
        Text(inr(bal.optDouble("payable")), fontWeight = FontWeight.ExtraBold, color = InvAmber, fontSize = 20.sp)
        Text("Payable now", color = KitMuted, fontSize = 11.sp)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (can.optBoolean("rule")) SmallButton("Set rule", KitInk) { rule = true }
            if (can.optBoolean("commission") && bal.optDouble("payable") > 0) SmallButton("Pay out", b.base) { pay = true }
        }
    }
    val bookings = x.objs("bookings")
    if (bookings.isNotEmpty()) Card("Bookings", "Commission is earned when a booking is approved") {
        bookings.forEach { c ->
            Fact(listOfNotNull(c.str("booking"), c.str("customer"), c.str("project")).joinToString(" · "),
                if (c.optString("status") == "cancelled") "Cancelled" else "${inr(c.optDouble("amount"))} (${c.optString("rule")} on ${inr(c.optDouble("bsp"))})")
        }
    }
    val payments = x.objs("payments")
    if (payments.isNotEmpty()) {
        Text("Payments", color = KitInk, fontWeight = FontWeight.ExtraBold, fontSize = 15.sp)
        payments.forEach { p -> PaymentRow(api, p, false) { attempt++; onChanged() } }
    }
    if (rule) RuleSheet(api, id, x.optJSONObject("rule") ?: JSONObject(), onClose = { rule = false }) { rule = false; attempt++; onChanged() }
    if (pay) PayoutSheet(api, b, id, x, onClose = { pay = false }) { pay = false; attempt++; onChanged() }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun RuleSheet(api: ApiClient, id: Int, rule: JSONObject, onClose: () -> Unit, onSaved: () -> Unit) {
    val scope = rememberCoroutineScope()
    var type by remember { mutableStateOf(rule.str("type").orEmpty()) }
    var value by remember { mutableStateOf(if (rule.isNull("value")) "" else rule.optString("value").removeSuffix(".0")) }
    var error by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    ModalBottomSheet(onDismissRequest = onClose, containerColor = KitPage) {
        Column(Modifier.navigationBarsPadding().imePadding().padding(horizontal = 20.dp).padding(bottom = 20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("Commission rule", fontWeight = FontWeight.ExtraBold, fontSize = 18.sp, color = KitInk)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("" to "League brokerage", "percent" to "% of basic sale price", "flat" to "Flat per booking").forEach { (k, l) -> Pick(l, type == k, KitInk) { type = k } }
            }
            if (type.isNotEmpty()) Input(if (type == "percent") "Percentage" else "Amount (₹)", value, { value = it.filter { c -> c.isDigit() || c == '.' } }, error, keyboard = KeyboardType.Decimal)
            Text("Bookings already given a rule keep it.", color = KitMuted, fontSize = 12.sp)
            SmallButton(if (busy) "Saving…" else "Save rule", KitGood, !busy && (type.isEmpty() || value.toDoubleOrNull() != null)) {
                busy = true; error = null
                scope.launch {
                    try {
                        val body = JSONObject().put("commission_type", type.ifEmpty { JSONObject.NULL }).put("commission_value", if (type.isEmpty()) JSONObject.NULL else value.toDouble())
                        val r = withContext(Dispatchers.IO) { api.send("POST", "/cp-center/$id/rule", body) }
                        AppToast.show(r.optString("message", "Saved")); onSaved()
                    } catch (e: ApiException) { error = e.errors.values.firstOrNull() ?: e.message } catch (e: Exception) { error = e.message ?: "Could not save" }
                    busy = false
                }
            }
        }
    }
}

/** The payout voucher: amount, TDS 194H (worked out by the server, editable), date, project accounts, mode and bank. */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun PayoutSheet(api: ApiClient, b: Branding, id: Int, x: JSONObject, onClose: () -> Unit, onSaved: () -> Unit) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val scope = rememberCoroutineScope()
    val options = x.optJSONObject("pay") ?: JSONObject()
    val tdsInfo = x.optJSONObject("tds") ?: JSONObject()
    val payable = x.optJSONObject("balance")?.optDouble("payable") ?: 0.0
    var amount by remember { mutableStateOf(payable.toString().removeSuffix(".0")) }
    var tds by remember { mutableStateOf(tdsInfo.optString("tds", "0").removeSuffix(".0")) }
    var date by remember { mutableStateOf(java.time.LocalDate.now().toString()) }
    var project by remember { mutableIntStateOf(0) }
    var mode by remember { mutableStateOf("Bank Transfer") }
    var bank by remember { mutableIntStateOf(0) }
    var reference by remember { mutableStateOf("") }
    var errors by remember { mutableStateOf<Map<String, String>>(emptyMap()) }
    var busy by remember { mutableStateOf(false) }
    var sheet by remember { mutableStateOf<String?>(null) }
    var confirm by remember { mutableStateOf(false) }
    val projects = options.objs("projects")
    val banks = options.objs("banks").filter { it.optInt("project_id") == project }
    LaunchedEffect(project) { bank = banks.firstOrNull()?.optInt("id") ?: 0 }
    LaunchedEffect(amount) {
        val a = amount.toDoubleOrNull() ?: return@LaunchedEffect
        kotlinx.coroutines.delay(400)
        runCatching { withContext(Dispatchers.IO) { api.detail("/cp-center/$id/commission?amount=$a") } }.getOrNull()?.optJSONObject("tds")?.let { tds = it.optString("tds", "0").removeSuffix(".0") }
    }
    val net = (amount.toDoubleOrNull() ?: 0.0) - (tds.toDoubleOrNull() ?: 0.0)
    fun send() {
        busy = true; errors = emptyMap()
        scope.launch {
            try {
                val body = JSONObject().put("amount", amount.toDoubleOrNull() ?: 0.0).put("tds_amount", tds.toDoubleOrNull() ?: 0.0).put("paid_on", date)
                    .put("project_id", if (project > 0) project else JSONObject.NULL).put("mode", mode).put("bank_account_id", if (mode != "Cash" && bank > 0) bank else JSONObject.NULL).put("reference", reference.trim())
                val r = withContext(Dispatchers.IO) { api.send("POST", "/cp-center/$id/payments", body) }
                AppToast.show(r.optString("message", "Saved")); onSaved()
            } catch (e: ApiException) { errors = e.errors.ifEmpty { mapOf("amount" to (e.message ?: "Could not save")) } }
            catch (e: Exception) { AppToast.show(e.message ?: "Could not save") }
            busy = false
        }
    }
    ModalBottomSheet(onDismissRequest = onClose, containerColor = KitPage) {
        Column(Modifier.navigationBarsPadding().imePadding().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(bottom = 20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("Pay commission", fontWeight = FontWeight.ExtraBold, fontSize = 18.sp, color = KitInk)
            Text("Payable ${inr(payable)}. TDS ${tdsInfo.optDouble("pct")}% once the year's commission passes ${inr(tdsInfo.optDouble("threshold"))}" + if (tdsInfo.optBoolean("has_pan")) "." else " — no PAN, higher rate.", color = KitMuted, fontSize = 12.sp)
            Input("Commission (₹)", amount, { amount = it.filter { c -> c.isDigit() || c == '.' } }, errors["amount"], keyboard = KeyboardType.Decimal)
            Input("TDS 194H (₹)", tds, { tds = it.filter { c -> c.isDigit() || c == '.' } }, errors["tds_amount"], keyboard = KeyboardType.Decimal)
            PickerField("Date", prettyDay(date), errors["paid_on"]) {
                val day = java.time.LocalDate.parse(date)
                android.app.DatePickerDialog(context, { _, y, m, dd -> date = java.time.LocalDate.of(y, m + 1, dd).toString() }, day.year, day.monthValue - 1, day.dayOfMonth).show()
            }
            PickerField("Project accounts", projects.firstOrNull { it.optInt("id") == project }?.optString("name"), errors["project_id"]) { sheet = "project" }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                options.optJSONArray("modes")?.let { a -> (0 until a.length()).map { a.getString(it) } }.orEmpty().forEach { m -> Pick(m, mode == m, KitInk) { mode = m } }
            }
            if (mode != "Cash") PickerField("Bank account", banks.firstOrNull { it.optInt("id") == bank }?.optString("name") ?: if (project > 0) "This project has no bank account" else "Choose the project first", errors["bank_account_id"]) { if (banks.isNotEmpty()) sheet = "bank" }
            Input("Reference / UTR", reference, { reference = it })
            Text("Net to pay: ${inr(net)}", color = KitInk, fontWeight = FontWeight.ExtraBold, fontSize = 15.sp)
            Text(if (busy) "Saving…" else "Record payout", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 16.sp, textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(if (busy || (amount.toDoubleOrNull() ?: 0.0) <= 0) KitMuted else KitGood)
                    .clickable(enabled = !busy && (amount.toDoubleOrNull() ?: 0.0) > 0) { confirm = true }.padding(vertical = 14.dp))
        }
    }
    if (sheet == "project") com.example.gavanhomes.ui.leads.ChoiceSheet("Project accounts", projects.map { com.example.gavanhomes.ui.leads.Choice(it.optInt("id").toString(), it.optString("name")) }, project.toString(), b, onClose = { sheet = null }) { project = it.toIntOrNull() ?: 0; sheet = null }
    if (sheet == "bank") com.example.gavanhomes.ui.leads.ChoiceSheet("Bank account", banks.map { com.example.gavanhomes.ui.leads.Choice(it.optInt("id").toString(), it.optString("name")) }, bank.toString(), b, onClose = { sheet = null }) { bank = it.toIntOrNull() ?: 0; sheet = null }
    if (confirm) SwalConfirm(title = "Record this payout?", text = "${inr(amount.toDoubleOrNull() ?: 0.0)} commission, ${inr(tds.toDoubleOrNull() ?: 0.0)} TDS, ${inr(net)} to pay.", confirmText = "Yes, record",
        onConfirm = { confirm = false; send() }, onCancel = { confirm = false })
}

/** The log of updates sent to partners, each with what happened per partner, and a retry for the failed ones. */
@Composable
internal fun SentUpdates(api: ApiClient, b: Branding, rows: List<JSONObject>, canRetry: Boolean, onRetried: () -> Unit) {
    val scope = rememberCoroutineScope()
    var open by remember { mutableIntStateOf(0) }
    var busy by remember { mutableStateOf(false) }
    Text("“Sent” means the WhatsApp gateway accepted the message. It does not report whether the phone received it.", color = KitMuted, fontSize = 12.sp)
    if (rows.isEmpty()) Text("Nothing has been sent yet.", color = KitMuted, fontSize = 14.sp, modifier = Modifier.padding(12.dp))
    rows.forEach { u ->
        val id = u.optInt("id")
        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(KitCard).clickable { open = if (open == id) 0 else id }.padding(14.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Text(listOfNotNull(u.str("at"), u.str("by"), u.str("project")).joinToString(" · "), color = KitMuted, fontSize = 11.5.sp)
            Text(u.optString("message"), color = KitInk, fontSize = 14.sp)
            Row {
                Text("${u.optInt("sent")} sent", color = KitGood, fontWeight = FontWeight.ExtraBold, fontSize = 12.sp)
                if (u.optInt("failed") > 0) Text("   ${u.optInt("failed")} failed", color = KitDanger, fontWeight = FontWeight.ExtraBold, fontSize = 12.sp)
                Text("   of ${u.optInt("partners")}   " + if (open == id) "▴" else "▾", color = KitMuted, fontSize = 12.sp)
            }
            if (open == id) u.objs("recipients").forEach { r ->
                Text(listOfNotNull(r.str("name"), r.str("mobile")).joinToString(" · ") + if (r.optString("status") == "sent") " — sent" else " — failed: " + (r.str("error") ?: ""),
                    color = if (r.optString("status") == "sent") KitInk else KitDanger, fontSize = 12.sp)
            }
            if (canRetry && u.optInt("failed") > 0) SmallButton("Retry failed", b.base, !busy) {
                busy = true
                scope.launch {
                    try { val r = withContext(Dispatchers.IO) { api.send("POST", "/cp-center/updates/$id/retry", JSONObject()) }; AppToast.show(r.optString("message")); onRetried() }
                    catch (e: Exception) { AppToast.show(e.message ?: "Could not retry") }
                    busy = false
                }
            }
        }
    }
}

/** The "Sent updates" tab of the partner desk. Data: GET /cp-center/updates. */
@Composable
internal fun SentUpdatesTab(api: ApiClient, b: Branding, projectUuid: String?) {
    var d by remember { mutableStateOf<JSONObject?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var attempt by remember { mutableIntStateOf(0) }
    LaunchedEffect(attempt, projectUuid) { error = null; try { d = withContext(Dispatchers.IO) { api.get("/cp-center/updates" + (projectUuid?.let { "?project=$it" } ?: "")) } } catch (e: Exception) { error = e.message ?: "Could not load" } }
    val x = d ?: return Loading(error, b) { attempt++ }
    val can = x.optJSONObject("can")
    SentUpdates(api, b, x.objs("data"), can?.optBoolean("edit") == true || can?.optBoolean("broadcast") == true) { attempt++ }
}
