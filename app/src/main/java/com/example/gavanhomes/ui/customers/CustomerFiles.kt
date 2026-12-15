package com.example.gavanhomes.ui.customers

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.gavanhomes.data.ApiClient
import com.example.gavanhomes.data.FormPart
import com.example.gavanhomes.data.str
import com.example.gavanhomes.ui.common.AppToast
import com.example.gavanhomes.ui.common.Downloads
import com.example.gavanhomes.ui.common.KitDanger
import com.example.gavanhomes.ui.common.KitGood
import com.example.gavanhomes.ui.common.KitInk
import com.example.gavanhomes.ui.common.KitMuted
import com.example.gavanhomes.ui.common.SwalConfirm
import com.example.gavanhomes.ui.leads.SmallAction
import com.example.gavanhomes.ui.projects.form.readPicked
import com.example.gavanhomes.ui.tasks.Card
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject

private fun mimeOf(name: String): String = when (name.substringAfterLast('.', "").lowercase()) {
    "pdf" -> "application/pdf"; "png" -> "image/png"; "jpg", "jpeg" -> "image/jpeg"; "webp" -> "image/webp"
    "doc" -> "application/msword"; "docx" -> "application/vnd.openxmlformats-officedocument.wordprocessingml.document"
    "xls" -> "application/vnd.ms-excel"; "xlsx" -> "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"
    "csv" -> "text/csv"; "txt" -> "text/plain"; "zip" -> "application/zip"; else -> "application/octet-stream"
}

