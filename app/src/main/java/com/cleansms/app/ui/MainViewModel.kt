package com.cleansms.app.ui

import android.app.Application
import android.database.ContentObserver
import android.net.Uri
import android.os.Handler
import android.os.Looper
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.cleansms.app.data.*
import com.cleansms.app.filter.Classifier
import com.cleansms.app.util.Phone
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

sealed interface Screen {
    data object Home : Screen
    data class Thread(val key: String, val group: Group?) : Screen
    data class NewMessage(val address: String = "", val body: String = "") : Screen
    data object Settings : Screen
    data object Blocked : Screen
    data object Rules : Screen
}

class Snapshot(
    val byKey: Map<String, List<Sms>>,          // ascending by date
    val category: Map<Long, Category>,           // sms id -> category
    val conversations: Map<Group, List<Conversation>>,
    val names: Map<String, String>
) {
    companion object {
        val EMPTY = Snapshot(emptyMap(), emptyMap(), emptyMap(), emptyMap())
    }
}

class MainViewModel(app: Application) : AndroidViewModel(app) {
    private val prefs = Prefs(app)

    private val _snapshot = MutableStateFlow(Snapshot.EMPTY)
    val snapshot: StateFlow<Snapshot> = _snapshot

    private val _settings = MutableStateFlow(prefs.settings())
    val settings: StateFlow<Settings> = _settings

    private val _rules = MutableStateFlow(prefs.rules())
    val rules: StateFlow<Map<String, Group>> = _rules

    private val _contacts = MutableStateFlow<List<ContactEntry>>(emptyList())
    val contacts: StateFlow<List<ContactEntry>> = _contacts

    private val _sims = MutableStateFlow<List<SimInfo>>(emptyList())
    val sims: StateFlow<List<SimInfo>> = _sims

    private val _loading = MutableStateFlow(true)
    val loading: StateFlow<Boolean> = _loading

    private val _isDefault = MutableStateFlow(false)
    val isDefault: StateFlow<Boolean> = _isDefault

    var stack by mutableStateOf<List<Screen>>(listOf(Screen.Home))
        private set
    val current: Screen get() = stack.last()

    private var loadJob: Job? = null
    private var debounce: Job? = null

    private val observer = object : ContentObserver(Handler(Looper.getMainLooper())) {
        override fun onChange(selfChange: Boolean) {
            debounce?.cancel()
            debounce = viewModelScope.launch {
                delay(350)
                reload()
            }
        }
    }

    init {
        try {
            app.contentResolver.registerContentObserver(Uri.parse("content://sms"), true, observer)
        } catch (_: Exception) {
        }
    }

    override fun onCleared() {
        getApplication<Application>().contentResolver.unregisterContentObserver(observer)
    }

    // ---- navigation ----
    fun push(s: Screen) { stack = stack + s }
    fun pop(): Boolean {
        if (stack.size <= 1) return false
        stack = stack.dropLast(1)
        return true
    }
    fun resetTo(s: Screen) { stack = listOf(Screen.Home, s).distinct() }

    // ---- data ----
    fun reload() {
        loadJob?.cancel()
        loadJob = viewModelScope.launch {
            val app = getApplication<Application>()
            _isDefault.value = SmsRepo.isDefaultApp(app)
            val result = withContext(Dispatchers.Default) {
                val contactList = ContactsRepo.loadAll(app)
                val names = HashMap<String, String>()
                for (c in contactList) {
                    val k = Phone.key(c.number)
                    if (k.isNotEmpty() && !names.containsKey(k)) names[k] = c.name
                }
                val sims = SmsRepo.activeSims(app)
                val snap = build(SmsRepo.loadAll(app), names, _rules.value, _settings.value)
                Triple(snap, contactList, sims)
            }
            _snapshot.value = result.first
            _contacts.value = result.second
            _sims.value = result.third
            _loading.value = false
        }
    }

