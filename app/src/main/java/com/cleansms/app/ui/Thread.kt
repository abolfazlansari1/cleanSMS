@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)

package com.cleansms.app.ui

import android.content.Intent
import android.net.Uri
import android.provider.ContactsContract
import android.widget.Toast
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.cleansms.app.data.Group
import com.cleansms.app.data.Sms
import com.cleansms.app.data.SmsType
import com.cleansms.app.filter.Classifier
import com.cleansms.app.util.Jalali
import com.cleansms.app.util.Phone
import com.cleansms.app.util.normalizeText
import java.util.Calendar

@Composable
fun BackTopBar(title: String, subtitle: String? = null, actions: @Composable RowScope.() -> Unit = {}, onBack: () -> Unit) {
    TopAppBar(
        title = {
            Column {
                Text(title, maxLines = 1)
                if (subtitle != null) Text(
                    subtitle, style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1
                )
            }
        },
        navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "بازگشت") } },
        actions = actions
    )
}

private fun dayOf(t: Long): Int {
    val c = Calendar.getInstance().apply { timeInMillis = t }
    return c.get(Calendar.YEAR) * 1000 + c.get(Calendar.DAY_OF_YEAR)
}

@Composable
fun ThreadScreen(vm: MainViewModel, screen: Screen.Thread, requestDefault: () -> Unit) {
    val ctx = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val snap by vm.snapshot.collectAsStateWithLifecycle()
    val rules by vm.rules.collectAsStateWithLifecycle()
    val sims by vm.sims.collectAsStateWithLifecycle()
    val settings by vm.settings.collectAsStateWithLifecycle()
    val isDefault by vm.isDefault.collectAsStateWithLifecycle()

    var showAll by rememberSaveable { mutableStateOf(screen.group == null) }
    var menu by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }
    var msgMenu by remember { mutableStateOf<Long?>(null) }
    var text by rememberSaveable { mutableStateOf("") }
    var simMenu by remember { mutableStateOf(false) }

    val all = snap.byKey[screen.key].orEmpty()
    val msgs = remember(snap, showAll) {
        if (showAll || screen.group == null) all else all.filter { snap.category[it.id]?.group == screen.group }
    }
    val address = all.lastOrNull()?.address ?: screen.key
    val contactName = snap.names[screen.key]
    val title = contactName ?: Phone.display(address)
    val canReply = Phone.canReply(address)
    val rule = rules[screen.key]

    val unreadIds = msgs.filter { it.inbound && !it.read }.map { it.id }
    LaunchedEffect(unreadIds) { if (unreadIds.isNotEmpty()) vm.markRead(unreadIds) }

    val desc = remember(msgs) { msgs.asReversed() }

    Scaffold(
        modifier = Modifier.imePadding(),
        contentWindowInsets = WindowInsets(0),
        topBar = {
            BackTopBar(
                title = title,
                subtitle = if (contactName != null) Phone.display(address) else null,
                actions = {
                    if (canReply) {
                        IconButton(onClick = {
                            ctx.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:" + address)))
                        }) { Icon(Icons.Filled.Call, "تماس") }
                    }
                    Box {
                        IconButton(onClick = { menu = true }) { Icon(Icons.Filled.MoreVert, "بیشتر") }
                        DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                            if (screen.group != null) DropdownMenuItem(
                                text = { Text(if (showAll) "فقط همین بخش" else "نمایش همه پیام‌ها") },
                                onClick = { menu = false; showAll = !showAll }
                            )
                            if (rule != Group.BLOCKED) {
                                DropdownMenuItem(text = { Text("انتقال به مهم") }, onClick = {
                                    menu = false; vm.setRule(screen.key, Group.IMPORTANT); vm.pop()
                                })
                                DropdownMenuItem(text = { Text("انتقال به سایر") }, onClick = {
                                    menu = false; vm.setRule(screen.key, Group.OTHER); vm.pop()
                                })
                                DropdownMenuItem(text = { Text("انتقال به تبلیغاتی") }, onClick = {
                                    menu = false; vm.setRule(screen.key, Group.SPAM); vm.pop()
                                })
                                DropdownMenuItem(text = { Text("مسدود کردن فرستنده") }, onClick = {
                                    menu = false; vm.setRule(screen.key, Group.BLOCKED); vm.pop()
                                })
                            } else {
                                DropdownMenuItem(text = { Text("رفع مسدودی") }, onClick = {
                                    menu = false; vm.setRule(screen.key, null); vm.pop()
                                })
                            }
                            if (rule != null && rule != Group.BLOCKED) {
                                DropdownMenuItem(text = { Text("بازگشت به تشخیص خودکار") }, onClick = {
                                    menu = false; vm.setRule(screen.key, null)
                                })
                            }
                            if (contactName == null && canReply) {
                                DropdownMenuItem(text = { Text("ذخیره در مخاطبین") }, onClick = {
                                    menu = false
                                    val i = Intent(ContactsContract.Intents.Insert.ACTION).apply {
                                        type = ContactsContract.RawContacts.CONTENT_TYPE
                                        putExtra(ContactsContract.Intents.Insert.PHONE, address)
                                    }
                                    runCatching { ctx.startActivity(i) }
                                })
                            }
                            DropdownMenuItem(text = { Text("حذف پیام‌ها") }, onClick = {
                                menu = false; confirmDelete = true
                            })
                        }
                    }
                }
            ) { vm.pop() }
        },
        bottomBar = {
            Surface(tonalElevation = 3.dp, modifier = Modifier.navigationBarsPadding()) {
                Column {
                    if (!isDefault) {
                        Text(
                            "برنامه پیش‌فرض نیست؛ پیام ارسالی در فهرست ثبت نمی‌شود.",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.error,
                            modifier = Modifier.clickable { requestDefault() }.padding(horizontal = 12.dp, vertical = 4.dp)
                        )
                    }
                    if (canReply) {
                        Row(
                            Modifier.fillMaxWidth().padding(8.dp),
                            verticalAlignment = Alignment.Bottom
                        ) {
                            if (sims.size > 1) {
                                Box {
                                    val cur = sims.firstOrNull { it.subId == settings.simSubId }
                                    AssistChip(
                                        onClick = { simMenu = true },
                                        label = { Text(cur?.label?.substringBefore(" (") ?: "سیم") }
                                    )
                                    DropdownMenu(expanded = simMenu, onDismissRequest = { simMenu = false }) {
                                        DropdownMenuItem(text = { Text("پیش‌فرض سیستم") }, onClick = {
                                            simMenu = false; vm.updateSettings(settings.copy(simSubId = -1))
                                        })
                                        sims.forEach { s ->
                                            DropdownMenuItem(text = { Text(s.label) }, onClick = {
                                                simMenu = false; vm.updateSettings(settings.copy(simSubId = s.subId))
                                            })
                                        }
                                    }
                                }
                                Spacer(Modifier.width(6.dp))
                            }
                            OutlinedTextField(
                                value = text,
                                onValueChange = { text = it },
                                modifier = Modifier.weight(1f),
                                placeholder = { Text("پیام") },
                                maxLines = 5,
                                shape = RoundedCornerShape(24.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            FilledIconButton(
                                enabled = text.isNotBlank(),
                                onClick = {
                                    val body = text
                                    text = ""
                                    vm.send(address, body) { ok ->
                                        if (!ok) Toast.makeText(ctx, "ارسال ناموفق بود", Toast.LENGTH_SHORT).show()
                                    }
                                }
                            ) { Icon(Icons.AutoMirrored.Filled.Send, "ارسال") }
                        }
                    } else {
                        Text(
                            "امکان پاسخ به این فرستنده وجود ندارد",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.fillMaxWidth().padding(16.dp)
                        )
                    }
                }
            }
        }
    ) { pad ->
        LazyColumn(
            Modifier.padding(pad).fillMaxSize(),
            reverseLayout = true,
            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            items(desc.size, key = { desc[it].id }) { i ->
                val m = desc[i]
                val header = i == desc.lastIndex || dayOf(desc[i + 1].date) != dayOf(m.date)
                Column(Modifier.fillMaxWidth()) {
                    if (header) {
                        Box(Modifier.fillMaxWidth().padding(vertical = 8.dp), contentAlignment = Alignment.Center) {
                            Text(
                                Jalali.dayLabel(m.date),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    MessageBubble(
                        m = m,
                        menuOpen = msgMenu == m.id,
                        onLong = { msgMenu = m.id },
                        onDismiss = { msgMenu = null },
                        onCopy = {
                            clipboard.setText(AnnotatedString(m.body)); msgMenu = null
                        },
                        onDelete = { vm.delete(listOf(m.id)); msgMenu = null },
                        onResend = { vm.resend(m); msgMenu = null }
                    )
                }
            }
        }
    }

    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("حذف پیام‌ها") },
            text = { Text("پیام‌های این بخش از این مکالمه حذف شود؟") },
            confirmButton = {
                TextButton(onClick = {
                    confirmDelete = false
                    vm.deleteConversation(screen.key, if (showAll) null else screen.group)
                    vm.pop()
                }) { Text("حذف") }
            },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("انصراف") } }
        )
    }
}

