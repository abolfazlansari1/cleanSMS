@file:OptIn(ExperimentalMaterial3Api::class)

package com.cleansms.app.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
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
import kotlinx.coroutines.launch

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

private fun categoryLabel(c: Category): String? = when (c) {
    Category.BANK -> "بانک"
    Category.OTP -> "کد"
    Category.OTHER -> "خدماتی"
    Category.PROMO -> "تبلیغ"
    else -> null
}

@Composable
fun ConversationRow(c: Conversation, onClick: () -> Unit) {
    val color = categoryColor(c.lastCategory)
    val first = c.title.firstOrNull { it.isLetter() }
    val unread = c.unread > 0
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            Modifier.size(48.dp).clip(CircleShape).background(color.copy(alpha = 0.14f)),
            contentAlignment = Alignment.Center
        ) {
            if (first != null && c.lastCategory == Category.PERSONAL) {
                Text(first.uppercaseChar().toString(), color = color, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
            } else {
                Icon(categoryIcon(c.lastCategory), null, tint = color, modifier = Modifier.size(24.dp))
            }
        }
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    c.title,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    fontWeight = if (unread) FontWeight.Bold else FontWeight.Medium,
                    style = MaterialTheme.typography.bodyLarge,
                    modifier = Modifier.weight(1f, fill = false)
                )
                val label = categoryLabel(c.lastCategory)
                if (label != null) {
                    Spacer(Modifier.width(8.dp))
                    Text(
                        label,
                        color = color,
                        style = MaterialTheme.typography.labelSmall,
                        modifier = Modifier.clip(RoundedCornerShape(6.dp)).background(color.copy(alpha = 0.12f))
                            .padding(horizontal = 6.dp, vertical = 1.dp)
                    )
                }
            }
            Spacer(Modifier.height(2.dp))
            Text(
                (if (!c.last.inbound) "شما: " else "") + c.last.body.replace('\n', ' '),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                color = if (unread) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodySmall
            )
        }
        Spacer(Modifier.width(10.dp))
        Column(horizontalAlignment = Alignment.End) {
            Text(
                Jalali.listLabel(c.last.date),
                style = MaterialTheme.typography.labelSmall,
                color = if (unread) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (unread) {
                Spacer(Modifier.height(6.dp))
                Box(
                    Modifier.clip(CircleShape).background(MaterialTheme.colorScheme.primary)
                        .defaultMinSize(minWidth = 20.dp, minHeight = 20.dp).padding(horizontal = 6.dp),
                    contentAlignment = Alignment.Center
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
private fun PillChip(label: String, selected: Boolean, onClick: () -> Unit) {
    Text(
        label,
        style = MaterialTheme.typography.labelLarge,
        color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier
            .clip(CircleShape)
            .background(if (selected) MaterialTheme.colorScheme.primaryContainer else Color.Transparent)
            .border(1.dp, if (selected) Color.Transparent else MaterialTheme.colorScheme.outlineVariant, CircleShape)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 6.dp)
    )
}

@Composable
fun HomeScreen(vm: MainViewModel, requestDefault: () -> Unit) {
    val snap by vm.snapshot.collectAsStateWithLifecycle()
    val isDefault by vm.isDefault.collectAsStateWithLifecycle()
    val loading by vm.loading.collectAsStateWithLifecycle()
    var query by rememberSaveable { mutableStateOf("") }
    var chip by rememberSaveable { mutableStateOf("ALL") }
    var menu by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    val groups = listOf(Group.IMPORTANT, Group.OTHER, Group.SPAM)
    val titles = listOf("مهم", "سایر", "تبلیغاتی")
    val pager = rememberPagerState(initialPage = 0, pageCount = { 3 })
    val totalUnread = snap.conversations[Group.IMPORTANT].orEmpty().sumOf { it.unread }

    Scaffold(
        floatingActionButton = {
            FloatingActionButton(onClick = { vm.push(Screen.NewMessage()) }) { Icon(Icons.Filled.Add, "پیام جدید") }
        }
    ) { pad ->
        Column(Modifier.padding(pad).statusBarsPadding().fillMaxSize()) {
            Row(
                Modifier.fillMaxWidth().padding(start = 20.dp, end = 8.dp, top = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(Modifier.weight(1f)) {
                    Text("پیام‌ها", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                    Text(
                        if (totalUnread > 0) fa(totalUnread) + " پیام مهم خوانده‌نشده" else "پیام مهم خوانده‌نشده‌ای نیست",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Box {
                    IconButton(onClick = { menu = true }) { Icon(Icons.Filled.MoreVert, "بیشتر") }
                    DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                        DropdownMenuItem(text = { Text("علامت‌گذاری این بخش به‌عنوان خوانده‌شده") }, onClick = {
                            menu = false; vm.markAllRead(groups[pager.currentPage])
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
            TextField(
                value = query,
                onValueChange = { query = it },
                placeholder = { Text("جستجو در پیام‌ها و مخاطبین") },
                leadingIcon = { Icon(Icons.Filled.Search, null) },
                trailingIcon = {
                    if (query.isNotEmpty()) IconButton(onClick = { query = "" }) { Icon(Icons.Filled.Close, "پاک کردن") }
                },
                singleLine = true,
                shape = RoundedCornerShape(28.dp),
                colors = TextFieldDefaults.colors(
                    focusedContainerColor = MaterialTheme.colorScheme.surfaceVariant,
                    unfocusedContainerColor = MaterialTheme.colorScheme.surfaceVariant,
                    focusedIndicatorColor = Color.Transparent,
                    unfocusedIndicatorColor = Color.Transparent
                ),
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp)
            )
            // segmented tabs
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 16.dp)
                    .clip(RoundedCornerShape(24.dp)).background(MaterialTheme.colorScheme.surfaceVariant).padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                groups.forEachIndexed { i, g ->
                    val selected = pager.currentPage == i
                    val unread = snap.conversations[g].orEmpty().sumOf { it.unread }
                    Row(
                        Modifier.weight(1f).clip(RoundedCornerShape(20.dp))
                            .background(if (selected) MaterialTheme.colorScheme.primary else Color.Transparent)
                            .clickable { scope.launch { pager.animateScrollToPage(i) } }
                            .padding(vertical = 9.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            titles[i],
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                            style = MaterialTheme.typography.labelLarge
                        )
                        if (unread > 0) {
                            Spacer(Modifier.width(6.dp))
                            Text(
                                fa(if (unread > 99) 99 else unread),
                                style = MaterialTheme.typography.labelSmall,
                                color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.clip(CircleShape)
                                    .background(if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.primary)
                                    .padding(horizontal = 6.dp, vertical = 1.dp)
                            )
                        }
                    }
                }
            }
            Spacer(Modifier.height(4.dp))
            HorizontalPager(state = pager, modifier = Modifier.weight(1f).fillMaxWidth()) { page ->
                val group = groups[page]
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
                LazyColumn(Modifier.fillMaxSize()) {
                    if (!isDefault) item { DefaultBanner(requestDefault) }
                    if (group == Group.IMPORTANT) {
                        item {
                            Row(
                                Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                listOf("ALL" to "همه", "PERSONAL" to "افراد", "BANK" to "بانک", "OTP" to "کدها").forEach { (k, label) ->
                                    PillChip(label, chip == k) { chip = k }
                                }
                            }
                        }
                    }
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
                    item { Spacer(Modifier.height(96.dp)) }
                }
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