    private fun build(
        messages: List<Sms>,
        names: Map<String, String>,
        rules: Map<String, Group>,
        settings: Settings
    ): Snapshot {
        val grouped = HashMap<String, MutableList<Sms>>()
        for (m in messages) grouped.getOrPut(Phone.key(m.address)) { ArrayList() }.add(m)

        val byKey = HashMap<String, List<Sms>>()
        val catMap = HashMap<Long, Category>()
        val convs = HashMap<Group, MutableList<Conversation>>()

        for ((key, list) in grouped) {
            val asc = list.sortedBy { it.date }
            byKey[key] = asc
            val isContact = names.containsKey(key)
            val known = isContact || asc.any { !it.inbound }
            val rule = rules[key]
            var lastInbound: Category? = null
            for (m in asc) {
                if (m.inbound) {
                    val auto = Classifier.classify(
                        m.address, m.body, known, settings.spamKeywords, settings.importantKeywords
                    )
                    val c = Classifier.applyRule(auto, rule)
                    catMap[m.id] = c
                    lastInbound = c
                }
            }
            val sentCat = lastInbound ?: Classifier.applyRule(Category.PERSONAL, rule)
            for (m in asc) if (!m.inbound) catMap[m.id] = sentCat

            val address = asc.last().address
            val title = names[key] ?: Phone.display(address)
            for (g in Group.values()) {
                val inGroup = asc.filter { catMap[it.id]?.group == g }
                if (inGroup.isEmpty()) continue
                val last = inGroup.last()
                val unread = inGroup.count { it.inbound && !it.read }
                convs.getOrPut(g) { ArrayList() }.add(
                    Conversation(key, address, title, g, last, catMap[last.id] ?: Category.OTHER, unread, isContact)
                )
            }
        }
        val sorted = convs.mapValues { e -> e.value.sortedByDescending { it.last.date } }
        return Snapshot(byKey, catMap, sorted, names)
    }

    fun refreshSettingsDependent() = reload()

    // ---- settings / rules ----
    fun updateSettings(s: Settings) {
        val classificationChanged = s.spamKeywords != _settings.value.spamKeywords ||
            s.importantKeywords != _settings.value.importantKeywords
        prefs.save(s)
        _settings.value = s
        if (classificationChanged) reload()
    }

    fun setRule(key: String, group: Group?) {
        prefs.setRule(key, group)
        _rules.value = prefs.rules()
        reload()
    }

    // ---- actions ----
    fun markRead(ids: List<Long>) {
        if (ids.isEmpty()) return
        viewModelScope.launch(Dispatchers.IO) {
            SmsRepo.markRead(getApplication(), ids)
        }
    }

    fun markAllRead(group: Group) {
        val snap = _snapshot.value
        val ids = ArrayList<Long>()
        for (c in snap.conversations[group].orEmpty()) {
            for (m in snap.byKey[c.key].orEmpty()) {
                if (m.inbound && !m.read && snap.category[m.id]?.group == group) ids.add(m.id)
            }
        }
        markRead(ids)
    }

    fun delete(ids: List<Long>) {
        viewModelScope.launch(Dispatchers.IO) {
            SmsRepo.delete(getApplication(), ids)
        }
    }

    fun deleteConversation(key: String, group: Group?) {
        val snap = _snapshot.value
        val ids = snap.byKey[key].orEmpty()
            .filter { group == null || snap.category[it.id]?.group == group }
            .map { it.id }
        delete(ids)
    }

    fun send(address: String, body: String, onDone: (Boolean) -> Unit = {}) {
        viewModelScope.launch {
            val ok = withContext(Dispatchers.IO) {
                SmsRepo.send(getApplication(), address, body, _settings.value.simSubId)
            }
            onDone(ok)
            if (!SmsRepo.isDefaultApp(getApplication())) reload()
        }
    }

    fun resend(sms: Sms) {
        viewModelScope.launch(Dispatchers.IO) {
            SmsRepo.delete(getApplication(), listOf(sms.id))
            SmsRepo.send(getApplication(), sms.address, sms.body, _settings.value.simSubId)
        }
    }
}
