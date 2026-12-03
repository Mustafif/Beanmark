package com.beanmark.app

import android.os.Bundle
import android.content.Intent
import android.net.Uri
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import org.jsoup.Jsoup
import java.util.UUID

data class Entry(val id: String = UUID.randomUUID().toString(), val name: String = "", val url: String = "", val roaster: String = "", val price: String = "", val weight: String = "", val notes: String = "", val image: String = "", val kind: String = "Wishlist") {
    fun json() = JSONObject().put("id",id).put("name",name).put("url",url).put("roaster",roaster).put("price",price).put("weight",weight).put("notes",notes).put("image",image).put("kind",kind)
    companion object { fun from(j: JSONObject) = Entry(j.optString("id",UUID.randomUUID().toString()),j.optString("name"),j.optString("url"),j.optString("roaster"),j.optString("price"),j.optString("weight"),j.optString("notes"),j.optString("image"),j.optString("kind","Wishlist")) }
}
fun decode(s: String): List<Entry> { val a = JSONArray(s); return (0 until a.length()).map { Entry.from(a.getJSONObject(it)) }.distinctBy { it.id }.filter { it.kind in listOf("Wishlist","Roasters","Purchased") } }
fun encode(entries: List<Entry>) = JSONArray().apply { entries.forEach { put(it.json()) } }.toString()
fun validUrl(s: String): Boolean = runCatching { val u = java.net.URI(s); u.scheme in listOf("https","http") && !u.host.isNullOrBlank() }.getOrDefault(false)
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) { super.onCreate(savedInstanceState); val shared = if(intent.action == Intent.ACTION_SEND) Regex("https?://[^\\s<>]+").find(intent.getStringExtra(Intent.EXTRA_TEXT).orEmpty())?.value else null; setContent { Beanmark(shared) } }
}
@OptIn(ExperimentalMaterial3Api::class)
@Composable fun Beanmark(shared: String?) {
    val ctx = LocalContext.current
    val prefs = remember { ctx.getSharedPreferences("beanmark",0) }
    var entries by remember { mutableStateOf(runCatching { decode(prefs.getString("entries","[]") ?: "[]") }.getOrDefault(emptyList())) }
    fun save(v: List<Entry>) { entries = v; prefs.edit().putString("entries",encode(v)).apply() }
    var tab by remember { mutableStateOf("Wishlist") }
    var query by remember { mutableStateOf("") }
    var sort by remember { mutableStateOf(false) }
    var editor by remember { mutableStateOf(shared?.let { Entry(url=it) }) }
    var deleting by remember { mutableStateOf<Entry?>(null) }
    var message by remember { mutableStateOf("") }
    var settings by remember { mutableStateOf(false) }
    var dark by remember { mutableStateOf(prefs.getString("theme","System") ?: "System") }
    val export = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri -> if(uri != null) message = runCatching { ctx.contentResolver.openOutputStream(uri)?.use { it.write(encode(entries).toByteArray()) } ?: error("Cannot open file"); "Backup saved" }.getOrElse { "Backup failed" } }
    val restore = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri -> if(uri != null) message = runCatching { val incoming = ctx.contentResolver.openInputStream(uri)?.bufferedReader()?.use { decode(it.readText()) } ?: error("Cannot read file"); save((entries + incoming).distinctBy { it.id }); "Backup merged" }.getOrElse { "Invalid backup" } }
    val isDark = dark == "Dark" || (dark == "System" && isSystemInDarkTheme())
    MaterialTheme(colorScheme = if(isDark) darkColorScheme(primary=Color(0xFFE4B98C),background=Color(0xFF201914),surface=Color(0xFF2C221B)) else lightColorScheme(primary=Color(0xFF805337),background=Color(0xFFFFF8F0),surface=Color(0xFFFFF8F0))) {
        Scaffold(topBar={ TopAppBar(title={ Text("Beanmark") },actions={ TextButton(onClick={settings=true}) { Text("Settings") } }) }, bottomBar={ NavigationBar { listOf("Wishlist","Roasters","Purchased").forEach { t -> NavigationBarItem(selected=tab==t,onClick={tab=t;query=""},icon={Text(when(t){"Wishlist"->"♡";"Roasters"->"◎";else->"✓"})},label={Text(t)}) } } }, floatingActionButton={ FloatingActionButton(onClick={editor=Entry(kind=tab)}) { Text("+",style=MaterialTheme.typography.headlineMedium) } }) { pad ->
            Column(Modifier.padding(pad).padding(horizontal=16.dp).fillMaxSize()) {
                Text(tab,style=MaterialTheme.typography.headlineLarge)
                Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(8.dp)) { OutlinedTextField(query,{query=it},label={Text("Search")},singleLine=true,modifier=Modifier.weight(1f)); TextButton(onClick={sort=!sort}) { Text(if(sort) "A–Z" else "Recent") } }
                val filtered = entries.filter { it.kind==tab && listOf(it.name,it.roaster,it.notes,it.url).any { s->s.contains(query,true) } }.let { if(sort) it.sortedBy { e->e.name.lowercase() } else it.reversed() }
                Text("${filtered.size} saved",modifier=Modifier.padding(vertical=12.dp),color=MaterialTheme.colorScheme.onSurfaceVariant)
                LazyColumn(verticalArrangement=Arrangement.spacedBy(10.dp),contentPadding=PaddingValues(bottom=90.dp)) {
                    if(filtered.isEmpty()) item { Text("Nothing here yet. Tap + to save your first ${if(tab=="Roasters") "roaster" else "coffee"}.") }
                    items(filtered,key={it.id}) { e -> ElevatedCard(Modifier.fillMaxWidth()) { Column(Modifier.padding(14.dp)) {
                        Row(horizontalArrangement=Arrangement.spacedBy(12.dp)) { if(validUrl(e.image)) AsyncImage(model=e.image,contentDescription=null,modifier=Modifier.size(76.dp)); Column(Modifier.weight(1f)) { Text(e.name,style=MaterialTheme.typography.titleLarge); if(e.roaster.isNotBlank()) Text(e.roaster); if(e.price.isNotBlank() || e.weight.isNotBlank()) Text(listOf(e.price,e.weight).filter{it.isNotBlank()}.joinToString(" · ")); if(e.notes.isNotBlank()) Text(e.notes,style=MaterialTheme.typography.bodySmall) } }
                        Row { if(validUrl(e.url)) TextButton(onClick={runCatching{ctx.startActivity(Intent(Intent.ACTION_VIEW,Uri.parse(e.url)))}.onFailure{message="Cannot open link"}}){Text("Website")}; TextButton(onClick={editor=e}){Text("Edit")}; TextButton(onClick={deleting=e}){Text("Delete")}; if(e.kind=="Wishlist") TextButton(onClick={save(entries.map{if(it.id==e.id) it.copy(kind="Purchased") else it})}){Text("Bought")} }
                    } } }
                }
            }
        }
        editor?.let { e -> EditEntry(e,onDismiss={editor=null},onSave={v->save(entries.filterNot{it.id==v.id}+v);tab=v.kind;editor=null}) }
        deleting?.let { e -> AlertDialog(onDismissRequest={deleting=null},title={Text("Delete ${e.name}?")},confirmButton={TextButton(onClick={save(entries.filterNot{it.id==e.id});deleting=null}){Text("Delete")}},dismissButton={TextButton(onClick={deleting=null}){Text("Cancel")}}) }
        if(settings) AlertDialog(onDismissRequest={settings=false},title={Text("Settings")},text={Column { Text("Appearance"); Row { listOf("System","Light","Dark").forEach{ t->TextButton(onClick={dark=t;prefs.edit().putString("theme",t).apply()}){Text(if(dark==t) "$t ✓" else t)} } }; TextButton(onClick={export.launch("beanmark-backup.json")}){Text("Export backup")}; TextButton(onClick={restore.launch(arrayOf("application/json","text/plain","application/octet-stream"))}){Text("Import backup (merge)")} }},confirmButton={TextButton(onClick={settings=false}){Text("Done")}})
        if(message.isNotBlank()) AlertDialog(onDismissRequest={message=""},text={Text(message)},confirmButton={TextButton(onClick={message=""}){Text("OK")}})
    }
}
@Composable fun EditEntry(initial: Entry,onDismiss:()->Unit,onSave:(Entry)->Unit) {
    var e by remember(initial) { mutableStateOf(initial) }; var busy by remember { mutableStateOf(false) }; var info by remember { mutableStateOf("") }; val scope=rememberCoroutineScope()
    AlertDialog(onDismissRequest=onDismiss,title={Text(if(initial.name.isBlank()) "Add entry" else "Edit entry")},text={Column(Modifier.verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(8.dp)) {
        Row { listOf("Wishlist","Roasters","Purchased").forEach { t-> TextButton(onClick={e=e.copy(kind=t)}){Text(if(e.kind==t) "$t ✓" else t)} } }
        OutlinedTextField(e.url,{e=e.copy(url=it)},label={Text("Website URL")},singleLine=true)
        TextButton(enabled=!busy && validUrl(e.url),onClick={busy=true;val url=e.url;scope.launch { val result=withContext(Dispatchers.IO){runCatching{val d=Jsoup.connect(url).timeout(12000).maxBodySize(2000000).userAgent("Beanmark/0.1").get(); val meta: (String)->String = { key -> d.selectFirst("meta[property='$key']")?.attr("content").orEmpty() }; val title=meta("og:title").ifBlank{d.title()}; val price=meta("product:price:amount"); val currency=meta("product:price:currency"); listOf(title,meta("og:site_name"),listOf(currency,price).filter{it.isNotBlank()}.joinToString(" "),meta("og:image"),meta("og:description")) }}; result.onSuccess{v-> if(e.url==url) e=e.copy(name=e.name.ifBlank{v[0]},roaster=e.roaster.ifBlank{v[1]},price=e.price.ifBlank{v[2]},image=e.image.ifBlank{v[3]},notes=e.notes.ifBlank{v[4]});info="Imported available metadata. Review before saving." }.onFailure{info="Import unavailable. Enter details manually."};busy=false }}){Text(if(busy) "Importing…" else "Import website details")}
        if(info.isNotBlank()) Text(info)
        OutlinedTextField(e.name,{e=e.copy(name=it)},label={Text("Name (required)")})
        if(e.kind!="Roasters") { OutlinedTextField(e.roaster,{e=e.copy(roaster=it)},label={Text("Roaster")}); OutlinedTextField(e.price,{e=e.copy(price=it)},label={Text("Price / currency")}); OutlinedTextField(e.weight,{e=e.copy(weight=it)},label={Text("Bag weight")}) }
        OutlinedTextField(e.image,{e=e.copy(image=it)},label={Text("Image URL")}); OutlinedTextField(e.notes,{e=e.copy(notes=it)},label={Text("Notes / origin / tasting profile")})
    }},confirmButton={TextButton(enabled=e.name.isNotBlank() && (e.url.isBlank() || validUrl(e.url)) && !busy,onClick={onSave(e.copy(name=e.name.trim()))}){Text("Save")}},dismissButton={TextButton(onClick=onDismiss){Text("Cancel")}})
}