@Composable
private fun MessageBubble(
    m: Sms,
    menuOpen: Boolean,
    onLong: () -> Unit,
    onDismiss: () -> Unit,
    onCopy: () -> Unit,
    onDelete: () -> Unit,
    onResend: () -> Unit
) {
    val ctx = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val mine = !m.inbound
    val failed = m.type == SmsType.FAILED
    val bg = when {
        failed -> MaterialTheme.colorScheme.errorContainer
        mine -> MaterialTheme.colorScheme.primaryContainer
        else -> MaterialTheme.colorScheme.surfaceVariant
    }
    val code = if (m.inbound) Classifier.otpCode(m.body) else null
    Box(
        Modifier.fillMaxWidth(),
        contentAlignment = if (mine) Alignment.CenterStart else Alignment.CenterEnd
    ) {
        Column(
            Modifier
                .widthIn(max = 300.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(bg)
                .combinedClickable(onClick = { if (failed) onResend() }, onLongClick = onLong)
                .padding(horizontal = 12.dp, vertical = 8.dp)
        ) {
            Text(m.body, style = MaterialTheme.typography.bodyMedium)
            if (code != null) {
                Spacer(Modifier.height(6.dp))
                AssistChip(
                    onClick = {
                        clipboard.setText(AnnotatedString(code))
                        Toast.makeText(ctx, "کد کپی شد", Toast.LENGTH_SHORT).show()
                    },
                    label = { Text("کپی کد  $code") },
                    leadingIcon = { Icon(Icons.Filled.ContentCopy, null, Modifier.size(16.dp)) }
                )
            }
            Spacer(Modifier.height(2.dp))
            val statusText = when {
                failed -> "ناموفق — لمس برای ارسال مجدد"
                m.type == SmsType.OUTBOX || m.type == SmsType.QUEUED -> "در حال ارسال…"
                mine && m.status == 0 -> "تحویل شد"
                mine -> "ارسال شد"
                else -> ""
            }
            Text(
                Jalali.time(m.date) + if (statusText.isNotEmpty()) "  ·  $statusText" else "",
                style = MaterialTheme.typography.labelSmall,
                color = if (failed) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        DropdownMenu(expanded = menuOpen, onDismissRequest = onDismiss) {
            DropdownMenuItem(text = { Text("کپی متن") }, onClick = onCopy)
            if (failed) DropdownMenuItem(text = { Text("ارسال مجدد") }, onClick = onResend)
            DropdownMenuItem(text = { Text("حذف") }, onClick = onDelete)
        }
    }
}

@Composable
fun NewMessageScreen(vm: MainViewModel, screen: Screen.NewMessage) {
    val ctx = LocalContext.current
    val contacts by vm.contacts.collectAsStateWithLifecycle()
    var to by rememberSaveable { mutableStateOf(screen.address) }
    var body by rememberSaveable { mutableStateOf(screen.body) }
    val q = normalizeText(to).trim()
    val suggestions = remember(contacts, q) {
        if (q.isEmpty()) emptyList()
        else contacts.filter { normalizeText(it.name).contains(q) || normalizeText(it.number).replace(" ", "").contains(q) }.take(6)
    }
    val valid = Phone.canReply(to)

    Scaffold(
        modifier = Modifier.imePadding(),
        topBar = { BackTopBar("پیام جدید") { vm.pop() } }
    ) { pad ->
        Column(Modifier.padding(pad).padding(12.dp).fillMaxSize()) {
            OutlinedTextField(
                value = to, onValueChange = { to = it },
                label = { Text("گیرنده (نام یا شماره)") },
                singleLine = true, modifier = Modifier.fillMaxWidth()
            )
            if (suggestions.isNotEmpty()) {
                Card(Modifier.fillMaxWidth().padding(top = 4.dp)) {
                    suggestions.forEach { c ->
                        Column(Modifier.fillMaxWidth().clickable { to = c.number }.padding(12.dp)) {
                            Text(c.name, style = MaterialTheme.typography.bodyMedium)
                            Text(
                                c.number, style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
                value = body, onValueChange = { body = it },
                label = { Text("متن پیام") },
                modifier = Modifier.fillMaxWidth().weight(1f, fill = false).heightIn(min = 140.dp)
            )
            Spacer(Modifier.height(8.dp))
            Button(
                enabled = valid && body.isNotBlank(),
                modifier = Modifier.fillMaxWidth(),
                onClick = {
                    val addr = to.trim()
                    vm.send(addr, body) { ok ->
                        if (!ok) Toast.makeText(ctx, "ارسال ناموفق بود", Toast.LENGTH_SHORT).show()
                    }
                    vm.pop()
                    vm.push(Screen.Thread(Phone.key(addr), null))
                }
            ) { Text("ارسال") }
        }
    }
}
