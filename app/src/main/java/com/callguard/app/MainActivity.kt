package com.callguard.app

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.PowerManager
import android.provider.Settings
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccessibilityNew
import androidx.compose.material.icons.filled.BatteryChargingFull
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.VpnKey
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Divider
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.core.content.ContextCompat

private val BG = Color(0xFF0B1220)
private val CARD = Color(0xFF151F32)
private val GREEN = Color(0xFF34D399)
private val AMBER = Color(0xFFFBBF24)
private val MUTED = Color(0xFF94A3B8)

class MainActivity : ComponentActivity() {

    private var resumeTick by mutableIntStateOf(0)
    private lateinit var requestPostNotifications: ActivityResultLauncher<String>

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        ProtectionController.attach(this)
        requestPostNotifications =
            registerForActivityResult(ActivityResultContracts.RequestPermission()) { /* handled by status refresh */ }

        setContent {
            MaterialTheme(
                colorScheme = darkColorScheme(
                    primary = GREEN,
                    onPrimary = Color(0xFF08251C),
                    background = BG,
                    surface = CARD,
                    onSurface = Color(0xFFE2E8F0)
                )
            ) {
                Surface(modifier = Modifier.fillMaxSize(), color = BG) {
                    CallGuardScreen(
                        resumeTick = resumeTick,
                        onRefresh = { resumeTick++ },
                        requestNotifications = {
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                requestPostNotifications.launch(Manifest.permission.POST_NOTIFICATIONS)
                            }
                        }
                    )
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        CallNotificationListener.requestRebindIfNeeded(this)
        resumeTick++
    }
}

private data class Status(
    val hasPin: Boolean,
    val pinRequired: Boolean,
    val pinLength: Int,
    val listener: Boolean,
    val overlay: Boolean,
    val postNotif: Boolean,
    val accessibility: Boolean,
    val batteryIgnored: Boolean,
    val autoEnabled: Boolean,
    val manualMode: Boolean,
    val locked: Boolean
)

private fun readStatus(ctx: Context): Status {
    val pm = ctx.getSystemService(Context.POWER_SERVICE) as? PowerManager
    return Status(
        hasPin = Prefs.hasPin(ctx),
        pinRequired = Prefs.isPinRequired(ctx),
        pinLength = Prefs.pinLength(ctx),
        listener = CallNotificationListener.isEnabled(ctx),
        overlay = Settings.canDrawOverlays(ctx),
        postNotif = Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS) ==
            PackageManager.PERMISSION_GRANTED,
        accessibility = CallAccessibilityService.isEnabled(ctx),
        batteryIgnored = pm?.isIgnoringBatteryOptimizations(ctx.packageName) ?: true,
        autoEnabled = Prefs.isAutoEnabled(ctx),
        manualMode = ProtectionController.isManualMode(),
        locked = ProtectionController.isLocked()
    )
}

