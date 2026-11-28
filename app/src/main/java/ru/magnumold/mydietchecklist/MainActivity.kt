package ru.magnumold.mydietchecklist

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.json.JSONArray
import org.json.JSONObject

private data class FoodGroup(val id: Long, val name: String, val collapsed: Boolean = false)
private data class Food(val id: Long, val name: String, val groupId: Long? = null, val status: Int = -1)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { DietApp() }
    }
}

@Composable
@OptIn(ExperimentalMaterial3Api::class)
private fun DietApp() {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("diet_data", 0) }
    var groups by remember { mutableStateOf(loadGroups(prefs)) }
    var foods by remember { mutableStateOf(loadFoods(prefs)) }
    var doctorMode by remember { mutableStateOf(false) }
    var searchOpen by remember { mutableStateOf(false) }
    var query by remember { mutableStateOf("") }
    var dialog by remember { mutableStateOf("") }
    var editingId by remember { mutableStateOf<Long?>(null) }
    var nameInput by remember { mutableStateOf("") }
    var selectedGroup by remember { mutableStateOf<Long?>(null) }
    var menuOpen by remember { mutableStateOf(false) }
    var darkChoice by remember { mutableStateOf(prefs.getString("theme", "system") ?: "system") }
    val systemDark = isSystemInDarkTheme()
    val dark = when (darkChoice) { "dark" -> true; "light" -> false; else -> systemDark }
    val bg = if (dark) Color(0xFF101114) else Color(0xFFF6F6F7)
    val surface = if (dark) Color(0xFF1B1D22) else Color.White
    val textColor = if (dark) Color(0xFFF1F1F2) else Color(0xFF17181A)
    val muted = if (dark) Color(0xFF9B9DA5) else Color(0xFF777980)
    fun save() {
        prefs.edit().putString("groups", JSONArray().apply { groups.forEach { put(JSONObject().put("id",it.id).put("name",it.name).put("collapsed",it.collapsed)) } }.toString())
            .putString("foods", JSONArray().apply { foods.forEach { put(JSONObject().put("id",it.id).put("name",it.name).put("group",it.groupId ?: -1).put("status",it.status)) } }.toString()).apply()
    }
    fun updateGroups(v: List<FoodGroup>) { groups = v; save() }
    fun updateFoods(v: List<Food>) { foods = v; save() }

    MaterialTheme(colorScheme = if (dark) darkColorScheme(background=bg, surface=surface, onSurface=textColor, onBackground=textColor, primary=Color(0xFF9ABCFB)) else lightColorScheme(background=bg, surface=surface, onSurface=textColor, onBackground=textColor, primary=Color(0xFF315FA8))) {
        Surface(Modifier.fillMaxSize(), color=bg) {
            Column(Modifier.fillMaxSize().padding(horizontal=18.dp)) {
                Row(Modifier.fillMaxWidth().padding(top=16.dp,bottom=12.dp), verticalAlignment=Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Мой рацион", fontSize=25.sp, fontWeight=FontWeight.SemiBold, color=textColor)
                        Text(if (doctorMode) "Режим оценки" else "Редактирование списка", fontSize=13.sp, color=muted)
                    }
                    IconButton(onClick={ searchOpen = !searchOpen; query="" }) { Icon(Icons.Default.Search, null, tint=textColor) }
                    Box {
                        IconButton(onClick={ menuOpen=true }) { Icon(Icons.Default.MoreVert, null, tint=textColor) }
                        DropdownMenu(expanded=menuOpen,onDismissRequest={menuOpen=false}) {
                            DropdownMenuItem(text={Text(if(doctorMode) "Вернуться к редактированию" else "Режим врача")},onClick={ menuOpen=false; doctorMode=!doctorMode })
                            DropdownMenuItem(text={Text("Тема: системная")},onClick={darkChoice="system";prefs.edit().putString("theme","system").apply();menuOpen=false})
                            DropdownMenuItem(text={Text("Светлая тема")},onClick={darkChoice="light";prefs.edit().putString("theme","light").apply();menuOpen=false})
                            DropdownMenuItem(text={Text("Тёмная тема")},onClick={darkChoice="dark";prefs.edit().putString("theme","dark").apply();menuOpen=false})
                        }
                    }
                }
                if (searchOpen) {
                    OutlinedTextField(value=query,onValueChange={query=it},modifier=Modifier.fillMaxWidth().padding(bottom=10.dp),placeholder={Text("Поиск продуктов")},singleLine=true)
                }
                if (!doctorMode) {
                    Row(horizontalArrangement=Arrangement.spacedBy(10.dp), modifier=Modifier.fillMaxWidth().padding(bottom=12.dp)) {
                        FilledTonalButton(onClick={dialog="food";nameInput="";selectedGroup=null},modifier=Modifier.weight(1f)) { Icon(Icons.Default.Add,null); Spacer(Modifier.width(6.dp)); Text("Продукт") }
                        OutlinedButton(onClick={dialog="group";nameInput=""},modifier=Modifier.weight(1f)) { Icon(Icons.Default.Add,null); Spacer(Modifier.width(6.dp)); Text("Группа") }
                    }
                }
                val filtered = foods.filter { it.name.contains(query.trim(),true) }
                LazyColumn(verticalArrangement=Arrangement.spacedBy(10.dp),contentPadding=PaddingValues(bottom=24.dp)) {
                    groups.forEach { group ->
                        val groupFoods = filtered.filter { it.groupId == group.id }
                        if (groupFoods.isNotEmpty() || query.isBlank()) {
                            item(key="g${group.id}") {
                                Row(Modifier.fillMaxWidth().clickable { updateGroups(groups.map { if(it.id==group.id) it.copy(collapsed=!it.collapsed) else it }) }.padding(top=8.dp,bottom=2.dp),verticalAlignment=Alignment.CenterVertically) {
                                    Text(group.name,Modifier.weight(1f),fontSize=16.sp,fontWeight=FontWeight.SemiBold,color=textColor)
                                    Text(if(group.collapsed) "Развернуть" else "Свернуть",fontSize=12.sp,color=muted)
                                    if(!doctorMode) {
                                        var expanded by remember { mutableStateOf(false) }
                                        Box {
                                            Text("⋮",Modifier.clickable { expanded=true }.padding(horizontal=12.dp),fontSize=22.sp,color=muted)
                                            DropdownMenu(expanded=expanded,onDismissRequest={expanded=false}) {
                                                DropdownMenuItem(text={Text("Переименовать")},onClick={nameInput=group.name;editingId=group.id;dialog="renameGroup";expanded=false})
                                                DropdownMenuItem(text={Text("Удалить группу")},onClick={updateFoods(foods.map { if(it.groupId==group.id) it.copy(groupId=null) else it });updateGroups(groups.filterNot{it.id==group.id});expanded=false})
                                            }
                                        }
                                    }
                                }
                            }
                            if (!group.collapsed) items(groupFoods,key={it.id}) { food ->
                                FoodRow(food,doctorMode,dark,surface,textColor,muted,
                                    onStatus={s -> updateFoods(foods.map { if(it.id==food.id) it.copy(status=s) else it })},
                                    onEdit={nameInput=food.name;editingId=food.id;selectedGroup=food.groupId;dialog="editFood"},
                                    onDelete={updateFoods(foods.filterNot{it.id==food.id})})
                            }
                        }
                    }
                    val loose = filtered.filter { it.groupId == null }
                    if (loose.isNotEmpty() || (groups.isEmpty() && query.isBlank())) {
                        item { Text("Без группы",fontSize=16.sp,fontWeight=FontWeight.SemiBold,color=textColor,modifier=Modifier.padding(top=10.dp,bottom=2.dp)) }
                        items(loose,key={it.id}) { food ->
                            FoodRow(food,doctorMode,dark,surface,textColor,muted,
                                onStatus={s -> updateFoods(foods.map { if(it.id==food.id) it.copy(status=s) else it })},
                                onEdit={nameInput=food.name;editingId=food.id;selectedGroup=null;dialog="editFood"},
                                onDelete={updateFoods(foods.filterNot{it.id==food.id})})
                        }
                    }
                    if(filtered.isEmpty() && query.isNotBlank()) item { Text("Ничего не найдено",color=muted,modifier=Modifier.padding(20.dp)) }
                }
            }
        }
        if(dialog.isNotEmpty()) {
            AlertDialog(onDismissRequest={dialog=""},
                title={Text(when(dialog){"food"->"Новый продукт";"group"->"Новая группа";"renameGroup"->"Название группы";else->"Изменить продукт"})},
                text={
                    Column(verticalArrangement=Arrangement.spacedBy(10.dp)) {
                        OutlinedTextField(value=nameInput,onValueChange={nameInput=it},label={Text("Название")},singleLine=true)
                        if(dialog=="food" || dialog=="editFood") {
                            var expanded by remember { mutableStateOf(false) }
                            ExposedDropdownMenuBox(expanded=expanded,onExpandedChange={expanded=!expanded}) {
                                OutlinedTextField(value=groups.firstOrNull{it.id==selectedGroup}?.name ?: "Без группы",onValueChange={},readOnly=true,label={Text("Группа")},modifier=Modifier.menuAnchor().fillMaxWidth())
                                ExposedDropdownMenu(expanded=expanded,onDismissRequest={expanded=false}) {
                                    DropdownMenuItem(text={Text("Без группы")},onClick={selectedGroup=null;expanded=false})
                                    groups.forEach { g -> DropdownMenuItem(text={Text(g.name)},onClick={selectedGroup=g.id;expanded=false}) }
                                }
                            }
                        }
                    }
                },
                confirmButton={TextButton(onClick={
                    val value=nameInput.trim()
                    if(value.isNotEmpty()) when(dialog) {
                        "group" -> updateGroups(groups+FoodGroup(System.currentTimeMillis(),value))
                        "renameGroup" -> updateGroups(groups.map{if(it.id==editingId)it.copy(name=value)else it})
                        "food" -> updateFoods(foods+Food(System.currentTimeMillis(),value,selectedGroup))
                        "editFood" -> updateFoods(foods.map{if(it.id==editingId)it.copy(name=value,groupId=selectedGroup)else it})
                    }
                    dialog=""
                }) { Text("Сохранить") }},
                dismissButton={TextButton(onClick={dialog=""}){Text("Отмена")}})
        }
    }
}

