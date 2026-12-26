package com.example.gavanhomes.ui.assets

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.gavanhomes.data.ApiClient
import com.example.gavanhomes.data.str
import com.example.gavanhomes.ui.common.Branding
import com.example.gavanhomes.ui.common.HeroBar
import com.example.gavanhomes.ui.common.KitCard
import com.example.gavanhomes.ui.common.KitGood
import com.example.gavanhomes.ui.common.KitInk
import com.example.gavanhomes.ui.common.KitMuted
import com.example.gavanhomes.ui.common.KitPage
import com.example.gavanhomes.ui.common.Pill
import com.example.gavanhomes.ui.common.softShadow
import com.example.gavanhomes.ui.professionals.objects
import com.example.gavanhomes.ui.projects.form.Input
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject

private val Blue = Color(0xFF2F6FE4)

/** The one assets register: company assets (HR) and project assets together, each tagged — GET /asset-register. Details open from the project's Assets tab or HR. */
@Composable
fun AssetRegisterScreen(api: ApiClient, b: Branding, onBack: () -> Unit) {
    var tag by remember { mutableStateOf("") }          // "", "company" or "project"
    var query by remember { mutableStateOf("") }
    var data by remember { mutableStateOf<JSONObject?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var reload by remember { mutableIntStateOf(0) }

    LaunchedEffect(tag, reload) {
        error = null
        try { data = withContext(Dispatchers.IO) { api.get("/asset-register" + if (tag.isNotEmpty()) "?tag=$tag" else "") } }
        catch (e: Exception) { error = e.message ?: "Could not load" }
    }

    Column(Modifier.fillMaxSize().background(KitPage)) {
        HeroBar(b, "Assets register", onBack)
        val d = data
        if (d == null) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                if (error == null) com.example.gavanhomes.ui.common.EstateLoader(b.base)
                else com.example.gavanhomes.ui.common.EstateError(error, modifier = Modifier.padding(24.dp), onRetry = { reload++ })
            }
            return@Column
        }
        val counts = d.optJSONObject("counts") ?: JSONObject()
        val q = query.trim().lowercase()
        val rows = d.objects("data").filter { r -> q.isEmpty() || listOfNotNull(r.str("name"), r.str("code"), r.str("holder"), r.str("project"), r.str("category")).any { it.lowercase().contains(q) } }

        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 40.dp)) {
            item {
                Column(Modifier.padding(horizontal = 16.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("" to "All ${counts.optInt("all")}", "company" to "Company ${counts.optInt("company")}", "project" to "Project ${counts.optInt("project")}").forEach { (k, label) ->
                            val on = tag == k
                            Text(label, color = if (on) Color.White else KitInk, fontWeight = FontWeight.Bold, fontSize = 13.sp,
                                modifier = Modifier.clip(RoundedCornerShape(50)).background(if (on) KitInk else KitCard).clickable { tag = k }.padding(horizontal = 14.dp, vertical = 8.dp))
                        }
                    }
                    Input("Search name, code, holder or project", query, { query = it })
                    Text("Purchase value ₹" + com.example.gavanhomes.ui.common.indian(counts.optDouble("value", 0.0)), color = KitMuted, fontSize = 12.sp)
                }
            }
            if (rows.isEmpty()) item { Text(if (q.isEmpty()) "No assets yet." else "No assets match.", color = KitMuted, modifier = Modifier.padding(24.dp)) }
            itemsIndexed(rows) { _, r ->
                val company = r.optString("tag") == "Company"
                val tint = if (company) Blue else KitGood
                Column(
                    Modifier.padding(horizontal = 16.dp, vertical = 5.dp).fillMaxWidth().softShadow(5.dp, RoundedCornerShape(20.dp)).clip(RoundedCornerShape(20.dp)).background(KitCard).padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(r.optString("name"), fontWeight = FontWeight.ExtraBold, color = KitInk, modifier = Modifier.weight(1f))
                        Pill(r.optString("tag"), tint.copy(alpha = .14f), tint)
                    }
                    Text(listOfNotNull(r.str("code"), r.str("category"), r.str("project") ?: r.str("location")).joinToString(" · "), color = KitMuted, fontSize = 13.sp)
                    Row {
                        Text(listOfNotNull(r.str("holder")?.let { "Held by $it" }, r.str("status_label")).joinToString(" · "), color = KitInk, fontSize = 13.sp, modifier = Modifier.weight(1f))
                        if (r.optDouble("cost", 0.0) > 0) Text("₹" + com.example.gavanhomes.ui.common.indian(r.optDouble("cost")), color = KitInk, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
    }
}
