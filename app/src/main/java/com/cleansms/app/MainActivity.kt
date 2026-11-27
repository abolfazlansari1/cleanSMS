package com.cleansms.app

import android.Manifest
import android.app.role.RoleManager
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.provider.Telephony
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import com.cleansms.app.ui.AppRoot
import com.cleansms.app.ui.CleanSmsTheme
import com.cleansms.app.ui.MainViewModel
import com.cleansms.app.ui.PermissionScreen
import com.cleansms.app.ui.Screen

class MainActivity : ComponentActivity() {
    private val vm: MainViewModel by viewModels()
    private var hasSms by mutableStateOf(false)

    private val permLauncher =
        registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
            hasSms = smsGranted()
            vm.reload()
        }

    private val roleLauncher =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) {
            hasSms = smsGranted()
            vm.reload()
        }

    private fun smsGranted() =
        ContextCompat.checkSelfPermission(this, Manifest.permission.READ_SMS) == PackageManager.PERMISSION_GRANTED

    private fun requestPermissions() {
        val list = ArrayList<String>()
        list.add(Manifest.permission.READ_SMS)
        list.add(Manifest.permission.SEND_SMS)
        list.add(Manifest.permission.RECEIVE_SMS)
        list.add(Manifest.permission.RECEIVE_MMS)
        list.add(Manifest.permission.RECEIVE_WAP_PUSH)
        list.add(Manifest.permission.READ_CONTACTS)
        list.add(Manifest.permission.READ_PHONE_STATE)
        if (Build.VERSION.SDK_INT >= 33) list.add(Manifest.permission.POST_NOTIFICATIONS)
        permLauncher.launch(list.toTypedArray())
    }

    private fun requestDefault() {
        if (Build.VERSION.SDK_INT >= 29) {
            val rm = getSystemService(RoleManager::class.java)
            if (rm != null && rm.isRoleAvailable(RoleManager.ROLE_SMS) && !rm.isRoleHeld(RoleManager.ROLE_SMS)) {
                roleLauncher.launch(rm.createRequestRoleIntent(RoleManager.ROLE_SMS))
            }
        } else {
            val i = Intent(Telephony.Sms.Intents.ACTION_CHANGE_DEFAULT)
            i.putExtra(Telephony.Sms.Intents.EXTRA_PACKAGE_NAME, packageName)
            roleLauncher.launch(i)
        }
    }

    private fun openAppSettings() {
        startActivity(
            Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$packageName"))
        )
    }

    private fun handleIntent(intent: Intent?) {
        if (intent == null) return
        val key = intent.getStringExtra("open_key")
        if (intent.action == "com.cleansms.app.OPEN_THREAD" && key != null) {
            vm.resetTo(Screen.Thread(key, null))
            return
        }
        val data = intent.data
        if (data != null && (intent.action == Intent.ACTION_SENDTO || intent.action == Intent.ACTION_VIEW ||
                intent.action == Intent.ACTION_SEND)
        ) {
            val ssp = Uri.decode(data.schemeSpecificPart ?: "")
            val address = ssp.substringBefore('?').trim()
            var body = intent.getStringExtra("sms_body") ?: intent.getStringExtra(Intent.EXTRA_TEXT) ?: ""
            if (body.isEmpty() && ssp.contains("body=")) {
                body = Uri.decode(ssp.substringAfter("body=").substringBefore('&'))
            }
            vm.resetTo(Screen.NewMessage(address, body))
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        hasSms = smsGranted()
        if (savedInstanceState == null) handleIntent(intent)
        setContent {
            CleanSmsTheme {
                if (!hasSms) {
                    PermissionScreen(onGrant = { requestPermissions() }, onSettings = { openAppSettings() })
                } else {
                    AppRoot(vm = vm, requestDefault = { requestDefault() })
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIntent(intent)
    }

    override fun onResume() {
        super.onResume()
        hasSms = smsGranted()
        if (hasSms) vm.reload()
    }
}
