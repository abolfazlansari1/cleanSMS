@file:OptIn(ExperimentalMaterial3Api::class)

package com.cleansms.app.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Block
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.cleansms.app.data.Category
import com.cleansms.app.data.Conversation
import com.cleansms.app.data.Group
import com.cleansms.app.util.Jalali
import com.cleansms.app.util.fa
import com.cleansms.app.util.normalizeText

@Composable
fun AppRoot(vm: MainViewModel, requestDefault: () -> Unit) {
    BackHandler(enabled = vm.stack.size > 1) { vm.pop() }
    when (val s = vm.current) {
        is Screen.Home -> HomeScreen(vm, requestDefault)
        is Screen.Thread -> ThreadScreen(vm, s, requestDefault)
        is Screen.NewMessage -> NewMessageScreen(vm, s)
        is Screen.Settings -> SettingsScreen(vm, requestDefault)
        is Screen.Blocked -> BlockedScreen(vm)
        is Screen.Rules -> RulesScreen(vm)
    }
}

fun categoryIcon(c: Category): ImageVector = when (c) {
    Category.PERSONAL -> Icons.Filled.Person
    Category.BANK -> Icons.Filled.AccountBalance
    Category.OTP -> Icons.Filled.Key
    Category.OTHER -> Icons.Filled.Info
    Category.PROMO -> Icons.Filled.Campaign
    Category.BLOCKED -> Icons.Filled.Block
}

@Composable
fun categoryColor(c: Category): Color = when (c) {
    Category.PERSONAL -> MaterialTheme.colorScheme.primary
    Category.BANK -> Color(0xFF2563EB)
    Category.OTP -> Color(0xFFD97706)
    Category.OTHER -> Color(0xFF64748B)
    Category.PROMO -> Color(0xFFDC2626)
    Category.BLOCKED -> Color(0xFF475569)
}

@Composable
fun ConversationRow(c: Conversation, onClick: () -> Unit) {
    val color = categoryColor(c.lastCategory)
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            Modifier.size(46.dp).clip(CircleShape).background(color.copy(alpha = 0.15f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(categoryIcon(c.lastCategory), null, tint = color)
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                c.title,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                fontWeight = if (c.unread > 0) FontWeight.Bold else FontWeight.Medium,
                style = MaterialTheme.typography.bodyLarge
            )
            Text(
                (if (!c.last.inbound) "شما: " else "") + c.last.body.replace('\n', ' '),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodySmall
            )
        }
        Spacer(Modifier.width(8.dp))
        Column(horizontalAlignment = Alignment.End) {
            Text(
                Jalali.listLabel(c.last.date),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (c.unread > 0) {
                Spacer(Modifier.height(4.dp))
                Box(
                    Modifier.clip(RoundedCornerShape(10.dp)).background(MaterialTheme.colorScheme.primary)
                        .padding(horizontal = 7.dp, vertical = 1.dp)
                ) {
                    Text(fa(c.unread), color = MaterialTheme.colorScheme.onPrimary, style = MaterialTheme.typography.labelSmall)
                }
            }
        }
    }
}

