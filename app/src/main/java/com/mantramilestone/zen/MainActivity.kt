package com.mantramilestone.zen

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.ContactsContract
import android.provider.Settings
import android.view.View
import android.view.WindowManager
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import android.webkit.WebView
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FloatingActionButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SmallFloatingActionButton
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mantramilestone.zen.bridge.ZenBridge
import com.mantramilestone.zen.ui.ZenUiState
import com.mantramilestone.zen.ui.ZenViewModel
import com.mantramilestone.zen.ui.components.MANTRA_WEB_APP_URL
import com.mantramilestone.zen.ui.components.MantraWebView
import com.mantramilestone.zen.ui.components.PermissionOnboardingSheet
import com.mantramilestone.zen.ui.components.ZenSettingsSheet
import com.mantramilestone.zen.ui.theme.MantraZenTheme
import com.mantramilestone.zen.zen.PermissionChecker
import org.json.JSONObject

class MainActivity : ComponentActivity() {

    private val viewModel: ZenViewModel by viewModels {
        ZenViewModel.factory(application)
    }

    private var webViewRef: WebView? = null
    private var pendingFilePathCallback: ValueCallback<Array<Uri>>? = null

    private val fileChooserLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val callback = pendingFilePathCallback
        pendingFilePathCallback = null
        val uris = WebChromeClient.FileChooserParams.parseResult(result.resultCode, result.data)
        callback?.onReceiveValue(uris)
    }

    private val phonePermissionsLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) {
        viewModel.refreshPermissions()
    }

    private val postNotificationsLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) {
        viewModel.refreshPermissions()
    }

    private val contactsPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        viewModel.refreshPermissions()
        if (granted) {
            launchContactPicker()
        }
    }

    private val pickContactLauncher = registerForActivityResult(
        ActivityResultContracts.PickContact()
    ) { contactUri ->
        if (contactUri != null) {
            resolvePickedContact(contactUri)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val initialUrl = extractWebUrlFromIntent(intent) ?: MANTRA_WEB_APP_URL
        handleDeepLinkActions(intent)

        val zenBridge = ZenBridge(
            context = applicationContext,
            onEnterZenRequested = { phone, name ->
                runOnUiThread { viewModel.enterZenMode(overridePhone = phone, overrideName = name) }
            },
            onExitZenRequested = {
                runOnUiThread { viewModel.exitZenMode() }
            },
            onSaveContactRequested = { name, phone ->
                runOnUiThread { viewModel.saveEmergencyContact(name, phone) }
            },
            onOpenNativeSettings = {
                runOnUiThread { viewModel.openSettingsSheet() }
            },
            onOpenPermissions = {
                runOnUiThread { viewModel.openOnboardingSheet() }
            },
            onPickContactRequested = {
                runOnUiThread { requestContactPick() }
            }
        )

        setContent {
            MantraZenTheme {
                val uiState by viewModel.uiState.collectAsStateWithLifecycle()
                var customFullscreenView by remember { mutableStateOf<View?>(null) }
                var customViewCallback by remember {
                    mutableStateOf<WebChromeClient.CustomViewCallback?>(null)
                }

                // Sync immersive fullscreen & wake lock with Zen Mode state
                LaunchedEffect(uiState.isZenActive) {
                    applyZenWindowMode(uiState.isZenActive)
                }

                // Instant Native -> Web state sync whenever Zen state, contact, or permissions change
                LaunchedEffect(
                    uiState.isZenActive,
                    uiState.emergencyContact,
                    uiState.permissions
                ) {
                    pushNativeStateToWeb(webViewRef, uiState)
                }

                DisposableEffect(Unit) {
                    onDispose {
                        applyZenWindowMode(false)
                    }
                }

                BackHandler(enabled = uiState.isZenActive || (webViewRef?.canGoBack() == true)) {
                    if (uiState.isZenActive) {
                        // Intentionally trapped during Zen chanting
                    } else if (webViewRef?.canGoBack() == true) {
                        webViewRef?.goBack()
                    }
                }

                Box(modifier = Modifier.fillMaxSize()) {
                    MantraWebView(
                        modifier = Modifier.fillMaxSize(),
                        initialUrl = initialUrl,
                        zenBridge = zenBridge,
                        onWebViewReady = { webViewRef = it },
                        onPageLoaded = { view -> pushNativeStateToWeb(view, uiState) },
                        onLoadingChanged = { viewModel.setWebLoading(it) },
                        onFileChooserRequested = { callback, params ->
                            pendingFilePathCallback?.onReceiveValue(null)
                            pendingFilePathCallback = callback
                            try {
                                fileChooserLauncher.launch(params.createIntent())
                            } catch (_: Exception) {
                                pendingFilePathCallback?.onReceiveValue(null)
                                pendingFilePathCallback = null
                            }
                        },
                        onCustomFullscreenChanged = { view, callback ->
                            if (view != null) {
                                customFullscreenView = view
                                customViewCallback = callback
                                viewModel.enterZenMode()
                            } else {
                                customViewCallback?.onCustomViewHidden()
                                customViewCallback = null
                                customFullscreenView = null
                                viewModel.exitZenMode()
                            }
                        }
                    )

                    customFullscreenView?.let { fsView ->
                        AndroidView(
                            factory = { fsView },
                            modifier = Modifier.fillMaxSize()
                        )
                    }

                    if (uiState.isWebLoading) {
                        CircularProgressIndicator(
                            modifier = Modifier.align(Alignment.Center),
                            color = MaterialTheme.colorScheme.primary
                        )
                    }

                    if (!uiState.isZenActive) {
                        SmallFloatingActionButton(
                            onClick = { viewModel.openSettingsSheet() },
                            shape = CircleShape,
                            containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f),
                            contentColor = MaterialTheme.colorScheme.primary,
                            elevation = FloatingActionButtonDefaults.elevation(defaultElevation = 4.dp),
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .statusBarsPadding()
                                .padding(top = 12.dp, end = 12.dp)
                                .size(48.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Shield,
                                contentDescription = "Zen Call & DND Shield Settings"
                            )
                        }
                    }
                }

                if (uiState.showSettingsSheet) {
                    ZenSettingsSheet(
                        contact = uiState.emergencyContact,
                        permissions = uiState.permissions,
                        isZenActive = uiState.isZenActive,
                        statusMessage = uiState.statusBannerMessage,
                        onDismiss = { viewModel.closeSettingsSheet() },
                        onPickFromContacts = { requestContactPick() },
                        onSaveContact = { name, phone -> viewModel.saveEmergencyContact(name, phone) },
                        onClearContact = { viewModel.clearEmergencyContact() },
                        onOpenPermissions = { viewModel.openOnboardingSheet() },
                        onToggleZenManual = {
                            if (uiState.isZenActive) {
                                viewModel.exitZenMode()
                            } else {
                                viewModel.enterZenMode()
                            }
                        }
                    )
                }

                if (uiState.showOnboardingSheet) {
                    PermissionOnboardingSheet(
                        permissions = uiState.permissions,
                        onDismiss = { viewModel.dismissOnboardingSheet() },
                        onRequestDnd = { openDndSettings() },
                        onRequestNotificationListener = { openNotificationListenerSettings() },
                        onRequestPhonePermissions = { requestPhoneAndCallLogPermissions() },
                        onRequestNotificationPostPermission = { requestPostNotificationPermission() }
                    )
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        extractWebUrlFromIntent(intent)?.let { url ->
            webViewRef?.loadUrl(url)
        }
        handleDeepLinkActions(intent)
    }

    override fun onResume() {
        super.onResume()
        viewModel.refreshPermissions()
    }

    private fun extractWebUrlFromIntent(intent: Intent?): String? {
        val data = intent?.data ?: return null
        return if (data.scheme == "https" && data.host == "mantra-milestone-keeper.lovable.app") {
            data.toString()
        } else {
            null
        }
    }

    private fun handleDeepLinkActions(intent: Intent?) {
        val data = intent?.data ?: return
        if (data.scheme == "mantrazen") {
            when (data.host?.lowercase()) {
                "zen" -> viewModel.enterZenMode()
                "exit" -> viewModel.exitZenMode()
                "settings" -> viewModel.openSettingsSheet()
                "permissions" -> viewModel.openOnboardingSheet()
            }
        }
    }

    private fun pushNativeStateToWeb(webView: WebView?, state: ZenUiState) {
        if (webView == null) return
        val json = JSONObject().apply {
            put("isNativeApp", true)
            put("isZenActive", state.isZenActive)
            put("contactName", state.emergencyContact.name)
            put("contactPhone", state.emergencyContact.phoneNumber)
            put("hasDndPermission", state.permissions.dndAccess)
            put("hasNotificationListener", state.permissions.notificationListener)
            put("hasPhonePermissions", state.permissions.phoneAndCallLog)
            put("allCorePermissionsGranted", state.permissions.allCoreGranted)
        }.toString()
        webView.evaluateJavascript(
            "window.__onNativeZenState && window.__onNativeZenState($json);",
            null
        )
    }

    private fun applyZenWindowMode(enabled: Boolean) {
        val controller = WindowCompat.getInsetsController(window, window.decorView)
        if (enabled) {
            window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            controller.systemBarsBehavior =
                WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            controller.hide(WindowInsetsCompat.Type.systemBars())
        } else {
            window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            controller.show(WindowInsetsCompat.Type.systemBars())
        }
    }

    private fun openDndSettings() {
        startActivity(Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS))
    }

    private fun openNotificationListenerSettings() {
        startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
    }

    private fun requestPhoneAndCallLogPermissions() {
        phonePermissionsLauncher.launch(
            arrayOf(
                Manifest.permission.READ_PHONE_STATE,
                Manifest.permission.READ_CALL_LOG
            )
        )
    }

    private fun requestPostNotificationPermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            postNotificationsLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    private fun requestContactPick() {
        if (PermissionChecker.hasContactsPermission(this)) {
            launchContactPicker()
        } else {
            contactsPermissionLauncher.launch(Manifest.permission.READ_CONTACTS)
        }
    }

    private fun launchContactPicker() {
        pickContactLauncher.launch(null)
    }

    private fun resolvePickedContact(contactUri: Uri) {
        var displayName = ""
        var contactId = ""
        var phoneNumber = ""

        contentResolver.query(
            contactUri,
            arrayOf(ContactsContract.Contacts._ID, ContactsContract.Contacts.DISPLAY_NAME),
            null,
            null,
            null
        )?.use { cursor ->
            if (cursor.moveToFirst()) {
                contactId = cursor.getString(0).orEmpty()
                displayName = cursor.getString(1).orEmpty()
            }
        }

        if (contactId.isNotEmpty()) {
            contentResolver.query(
                ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
                arrayOf(ContactsContract.CommonDataKinds.Phone.NUMBER),
                "${ContactsContract.CommonDataKinds.Phone.CONTACT_ID} = ?",
                arrayOf(contactId),
                null
            )?.use { phoneCursor ->
                if (phoneCursor.moveToFirst()) {
                    phoneNumber = phoneCursor.getString(0).orEmpty()
                }
            }
        }

        if (displayName.isNotBlank() || phoneNumber.isNotBlank()) {
            viewModel.saveEmergencyContact(displayName, phoneNumber)
        }
    }
}