private fun openNotificationSettings(ctx: Context) {
    safeStart(ctx, Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
}

private fun openOverlaySettings(ctx: Context) {
    safeStart(
        ctx,
        Intent(
            Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
            Uri.parse("package:${ctx.packageName}")
        )
    )
}

private fun openBatterySettings(ctx: Context) {
    // Show the system "Allow in background?" dialog directly. Fall back to the list page.
    val direct = Intent(
        Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
        Uri.parse("package:${ctx.packageName}")
    )
    try {
        ctx.startActivity(direct)
    } catch (_: Exception) {
        safeStart(ctx, Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
    }
}

private fun openAccessibilitySettings(ctx: Context) {
    safeStart(ctx, Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
}

private fun safeStart(ctx: Context, intent: Intent) {
    try {
        ctx.startActivity(intent)
    } catch (_: Exception) {
        Toast.makeText(ctx, "Could not open this settings page", Toast.LENGTH_SHORT).show()
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CallGuardScreen(
    resumeTick: Int,
    onRefresh: () -> Unit,
    requestNotifications: () -> Unit
) {
    val ctx = LocalContext.current
    val s = remember(resumeTick) { readStatus(ctx) }

    var verifyAction by remember { mutableStateOf<String?>(null) } // "disable" | "change_pin"
    var showPinSetup by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 18.dp, vertical = 24.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Header
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                imageVector = Icons.Filled.Shield,
                contentDescription = null,
                tint = GREEN,
                modifier = Modifier.size(38.dp)
            )
            Spacer(Modifier.width(12.dp))
            Column {
                Text("CallGuard", fontSize = 26.sp, fontWeight = FontWeight.Bold, color = Color.White)
                Text(
                    "Auto touch protection for WhatsApp calls",
                    fontSize = 13.sp,
                    color = MUTED
                )
            }
        }

        if (showPinSetup) {
            PinSetupCard(
                isChange = s.hasPin,
                onSaved = {
                    showPinSetup = false
                    onRefresh()
                    Toast.makeText(ctx, "PIN saved", Toast.LENGTH_SHORT).show()
                },
                onCancel = if (s.hasPin) ({ showPinSetup = false }) else null
            )
        } else {
            if (!s.batteryIgnored && s.autoEnabled) {
                Card(
                    onClick = { openBatterySettings(ctx) },
                    colors = CardDefaults.cardColors(containerColor = Color(0xFF3A2A10)),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Filled.WarningAmber,
                            contentDescription = null,
                            tint = AMBER,
                            modifier = Modifier.size(24.dp)
                        )
                        Spacer(Modifier.width(10.dp))
                        Column(Modifier.weight(1f)) {
                            Text(
                                "Battery optimization is ON",
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
                                fontSize = 15.sp
                            )
                            Text(
                                "Tap to allow CallGuard to run in the background. Without this, protection can stop during calls.",
                                fontSize = 12.sp,
                                color = Color(0xFFE2E8F0),
                                lineHeight = 17.sp
                            )
                        }
                    }
                }
            }

            Text(
                "SETUP CHECKLIST",
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                color = MUTED,
                modifier = Modifier.padding(top = 6.dp)
            )

            Card(colors = CardDefaults.cardColors(containerColor = CARD), shape = RoundedCornerShape(16.dp)) {
                Column(Modifier.padding(14.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Filled.VpnKey,
                            contentDescription = null,
                            tint = if (s.pinRequired) GREEN else MUTED,
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(Modifier.width(10.dp))
                        Column(Modifier.weight(1f)) {
                            Text(
                                "1. Ask for PIN to unlock",
                                fontWeight = FontWeight.SemiBold,
                                color = Color.White,
                                fontSize = 15.sp
                            )
                            Text(
                                when {
                                    s.pinRequired -> "PIN is ON · hold the red lock icon, then enter PIN"
                                    s.hasPin -> "PIN is OFF · the lock icon unlocks without a PIN"
                                    else -> "No PIN yet · turn on to create one"
                                },
                                fontSize = 12.sp,
                                color = MUTED,
                                lineHeight = 17.sp
                            )
                        }
                        Switch(
                            checked = s.pinRequired,
                            onCheckedChange = { desired ->
                                if (desired) {
                                    if (s.hasPin) {
                                        Prefs.setPinRequired(ctx, true)
                                        onRefresh()
                                    } else {
                                        showPinSetup = true
                                    }
                                } else if (s.hasPin) {
                                    verifyAction = "pin_off"
                                }
                            }
                        )
                    }
                    if (s.hasPin) {
                        Spacer(Modifier.height(8.dp))
                        OutlinedButton(
                            onClick = { verifyAction = "change_pin" },
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Text("Change PIN", fontSize = 13.sp)
                        }
                    }
                }
            }

            var updateState by remember { mutableStateOf<String?>(null) }
            val currentVersion = remember(resumeTick) { UpdateChecker.currentVersion(ctx) }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                GridTile(
                    icon = Icons.Filled.NotificationsActive,
                    label = "Notification access",
                    status = if (s.listener) "ON" else "NEEDED",
                    statusColor = if (s.listener) GREEN else AMBER,
                    modifier = Modifier.weight(1f),
                    onClick = { openNotificationSettings(ctx) }
                )
                GridTile(
                    icon = Icons.Filled.Layers,
                    label = "Draw over apps",
                    status = if (s.overlay) "ON" else "NEEDED",
                    statusColor = if (s.overlay) GREEN else AMBER,
                    modifier = Modifier.weight(1f),
                    onClick = { openOverlaySettings(ctx) }
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                GridTile(
                    icon = Icons.Filled.Notifications,
                    label = "Notifications",
                    status = if (s.postNotif) "ON" else "NEEDED",
                    statusColor = if (s.postNotif) GREEN else AMBER,
                    modifier = Modifier.weight(1f),
                    onClick = {
                        if (s.postNotif) {
                            safeStart(ctx, Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
                                putExtra(Settings.EXTRA_APP_PACKAGE, ctx.packageName)
                            })
                        } else {
                            requestNotifications()
                        }
                    }
                )
                GridTile(
                    icon = Icons.Filled.BatteryChargingFull,
                    label = "Battery",
                    status = if (s.batteryIgnored) "OK" else "OFF",
                    statusColor = if (s.batteryIgnored) GREEN else AMBER,
                    modifier = Modifier.weight(1f),
                    onClick = { openBatterySettings(ctx) }
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                GridTile(
                    icon = Icons.Filled.AccessibilityNew,
                    label = "Backup detector",
                    status = when {
                        s.accessibility -> "ON"
                        else -> "OPTIONAL"
                    },
                    statusColor = if (s.accessibility) GREEN else MUTED,
                    modifier = Modifier.weight(1f),
                    onClick = { openAccessibilitySettings(ctx) }
                )
                GridTile(
                    icon = Icons.Filled.Shield,
                    label = "Auto-protect",
                    status = if (s.autoEnabled) "ON" else "OFF",
                    statusColor = if (s.autoEnabled) GREEN else AMBER,
                    modifier = Modifier.weight(1f),
                    onClick = {
                        if (s.autoEnabled) {
                            if (s.hasPin) {
                                verifyAction = "disable"
                            } else {
                                Prefs.setAutoEnabled(ctx, false)
                                onRefresh()
                            }
                        } else {
                            Prefs.setAutoEnabled(ctx, true)
                            onRefresh()
                        }
                    }
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                GridTile(
                    icon = Icons.Filled.PlayArrow,
                    label = "Test lock icon",
                    status = "15 SEC",
                    statusColor = GREEN,
                    modifier = Modifier.weight(1f),
                    onClick = {
                        if (!s.overlay) {
                            Toast.makeText(ctx, "Enable 'Draw over other apps' first", Toast.LENGTH_SHORT).show()
                            openOverlaySettings(ctx)
                        } else if (!ProtectionController.startTest(ctx)) {
                            Toast.makeText(ctx, "Turn on Auto-protect first", Toast.LENGTH_SHORT).show()
                        } else {
                            Toast.makeText(
                                ctx,
                                "Tap the green lock icon to lock · test ends in 15 s",
                                Toast.LENGTH_LONG
                            ).show()
                        }
                    }
                )
                GridTile(
                    icon = Icons.Filled.SystemUpdate,
                    label = "Check for update",
                    status = when {
                        updateState == "checking" -> "CHECKING…"
                        updateState == "uptodate" -> "UP TO DATE"
                        updateState == "failed" -> "FAILED · RETRY"
                        updateState != null && updateState!!.startsWith("new:") ->
                            "NEW v${updateState!!.removePrefix("new:")}"
                        else -> "v$currentVersion"
                    },
                    statusColor = when {
                        updateState == "checking" -> AMBER
                        updateState == "failed" -> AMBER
                        updateState != null && updateState!!.startsWith("new:") -> GREEN
                        updateState == "uptodate" -> GREEN
                        else -> MUTED
                    },
                    modifier = Modifier.weight(1f),
                    onClick = {
                        if (updateState != "checking") {
                            updateState = "checking"
                            UpdateChecker.check(ctx) { result ->
                                when (result) {
                                    is UpdateChecker.Result.Newer -> {
                                        updateState = "new:${result.version}"
                                        Toast.makeText(
                                            ctx,
                                            "New version ${result.version} found — opening download in browser",
                                            Toast.LENGTH_LONG
                                        ).show()
                                        UpdateChecker.openInBrowser(ctx, result.downloadUrl)
                                    }
                                    is UpdateChecker.Result.UpToDate -> {
                                        updateState = "uptodate"
                                        Toast.makeText(
                                            ctx,
                                            "You already have the latest version (${result.version})",
                                            Toast.LENGTH_SHORT
                                        ).show()
                                    }
                                    UpdateChecker.Result.Failed -> {
                                        updateState = "failed"
                                        Toast.makeText(
                                            ctx,
                                            "Could not check for update. Check internet and try again",
                                            Toast.LENGTH_LONG
                                        ).show()
                                    }
                                }
                            }
                        }
                    }
                )
            }

            Row(modifier = Modifier.fillMaxWidth()) {
                GridTile(
                    icon = Icons.Filled.Lock,
                    label = "Lock any screen",
                    status = when {
                        s.manualMode && s.locked -> "LOCKED"
                        s.manualMode -> "ARMED"
                        else -> "MANUAL"
                    },
                    statusColor = when {
                        s.manualMode && s.locked -> AMBER
                        s.manualMode -> GREEN
                        else -> MUTED
                    },
                    modifier = Modifier.fillMaxWidth(),
                    onClick = {
                        if (!s.overlay) {
                            Toast.makeText(ctx, "Enable 'Draw over other apps' first", Toast.LENGTH_SHORT).show()
                            openOverlaySettings(ctx)
                        } else if (ProtectionController.isManualMode()) {
                            if (ProtectionController.isLocked()) {
                                Toast.makeText(
                                    ctx,
                                    "Screen is locked. Touch and hold the red icon to unlock first",
                                    Toast.LENGTH_LONG
                                ).show()
                            } else {
                                ProtectionController.stopManualLock(ctx)
                                onRefresh()
                                Toast.makeText(ctx, "Manual lock stopped", Toast.LENGTH_SHORT).show()
                            }
                        } else {
                            ProtectionController.startManualLock(ctx)
                            onRefresh()
                            Toast.makeText(
                                ctx,
                                "Green lock icon appeared. Tap it to lock touches on any screen",
                                Toast.LENGTH_LONG
                            ).show()
                        }
                    }
                )
            }

            val missingRequired = !s.listener || !s.overlay || !s.postNotif
            Card(colors = CardDefaults.cardColors(containerColor = CARD), shape = RoundedCornerShape(16.dp)) {
                Column(Modifier.padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = if (missingRequired) Icons.Filled.WarningAmber else Icons.Filled.CheckCircle,
                            contentDescription = null,
                            tint = if (missingRequired) AMBER else GREEN,
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            if (missingRequired) "Setup incomplete" else "All required permissions granted",
                            fontWeight = FontWeight.Bold,
                            color = if (missingRequired) AMBER else GREEN
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                    Text(
                        "How to use during a call:\n" +
                            "• A WhatsApp call starts → a green lock icon appears. Touches are NOT locked yet.\n" +
                            "• Tap the green lock icon → touches are locked (icon turns red).\n" +
                            "• Touch and hold the red lock icon for about 1 second → unlock. A single tap does nothing. If PIN is ON, enter your PIN. If PIN is OFF, it unlocks directly.\n" +
                            "• Drag the lock icon to move it anywhere on the screen. Its position is saved.\n" +
                            "• Lock any screen (no call needed): tap 'Lock any screen', then tap the green icon to lock. Touch and hold the red icon to unlock.\n\n" +
                            "Hidden gestures while locked (2-finger hold 1 second anywhere, 5 taps in the top-left corner, or Volume Down 3 times):\n" +
                            "• With PIN ON they open the PIN pad.\n" +
                            "• With PIN OFF they unlock directly.\n\n" +
                            "You can also use 'Lock now' / 'Unlock' in the CallGuard notification.",
                        fontSize = 13.sp,
                        lineHeight = 19.sp,
                        color = Color(0xFFCBD5E1)
                    )
                    Spacer(Modifier.height(12.dp))
                    val canLockNow = remember(resumeTick) {
                        ProtectionController.isCallActive() && !ProtectionController.isLocked()
                    }
                    if (canLockNow) {
                        OutlinedButton(
                            onClick = {
                                if (ProtectionController.lockNow(ctx)) {
                                    Toast.makeText(
                                        ctx,
                                        "Touches locked for this call",
                                        Toast.LENGTH_SHORT
                                    ).show()
                                }
                            },
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Icon(Icons.Filled.Lock, null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Lock touches now (call)")
                        }
                    }
                }
            }

            Card(colors = CardDefaults.cardColors(containerColor = CARD), shape = RoundedCornerShape(16.dp)) {
                Row(Modifier.padding(14.dp)) {
                    Icon(Icons.Filled.Info, null, tint = MUTED, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(10.dp))
                    Text(
                        "Limitation: a regular Android app cannot block system-level buttons " +
                            "(status bar, power button). While locked it blocks all taps on the call " +
                            "screen and over apps.",
                        fontSize = 12.sp,
                        lineHeight = 17.sp,
                        color = MUTED
                    )
                }
            }
        }
    }

    if (verifyAction != null) {
        PinVerifyDialog(
            onDismiss = { verifyAction = null },
            onVerified = {
                val action = verifyAction
                verifyAction = null
                when (action) {
                    "disable" -> {
                        Prefs.setAutoEnabled(ctx, false)
                        onRefresh()
                    }
                    "pin_off" -> {
                        Prefs.setPinRequired(ctx, false)
                        onRefresh()
                    }
                    "change_pin" -> showPinSetup = true
                }
            }
        )
    }
}

@Composable
private fun GridTile(
    icon: ImageVector,
    label: String,
    status: String,
    statusColor: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Card(
        onClick = onClick,
        colors = CardDefaults.cardColors(containerColor = CARD),
        shape = RoundedCornerShape(16.dp),
        modifier = modifier.height(112.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Icon(icon, null, tint = statusColor, modifier = Modifier.size(28.dp))
            Spacer(Modifier.height(8.dp))
            Text(
                label,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                color = Color.White,
                textAlign = TextAlign.Center,
                maxLines = 2,
                lineHeight = 16.sp
            )
            Spacer(Modifier.height(3.dp))
            Text(
                status,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                color = statusColor,
                textAlign = TextAlign.Center,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun PinSetupCard(isChange: Boolean, onSaved: () -> Unit, onCancel: (() -> Unit)?) {
    var pin by remember { mutableStateOf("") }
    var confirm by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }

    Card(colors = CardDefaults.cardColors(containerColor = CARD), shape = RoundedCornerShape(18.dp)) {
        Column(Modifier.padding(18.dp)) {
            Text(
                if (isChange) "Change your secret PIN" else "Create your secret PIN",
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                color = Color.White
            )
            Spacer(Modifier.height(6.dp))
            Text(
                "Choose 4–6 digits. With PIN ON you will need it to unlock the screen " +
                    "during a WhatsApp call. Do not share it with your child.",
                fontSize = 13.sp,
                color = MUTED,
                lineHeight = 18.sp
            )
            Spacer(Modifier.height(14.dp))
            OutlinedTextField(
                value = pin,
                onValueChange = { pin = it.filter(Char::isDigit).take(6); error = null },
                label = { Text("New PIN (4–6 digits)") },
                visualTransformation = PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(10.dp))
            OutlinedTextField(
                value = confirm,
                onValueChange = { confirm = it.filter(Char::isDigit).take(6); error = null },
                label = { Text("Confirm PIN") },
                visualTransformation = PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            if (error != null) {
                Spacer(Modifier.height(8.dp))
                Text(error!!, color = Color(0xFFFCA5A5), fontSize = 13.sp)
            }
            Spacer(Modifier.height(14.dp))
            val ctx = LocalContext.current
            Button(
                onClick = {
                    error = when {
                        pin.length !in 4..6 -> "PIN must be 4 to 6 digits"
                        pin != confirm -> "PINs do not match"
                        isWeakPin(pin) -> "Too easy to guess — avoid 1234, 0000 or repeated/sequential digits"
                        else -> {
                            Prefs.setPin(ctx, pin)
                            onSaved()
                            null
                        }
                    }
                },
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.buttonColors(containerColor = GREEN, contentColor = Color(0xFF08251C))
            ) {
                Text("Save PIN")
            }
            if (onCancel != null) {
                Spacer(Modifier.height(4.dp))
                TextButton(onClick = onCancel, modifier = Modifier.fillMaxWidth()) {
                    Text("Cancel")
                }
            }
        }
    }
}

private fun isWeakPin(pin: String): Boolean {
    if (pin.all { it == pin.first() }) return true
    val digits = pin.map { it - '0' }
    val ascending = digits.zip(digits.drop(1)).all { (a, b) -> b == a + 1 }
    val descending = digits.zip(digits.drop(1)).all { (a, b) -> b == a - 1 }
    return ascending || descending
}

@Composable
private fun PinVerifyDialog(onDismiss: () -> Unit, onVerified: () -> Unit) {
    val ctx = LocalContext.current
    var input by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    val expectedLength = Prefs.pinLength(ctx)

    Dialog(onDismissRequest = onDismiss) {
        Card(colors = CardDefaults.cardColors(containerColor = CARD), shape = RoundedCornerShape(18.dp)) {
            Column(Modifier.padding(20.dp)) {
                Text("Confirm your PIN", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = Color.White)
                Spacer(Modifier.height(6.dp))
                Text("Enter your $expectedLength-digit PIN to continue", fontSize = 13.sp, color = MUTED)
                Spacer(Modifier.height(14.dp))
                OutlinedTextField(
                    value = input,
                    onValueChange = { input = it.filter(Char::isDigit).take(6); error = null },
                    label = { Text("PIN") },
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                if (error != null) {
                    Spacer(Modifier.height(6.dp))
                    Text(error!!, color = Color(0xFFFCA5A5), fontSize = 13.sp)
                }
                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.End, modifier = Modifier.fillMaxWidth()) {
                    TextButton(onClick = onDismiss) { Text("Cancel") }
                    Spacer(Modifier.width(8.dp))
                    Button(
                        onClick = {
                            if (Prefs.verifyPin(ctx, input)) onVerified()
                            else error = "Wrong PIN"
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = GREEN, contentColor = Color(0xFF08251C))
                    ) {
                        Text("Confirm")
                    }
                }
            }
        }
    }
}