@Composable
fun DefaultBanner(onClick: () -> Unit) {
    Card(
        Modifier.fillMaxWidth().padding(12.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
    ) {
        Column(Modifier.padding(14.dp)) {
            Text(
                "این برنامه هنوز پیامک پیش‌فرض نیست. برای دریافت، ارسال، حذف و خوانده‌شدن پیام‌ها باید پیش‌فرض شود.",
                color = MaterialTheme.colorScheme.onPrimaryContainer,
                style = MaterialTheme.typography.bodyMedium
            )
            Spacer(Modifier.height(8.dp))
            Button(onClick = onClick) { Text("تنظیم به‌عنوان پیش‌فرض") }
        }
    }
}

@Composable
fun HomeScreen(vm: MainViewModel, requestDefault: () -> Unit) {
    val snap by vm.snapshot.collectAsStateWithLifecycle()
    val isDefault by vm.isDefault.collectAsStateWithLifecycle()
    val loading by vm.loading.collectAsStateWithLifecycle()
    var tab by rememberSaveable { mutableIntStateOf(0) }
    var searching by rememberSaveable { mutableStateOf(false) }
    var query by rememberSaveable { mutableStateOf("") }
    var chip by rememberSaveable { mutableStateOf("ALL") }
    var menu by remember { mutableStateOf(false) }

    val groups = listOf(Group.IMPORTANT, Group.OTHER, Group.SPAM)
    val titles = listOf("مهم", "سایر", "تبلیغاتی")
    val group = groups[tab]

    BackHandler(enabled = searching) { searching = false; query = "" }

    val list = remember(snap, group, chip, query) {
        var l = snap.conversations[group].orEmpty()
        if (group == Group.IMPORTANT && chip != "ALL") l = l.filter { it.lastCategory.name == chip }
        val q = normalizeText(query).trim()
        if (q.isNotEmpty()) {
            l = l.filter { c ->
                normalizeText(c.title).contains(q) || normalizeText(c.address).contains(q) ||
                    snap.byKey[c.key].orEmpty().any { m ->
                        snap.category[m.id]?.group == group && normalizeText(m.body).contains(q)
                    }
            }
        }
        l
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    if (searching) {
                        TextField(
                            value = query,
                            onValueChange = { query = it },
                            placeholder = { Text("جستجو") },
                            singleLine = true,
                            colors = TextFieldDefaults.colors(
                                focusedContainerColor = Color.Transparent,
                                unfocusedContainerColor = Color.Transparent,
                                focusedIndicatorColor = Color.Transparent,
                                unfocusedIndicatorColor = Color.Transparent
                            ),
                            modifier = Modifier.fillMaxWidth()
                        )
                    } else Text("Clean SMS", fontWeight = FontWeight.Bold)
                },
                actions = {
                    if (searching) {
                        IconButton(onClick = { searching = false; query = "" }) { Icon(Icons.Filled.Close, "بستن") }
                    } else {
                        IconButton(onClick = { searching = true }) { Icon(Icons.Filled.Search, "جستجو") }
                        Box {
                            IconButton(onClick = { menu = true }) { Icon(Icons.Filled.MoreVert, "بیشتر") }
                            DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                                DropdownMenuItem(text = { Text("علامت‌گذاری همه به‌عنوان خوانده‌شده") }, onClick = {
                                    menu = false; vm.markAllRead(group)
                                })
                                DropdownMenuItem(text = { Text("مسدودشده‌ها") }, onClick = {
                                    menu = false; vm.push(Screen.Blocked)
                                })
                                DropdownMenuItem(text = { Text("تنظیمات") }, onClick = {
                                    menu = false; vm.push(Screen.Settings)
                                })
                            }
                        }
                    }
                }
            )
        },
        floatingActionButton = {
            FloatingActionButton(onClick = { vm.push(Screen.NewMessage()) }) { Icon(Icons.Filled.Add, "پیام جدید") }
        }
    ) { pad ->
        Column(Modifier.padding(pad).fillMaxSize()) {
            TabRow(selectedTabIndex = tab) {
                groups.forEachIndexed { i, g ->
                    val unread = snap.conversations[g].orEmpty().sumOf { it.unread }
                    Tab(selected = tab == i, onClick = { tab = i }, text = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(titles[i])
                            if (unread > 0) {
                                Spacer(Modifier.width(6.dp))
                                Badge { Text(fa(if (unread > 99) 99 else unread)) }
                            }
                        }
                    })
                }
            }
            if (group == Group.IMPORTANT) {
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf("ALL" to "همه", "PERSONAL" to "افراد", "BANK" to "بانک", "OTP" to "کدها").forEach { (k, label) ->
                        FilterChip(selected = chip == k, onClick = { chip = k }, label = { Text(label) })
                    }
                }
            }
            LazyColumn(Modifier.fillMaxSize()) {
                if (!isDefault) item { DefaultBanner(requestDefault) }
                if (list.isEmpty()) {
                    item {
                        Box(Modifier.fillMaxWidth().padding(48.dp), contentAlignment = Alignment.Center) {
                            Text(
                                if (loading) "در حال بارگذاری…" else "پیامی در این بخش نیست",
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
                items(list, key = { it.key + "|" + it.group.name }) { c ->
                    ConversationRow(c) { vm.push(Screen.Thread(c.key, c.group)) }
                }
                item { Spacer(Modifier.height(88.dp)) }
            }
        }
    }
}

@Composable
fun BlockedScreen(vm: MainViewModel) {
    val snap by vm.snapshot.collectAsStateWithLifecycle()
    val list = snap.conversations[Group.BLOCKED].orEmpty()
    Scaffold(topBar = { BackTopBar("مسدودشده‌ها") { vm.pop() } }) { pad ->
        LazyColumn(Modifier.padding(pad).fillMaxSize()) {
            if (list.isEmpty()) item {
                Box(Modifier.fillMaxWidth().padding(48.dp), contentAlignment = Alignment.Center) {
                    Text("فرستنده مسدودی وجود ندارد", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            items(list, key = { it.key }) { c ->
                ConversationRow(c) { vm.push(Screen.Thread(c.key, Group.BLOCKED)) }
            }
        }
    }
}