@Composable
private fun FoodRow(food: Food, doctor: Boolean, dark: Boolean, surface: Color, text: Color, muted: Color,
                    onStatus:(Int)->Unit,onEdit:()->Unit,onDelete:()->Unit) {
    var menu by remember { mutableStateOf(false) }
    Card(colors=CardDefaults.cardColors(containerColor=surface),shape=RoundedCornerShape(14.dp),modifier=Modifier.fillMaxWidth()) {
        Column(Modifier.padding(horizontal=14.dp,vertical=12.dp)) {
            Row(verticalAlignment=Alignment.CenterVertically) {
                Text(food.name,Modifier.weight(1f),fontSize=16.sp,fontWeight=FontWeight.Medium,color=text)
                if(!doctor) Box {
                    Text("⋮",Modifier.clickable{menu=true}.padding(start=12.dp),fontSize=22.sp,color=muted)
                    DropdownMenu(expanded=menu,onDismissRequest={menu=false}) {
                        DropdownMenuItem(text={Text("Изменить")},onClick={menu=false;onEdit()})
                        DropdownMenuItem(text={Text("Удалить")},onClick={menu=false;onDelete()})
                    }
                }
            }
            Spacer(Modifier.height(9.dp))
            Row(horizontalArrangement=Arrangement.spacedBy(6.dp),modifier=Modifier.fillMaxWidth()) {
                listOf("Можно","Позже","Мало","Нельзя").forEachIndexed { index,label ->
                    val selected=food.status==index
                    val colors=listOf(Color(0xFF287B50),Color(0xFF9A7624),Color(0xFF3977B7),Color(0xFFB34343))
                    val c=colors[index]
                    Surface(
                        modifier=Modifier.weight(1f).heightIn(min=38.dp).clickable(enabled=doctor){onStatus(index)},
                        shape=RoundedCornerShape(9.dp),
                        color=if(selected)c.copy(alpha=if(dark)0.35f else 0.16f) else if(dark)Color(0xFF292B31) else Color(0xFFF0F1F3),
                        border=if(selected) androidx.compose.foundation.BorderStroke(1.dp,c) else null
                    ) {
                        Box(contentAlignment=Alignment.Center,modifier=Modifier.padding(horizontal=2.dp,vertical=7.dp)) {
                            Text(label,fontSize=11.sp,fontWeight=if(selected)FontWeight.Bold else FontWeight.Medium,color=if(selected)c else muted)
                        }
                    }
                }
            }
        }
    }
}

private fun loadGroups(prefs: android.content.SharedPreferences): List<FoodGroup> = runCatching {
    val a=JSONArray(prefs.getString("groups","[]"))
    (0 until a.length()).map { val o=a.getJSONObject(it); FoodGroup(o.getLong("id"),o.getString("name"),o.optBoolean("collapsed")) }
}.getOrDefault(emptyList())

private fun loadFoods(prefs: android.content.SharedPreferences): List<Food> = runCatching {
    val a=JSONArray(prefs.getString("foods","[]"))
    (0 until a.length()).map { val o=a.getJSONObject(it); val g=o.optLong("group",-1); Food(o.getLong("id"),o.getString("name"),if(g<0)null else g,o.optInt("status",-1)) }
}.getOrDefault(emptyList())
