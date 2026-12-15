package com.example.gavanhomes.ui.settings

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.gavanhomes.data.ApiClient
import com.example.gavanhomes.data.FormPart
import com.example.gavanhomes.data.str
import com.example.gavanhomes.ui.common.AppToast
import com.example.gavanhomes.ui.common.Branding
import com.example.gavanhomes.ui.common.Downloads
import com.example.gavanhomes.ui.common.HeroBar
import com.example.gavanhomes.ui.common.KitCard
import com.example.gavanhomes.ui.common.KitGood
import com.example.gavanhomes.ui.common.KitInk
import com.example.gavanhomes.ui.common.KitMuted
import com.example.gavanhomes.ui.common.KitPage
import com.example.gavanhomes.ui.common.KitSoft
import com.example.gavanhomes.ui.common.softShadow
import com.example.gavanhomes.ui.projects.form.readPicked
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject

/** Imports: pick what to import, (a project when it needs one), download the sample file, fill it in, upload it. The website's own import runs, so the checks and the "skipped rows" message are the same. */
@Composable
fun ImportsScreen(api: ApiClient, b: Branding, onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var kinds by remember { mutableStateOf<List<JSONObject>?>(null) }
    var projects by remember { mutableStateOf<List<JSONObject>>(emptyList()) }
    var error by remember { mutableStateOf<String?>(null) }
    var reload by remember { mutableIntStateOf(0) }
    var kind by remember { mutableStateOf<JSONObject?>(null) }
    var project by remember { mutableStateOf<JSONObject?>(null) }
    var busy by remember { mutableStateOf(false) }
    var result by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(reload) {
        error = null
        try {
            val d = withContext(Dispatchers.IO) { api.get("/imports") }.optJSONArray("data")
            kinds = d?.let { a -> (0 until a.length()).map { a.getJSONObject(it) } }.orEmpty()
            projects = runCatching { withContext(Dispatchers.IO) { api.list("projects").items } }.getOrDefault(emptyList())
        } catch (e: Exception) { error = e.message ?: "Could not load" }
    }
    val back = { if (kind != null) { kind = null; project = null; result = null } else onBack() }
    BackHandler { back() }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        val f = uri?.let { readPicked(context, it, 4) } ?: return@rememberLauncherForActivityResult
        val k = kind ?: return@rememberLauncherForActivityResult
        busy = true; result = null
        scope.launch {
            try {
                val parts = mutableListOf<FormPart>()
                project?.let { parts.add(FormPart("project", value = it.optString("uuid"))) }
                parts.add(FormPart("file", fileName = f.name, mime = f.mime, bytes = f.bytes))
                val r = withContext(Dispatchers.IO) { api.sendForm("/imports/${k.optString("key")}", parts) }
                result = r.str("message") ?: "Imported."
            } catch (e: Exception) { result = "Not imported: " + (e.message ?: "something went wrong") }
            busy = false
        }
    }

    Column(Modifier.fillMaxSize().background(KitPage)) {
        HeroBar(b, kind?.optString("label")?.let { "Import · $it" } ?: "Imports", { back() })
        val list = kinds
        if (list == null) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                if (error == null) com.example.gavanhomes.ui.common.EstateLoader(b.base)
                else com.example.gavanhomes.ui.common.EstateError(error, modifier = Modifier.padding(24.dp), onRetry = { reload++ })
            }
            return@Column
        }
        val k = kind
        if (k == null) {
            LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(top = 10.dp, bottom = 40.dp)) {
                if (list.isEmpty()) item { Text("You can't import anything with your permissions.", color = KitMuted, modifier = Modifier.padding(24.dp)) }
                items(list, key = { it.optString("key") }) { r ->
                    Column(Modifier.padding(horizontal = 16.dp, vertical = 5.dp).fillMaxWidth().softShadow(4.dp, RoundedCornerShape(18.dp)).clip(RoundedCornerShape(18.dp)).background(KitCard).clickable { kind = r; project = null; result = null }.padding(14.dp)) {
                        Text(r.optString("label"), fontWeight = FontWeight.Bold, color = KitInk)
                        Text(when (r.optString("scope")) { "project" -> "Needs a project"; "site" -> "Company-wide, or for one project"; else -> "Company-wide" }, color = KitMuted, fontSize = 12.sp)
                    }
                }
            }
            return@Column
        }
        val scopeKind = k.optString("scope")
        val ready = scopeKind != "project" || project != null
        Column(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            if (scopeKind != "none") {
                Text(if (scopeKind == "project") "Project *" else "Project (optional)", color = KitMuted, fontSize = 12.sp)
                androidx.compose.foundation.lazy.LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (scopeKind == "site") item { Pick("None", project == null) { project = null } }
                    items(projects, key = { it.optInt("id") }) { p -> Pick(p.optString("name"), project?.optInt("id") == p.optInt("id")) { project = p } }
                }
            }
            Text("1. Download the sample file, fill it in and keep its column names.", color = KitInk, fontSize = 13.sp)
            Action("⤓  Download sample", KitSoft, KitInk, ready && !busy) {
                busy = true
                scope.launch {
                    try {
                        val q = project?.let { "?project=${it.optString("uuid")}" } ?: ""
                        val (served, bytes) = withContext(Dispatchers.IO) { api.download("/imports/${k.optString("key")}/sample$q") }
                        val name = if (served == "export") "${k.optString("key")}-sample.csv" else served
                        val uri = withContext(Dispatchers.IO) { Downloads.save(context, name, "text/csv", bytes) }
                        Downloads.notifyReady(context, "Sample ready", name, "text/csv", uri)
                        AppToast.show("Saved to Downloads/GavanHomes")
                    } catch (e: Exception) { AppToast.show(e.message ?: "Could not download") }
                    busy = false
                }
            }
            Text("2. Choose the filled file (.csv, .xlsx or .xls, up to 4 MB).", color = KitInk, fontSize = 13.sp)
            Action(if (busy) "Importing…" else "⤒  Choose file and import", KitGood, Color.White, ready && !busy) { picker.launch("*/*") }
            result?.let { Text(it, color = if (it.startsWith("Not imported")) com.example.gavanhomes.ui.common.KitDanger else KitGood, fontWeight = FontWeight.SemiBold, fontSize = 14.sp) }
        }
    }
}

@Composable
private fun Pick(label: String, on: Boolean, onClick: () -> Unit) {
    Text(label, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = if (on) Color.White else KitInk, maxLines = 1,
        modifier = Modifier.clip(RoundedCornerShape(20.dp)).background(if (on) KitInk else KitSoft).clickable { onClick() }.padding(horizontal = 14.dp, vertical = 9.dp))
}

@Composable
private fun Action(text: String, fill: Color, ink: Color, enabled: Boolean, onClick: () -> Unit) {
    Text(text, color = ink, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center,
        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(if (enabled) fill else fill.copy(alpha = .4f)).clickable(enabled = enabled) { onClick() }.padding(vertical = 14.dp))
}
