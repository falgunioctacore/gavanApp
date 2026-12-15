package com.example.gavanhomes.ui.projects.form

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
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
import com.example.gavanhomes.ui.common.AppToast
import com.example.gavanhomes.ui.common.KitCard
import com.example.gavanhomes.ui.common.KitInk
import com.example.gavanhomes.ui.common.KitMuted
import com.example.gavanhomes.ui.common.KitSoft
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject

/** Add a run of numbered units at once (the website's "Bulk add"): numbers already in the list are skipped. Done on the form, saved with the project. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BulkAddSheet(type: String, units: MutableList<UnitState>, cols: List<InvColumn>, onDismiss: () -> Unit) {
    val sheet = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val idKey = cols.firstOrNull()?.key ?: "unit_no"
    var from by remember { mutableStateOf("") }
    var to by remember { mutableStateOf("") }
    var prefix by remember { mutableStateOf("") }
    val shared = remember { mutableStateOf(mapOf<String, String>()) }
    // the plain number columns worth sharing across the run (size, rate …)
    val shareCols = cols.filter { it.type == "number" && !it.isFile }.take(4)
    var error by remember { mutableStateOf<String?>(null) }

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheet, containerColor = KitCard) {
        Column(Modifier.navigationBarsPadding().padding(horizontal = 20.dp).padding(bottom = 12.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("Bulk add · $type", fontWeight = FontWeight.ExtraBold, fontSize = 18.sp, color = KitInk)
            Text("Adds one unit for every number from–to (up to 500). Numbers already in the list are skipped.", fontSize = 12.sp, color = KitMuted)
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Column(Modifier.weight(1f)) { Input("From *", from, { from = it.filter(Char::isDigit) }, keyboard = KeyboardType.Number) }
                Column(Modifier.weight(1f)) { Input("To *", to, { to = it.filter(Char::isDigit) }, keyboard = KeyboardType.Number) }
            }
            Input("Prefix (optional)", prefix, { prefix = it.take(10) })
            if (shareCols.isNotEmpty()) {
                Text("Same for every unit (optional)", fontSize = 12.sp, color = KitMuted)
                shareCols.forEach { c -> Input(c.label, shared.value[c.key].orEmpty(), { v -> shared.value = shared.value + (c.key to v) }, keyboard = KeyboardType.Decimal) }
            }
            if (error != null) Text(error!!, color = Color(0xFFDC2626), fontSize = 12.sp)
            Text(
                "Add units", color = Color.White, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(Color(0xFF0F172A)).clickable {
                    val a = from.toIntOrNull(); val b = to.toIntOrNull()
                    when {
                        a == null || b == null -> error = "Enter the first and last number."
                        b < a -> error = "“To” must not be smaller than “From”."
                        b - a > 499 -> error = "Add at most 500 units at a time."
                        else -> {
                            val have = units.mapNotNull { it.key }.toHashSet()
                            var made = 0
                            for (n in a..b) {
                                val no = prefix + n
                                if (unitKeyOf(mapOf(idKey to no)) in have) continue
                                units.add(UnitState().also { u -> u.values["status"] = "available"; u.values[idKey] = no; shared.value.forEach { (k, v) -> if (v.isNotBlank()) u.values[k] = v } })
                                made++
                            }
                            AppToast.show("$made unit${if (made == 1) "" else "s"} added" + if (made < b - a + 1) " (existing numbers skipped)" else "")
                            onDismiss()
                        }
                    }
                }.padding(vertical = 14.dp),
            )
        }
    }
}

/** Copy every unit of another project into this one (the website's "Copy units from…"). The server does it at once; the new units appear in the list. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CopyUnitsSheet(api: ApiClient, uuid: String, onCopied: (List<JSONObject>) -> Unit, onDismiss: () -> Unit) {
    val sheet = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()
    var projects by remember { mutableStateOf<List<JSONObject>?>(null) }
    var busy by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { projects = runCatching { withContext(Dispatchers.IO) { api.list("projects").items } }.getOrDefault(emptyList()).filter { it.optString("uuid") != uuid } }

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheet, containerColor = KitCard) {
        Column(Modifier.navigationBarsPadding().padding(horizontal = 20.dp).padding(bottom = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Copy units from…", fontWeight = FontWeight.ExtraBold, fontSize = 18.sp, color = KitInk)
            Text("Numbers, sizes and rates are copied; every copy is available. Numbers this project already has are skipped. The units are saved straight away.", fontSize = 12.sp, color = KitMuted)
            val list = projects
            when {
                list == null -> Text("Loading…", color = KitMuted)
                list.isEmpty() -> Text("No other project to copy from.", color = KitMuted)
                else -> Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    list.forEach { p ->
                        Text(
                            p.optString("name"), fontWeight = FontWeight.SemiBold, color = KitInk,
                            modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(KitSoft).clickable(enabled = !busy) {
                                busy = true
                                scope.launch {
                                    try {
                                        val r = withContext(Dispatchers.IO) { api.send("POST", "/projects/$uuid/units/copy", JSONObject().put("from_uuid", p.optString("uuid"))) }
                                        val a = r.optJSONObject("data")?.optJSONArray("units")
                                        onCopied(if (a == null) emptyList() else (0 until a.length()).map { a.getJSONObject(it) })
                                        AppToast.show(r.optString("message", "Copied"))
                                        onDismiss()
                                    } catch (e: Exception) { AppToast.show(e.message ?: "Could not copy"); busy = false }
                                }
                            }.padding(14.dp),
                        )
                    }
                }
            }
        }
    }
}

/** Hold a saved, available unit for a lead (48 h by default), extend the hold, or release it. */
@Composable
fun HoldRow(api: ApiClient, uuid: String, u: UnitState) {
    val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }
    val id = u.savedId ?: return
    val status = u.values["status"]
    if (status != "available" && status != "on_hold") return
    fun call(action: String, hours: Int? = null) {
        busy = true
        scope.launch {
            try {
                val body = JSONObject().put("action", action).also { if (hours != null) it.put("hours", hours) }
                val r = withContext(Dispatchers.IO) { api.send("POST", "/projects/$uuid/units/$id/hold", body) }
                u.values["status"] = if (action == "release") "available" else "on_hold"
                AppToast.show(r.optString("message", "Done"))
            } catch (e: Exception) { AppToast.show(e.message ?: "Could not change the hold") }
            busy = false
        }
    }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
        if (status == "available") {
            Text("Hold 48 h", fontWeight = FontWeight.Bold, color = KitInk, textAlign = TextAlign.Center,
                modifier = Modifier.weight(1f).clip(RoundedCornerShape(14.dp)).background(KitSoft).clickable(enabled = !busy) { call("hold", 48) }.padding(vertical = 14.dp))
        } else {
            Text("Extend 48 h", fontWeight = FontWeight.Bold, color = KitInk, textAlign = TextAlign.Center,
                modifier = Modifier.weight(1f).clip(RoundedCornerShape(14.dp)).background(KitSoft).clickable(enabled = !busy) { call("extend", 48) }.padding(vertical = 14.dp))
            Text("Release hold", fontWeight = FontWeight.Bold, color = KitInk, textAlign = TextAlign.Center,
                modifier = Modifier.weight(1f).clip(RoundedCornerShape(14.dp)).background(KitSoft).clickable(enabled = !busy) { call("release") }.padding(vertical = 14.dp))
        }
    }
}