/** The customer page's Files and Receipts cards, plus "Send login" — the same things as the website's customer tabs. */
@Composable
fun CustomerFilesCards(api: ApiClient, uuid: String, id: Int, x: JSONObject, reload: () -> Unit, onChanged: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val can = x.optJSONObject("can") ?: JSONObject()
    val base = "/projects/$uuid/customer-center"
    var busy by remember { mutableStateOf(false) }
    var askLogin by remember { mutableStateOf(false) }
    var delDoc by remember { mutableStateOf<JSONObject?>(null) }

    fun run(ok: String, call: () -> JSONObject, after: () -> Unit = { reload(); onChanged() }) {
        if (busy) return
        busy = true
        scope.launch {
            try { val r = withContext(Dispatchers.IO) { call() }; AppToast.show(r.str("message") ?: ok); after() }
            catch (e: Exception) { AppToast.show(e.message ?: "Could not do that") }
            busy = false
        }
    }
    fun save(path: String, fallback: String) {
        if (busy) return
        busy = true
        scope.launch {
            try {
                val (served, bytes) = withContext(Dispatchers.IO) { api.download(path) }
                val name = if (served == "export") fallback else served
                val mime = mimeOf(name)
                val uri = withContext(Dispatchers.IO) { Downloads.save(context, name, mime, bytes) }
                Downloads.notifyReady(context, "File ready", name, mime, uri)
                AppToast.show("Saved to Downloads/GavanHomes")
            } catch (e: Exception) { AppToast.show(e.message ?: "Could not download") }
            busy = false
        }
    }

    val pick = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        val f = uri?.let { readPicked(context, it, 20) } ?: return@rememberLauncherForActivityResult
        run("File uploaded", { api.sendForm("$base/customers/$id/documents", listOf(FormPart("document", fileName = f.name, mime = f.mime, bytes = f.bytes))) })
    }

    val docs = x.optJSONArray("documents")?.let { a -> (0 until a.length()).map { a.getJSONObject(it) } }.orEmpty()
    val receipts = x.optJSONArray("receipts")?.let { a -> (0 until a.length()).map { a.getJSONObject(it) } }.orEmpty()
    val open = x.optJSONArray("open_payments")?.let { a -> (0 until a.length()).map { a.getJSONObject(it) } }.orEmpty()

    if (can.optBoolean("edit_customer")) Card("Portal login") {
        Text("Send the customer a link to set their own password. It goes by e-mail and WhatsApp.", color = KitMuted, fontSize = 12.sp)
        Row(Modifier.padding(top = 8.dp)) { SmallAction("✉  Send login", KitGood) { askLogin = true } }
    }

    Card("Files") {
        if (docs.isEmpty()) Text("No files yet.", color = KitMuted, fontSize = 13.sp)
        docs.forEach { d ->
            Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f).clickable { save("$base/customers/$id/documents/${d.optInt("id")}", d.optString("name", "file")) }) {
                    Text(d.optString("name"), fontWeight = FontWeight.SemiBold, color = KitInk, fontSize = 14.sp)
                    Text(listOfNotNull(d.str("type")?.takeIf { it != "general" }, d.str("at"), d.optLong("size").takeIf { it > 0 }?.let { "${(it + 1023) / 1024} KB" }).joinToString(" · "), color = KitMuted, fontSize = 12.sp)
                }
                Text("⤓", color = KitGood, fontWeight = FontWeight.Bold, fontSize = 18.sp, modifier = Modifier.clickable { save("$base/customers/$id/documents/${d.optInt("id")}", d.optString("name", "file")) }.padding(8.dp))
                if (can.optBoolean("delete_customer")) Text("✕", color = KitDanger, fontWeight = FontWeight.Bold, modifier = Modifier.clickable { delDoc = d }.padding(8.dp))
            }
        }
        if (can.optBoolean("edit_customer")) Row(Modifier.padding(top = 8.dp)) { SmallAction(if (busy) "Please wait…" else "＋  Upload a file", KitGood) { if (!busy) pick.launch("*/*") } }
    }

    if (can.optBoolean("receipts") && (receipts.isNotEmpty() || open.isNotEmpty())) Card("Receipts") {
        receipts.forEach { r ->
            Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(r.optString("number"), fontWeight = FontWeight.SemiBold, color = KitInk, fontSize = 14.sp)
                    Text(listOfNotNull(r.str("date"), "₹" + String.format(java.util.Locale.US, "%,.0f", r.optDouble("amount", 0.0)), r.str("emailed")?.let { "e-mailed $it" }).joinToString(" · "), color = KitMuted, fontSize = 12.sp)
                }
                Text("⤓", color = KitGood, fontWeight = FontWeight.Bold, fontSize = 18.sp, modifier = Modifier.clickable { save("$base/receipts/${r.optInt("id")}/download", "${r.optString("number")}.pdf") }.padding(8.dp))
                if (can.optBoolean("edit_customer")) Text("✉", color = KitInk, fontSize = 18.sp, modifier = Modifier.clickable { run("Receipt e-mailed", { api.send("POST", "$base/receipts/${r.optInt("id")}/send-email", JSONObject()) }) }.padding(8.dp))
            }
        }
        if (open.isNotEmpty() && can.optBoolean("create_receipt")) {
            Text("Received payments without a receipt", color = KitMuted, fontSize = 12.sp, modifier = Modifier.padding(top = 8.dp))
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                open.forEach { p ->
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text(listOfNotNull("₹" + String.format(java.util.Locale.US, "%,.0f", p.optDouble("amount", 0.0)), p.str("date"), p.str("method")).joinToString(" · "), color = KitInk, fontSize = 13.sp, modifier = Modifier.weight(1f))
                        SmallAction("Generate", KitGood) { run("Receipt generated", { api.send("POST", "$base/receipts/generate", JSONObject().put("payment_id", p.optInt("id"))) }) }
                    }
                }
            }
        }
    }

    if (askLogin) SwalConfirm(title = "Send login?", text = "They get a link to set their password, valid for 3 days.", confirmText = "Yes, send",
        onCancel = { askLogin = false }, onConfirm = { askLogin = false; run("Login sent", { api.send("POST", "$base/customers/$id/send-login", JSONObject()) }, {}) })
    delDoc?.let { d ->
        SwalConfirm(title = "Delete this file?", text = d.optString("name"), confirmText = "Yes, delete",
            onCancel = { delDoc = null }, onConfirm = { delDoc = null; run("File deleted", { api.delete("$base/customers/$id/documents/${d.optInt("id")}") }) })
    }
}
