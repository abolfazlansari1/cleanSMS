@file:OptIn(ExperimentalMaterial3Api::class)

package com.cleansms.app.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.cleansms.app.data.Group

@Composable
fun PermissionScreen(onGrant: () -> Unit, onSettings: () -> Unit) {
    Scaffold { pad ->
        Column(
            Modifier.padding(pad).fillMaxSize().padding(24.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text("Clean SMS", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(16.dp))
            Text(
                "برای خواندن و ارسال پیامک، تشخیص مخاطبین و نمایش اعلان، مجوزهای برنامه لازم است.",
                style = MaterialTheme.typography.bodyMedium
            )
            Spacer(Modifier.height(20.dp))
            Button(onClick = onGrant, modifier = Modifier.fillMaxWidth()) { Text("اعطای مجوزها") }
            Spacer(Modifier.height(8.dp))
            OutlinedButton(onClick = onSettings, modifier = Modifier.fillMaxWidth()) { Text("باز کردن تنظیمات برنامه") }
        }
    }
}

@Composable
private fun SwitchRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable { onChange(!checked) }.padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onChange)
    }
}

@Composable
private fun SectionTitle(t: String) {
    Text(
        t, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(top = 20.dp, bottom = 6.dp)
    )
}

@Composable
fun SettingsScreen(vm: MainViewModel, requestDefault: () -> Unit) {
    val settings by vm.settings.collectAsStateWithLifecycle()
    val isDefault by vm.isDefault.collectAsStateWithLifecycle()
    val sims by vm.sims.collectAsStateWithLifecycle()
    var spamKw by rememberSaveable(settings.spamKeywords) { mutableStateOf(settings.spamKeywords) }
    var impKw by rememberSaveable(settings.importantKeywords) { mutableStateOf(settings.importantKeywords) }

    Scaffold(topBar = { BackTopBar("تنظیمات") { vm.pop() } }) { pad ->
        Column(
            Modifier.padding(pad).fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp)
        ) {
            SectionTitle("برنامه پیش‌فرض")
            Text(if (isDefault) "این برنامه پیامک پیش‌فرض است." else "این برنامه پیامک پیش‌فرض نیست.")
            if (!isDefault) {
                Spacer(Modifier.height(8.dp))
                Button(onClick = requestDefault) { Text("تنظیم به‌عنوان پیش‌فرض") }
            }

            SectionTitle("اعلان‌ها")
            Text("پیام‌های مهم (افراد، بانک، کدها) همیشه اعلان دارند.", style = MaterialTheme.typography.bodySmall)
            SwitchRow("اعلان بی‌صدا برای پیام‌های «سایر»", settings.notifyOther) {
                vm.updateSettings(settings.copy(notifyOther = it))
            }
            SwitchRow("اعلان برای پیام‌های تبلیغاتی", settings.notifySpam) {
                vm.updateSettings(settings.copy(notifySpam = it))
            }

            if (sims.size > 1) {
                SectionTitle("سیم‌کارت ارسال")
                Row(Modifier.fillMaxWidth().clickable { vm.updateSettings(settings.copy(simSubId = -1)) },
                    verticalAlignment = Alignment.CenterVertically) {
                    RadioButton(selected = settings.simSubId == -1, onClick = { vm.updateSettings(settings.copy(simSubId = -1)) })
                    Text("پیش‌فرض سیستم")
                }
                sims.forEach { s ->
                    Row(Modifier.fillMaxWidth().clickable { vm.updateSettings(settings.copy(simSubId = s.subId)) },
                        verticalAlignment = Alignment.CenterVertically) {
                        RadioButton(selected = settings.simSubId == s.subId, onClick = { vm.updateSettings(settings.copy(simSubId = s.subId)) })
                        Text(s.label)
                    }
                }
            }

            SectionTitle("کلمات کلیدی دلخواه")
            Text("با کاما جدا کنید. هر پیامی که شامل این کلمات باشد به بخش انتخابی می‌رود.", style = MaterialTheme.typography.bodySmall)
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
                value = impKw, onValueChange = { impKw = it },
                label = { Text("همیشه مهم") }, modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
                value = spamKw, onValueChange = { spamKw = it },
                label = { Text("همیشه تبلیغاتی") }, modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(8.dp))
            Button(onClick = {
                vm.updateSettings(settings.copy(spamKeywords = spamKw.trim(), importantKeywords = impKw.trim()))
            }) { Text("ذخیره کلمات") }

            SectionTitle("فرستنده‌ها")
            OutlinedButton(onClick = { vm.push(Screen.Rules) }, modifier = Modifier.fillMaxWidth()) { Text("قوانین فرستنده‌ها") }
            Spacer(Modifier.height(8.dp))
            OutlinedButton(onClick = { vm.push(Screen.Blocked) }, modifier = Modifier.fillMaxWidth()) { Text("مسدودشده‌ها") }

            SectionTitle("درباره")
            Text("نسخه 2.0.0", style = MaterialTheme.typography.bodySmall)
            Text(
                "پیام‌های تصویری و چندرسانه‌ای (MMS) پشتیبانی نمی‌شوند. تشخیص مهم/تبلیغاتی روی دستگاه انجام می‌شود و داده‌ای ارسال نمی‌شود.",
                style = MaterialTheme.typography.bodySmall
            )
            Spacer(Modifier.height(32.dp))
        }
    }
}

@Composable
fun RulesScreen(vm: MainViewModel) {
    val rules by vm.rules.collectAsStateWithLifecycle()
    val snap by vm.snapshot.collectAsStateWithLifecycle()
    val entries = rules.entries.sortedBy { it.key }
    Scaffold(topBar = { BackTopBar("قوانین فرستنده‌ها") { vm.pop() } }) { pad ->
        LazyColumn(Modifier.padding(pad).fillMaxSize()) {
            if (entries.isEmpty()) item {
                Box(Modifier.fillMaxWidth().padding(48.dp), contentAlignment = Alignment.Center) {
                    Text("قانونی ثبت نشده است", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            items(entries, key = { it.key }) { e ->
                val label = when (e.value) {
                    Group.IMPORTANT -> "همیشه مهم"
                    Group.OTHER -> "همیشه سایر"
                    Group.SPAM -> "همیشه تبلیغاتی"
                    Group.BLOCKED -> "مسدود"
                }
                Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(snap.names[e.key] ?: e.key)
                        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    TextButton(onClick = { vm.setRule(e.key, null) }) { Text("حذف") }
                }
            }
        }
    }
}
