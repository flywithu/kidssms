package com.flywithu.kidssmsandunknownphoneblocker

import android.Manifest
import android.app.role.RoleManager
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.AlertDialog
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.flywithu.kidssmsandunknownphoneblocker.data.ForwardLogRepository
import com.flywithu.kidssmsandunknownphoneblocker.data.KeywordMatchMode
import com.flywithu.kidssmsandunknownphoneblocker.data.KeywordSendPolicy
import com.flywithu.kidssmsandunknownphoneblocker.data.RuleAction
import com.flywithu.kidssmsandunknownphoneblocker.data.SettingsRepository
import com.flywithu.kidssmsandunknownphoneblocker.data.AppSettings
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        setContent {
            MaterialTheme {
                val context = LocalContext.current
                val repository = remember { SettingsRepository(context) }
                val logRepository = remember { ForwardLogRepository(context) }
                var settings by remember { mutableStateOf(repository.load()) }
                var logs by remember { mutableStateOf(logRepository.loadLogs()) }
                var message by remember { mutableStateOf("") }
                var showLogScreen by remember { mutableStateOf(false) }
                var showEmailSettings by remember { mutableStateOf(false) }

                val permissionLauncher = rememberLauncherForActivityResult(
                    contract = ActivityResultContracts.RequestMultiplePermissions(),
                    onResult = { result ->
                        val granted = result.values.all { it }
                        message = if (granted) {
                            "Permissions granted"
                        } else {
                            "Please grant SMS permissions"
                        }
                    },
                )

                val contactsPermissionLauncher = rememberLauncherForActivityResult(
                    contract = ActivityResultContracts.RequestPermission(),
                    onResult = { granted ->
                        if (granted) {
                            if (isCallScreeningRoleGranted()) {
                                settings = settings.copy(blockUnknownCallsEnabled = true)
                                message = "Unknown caller blocking enabled"
                            }
                        } else {
                            settings = settings.copy(blockUnknownCallsEnabled = false)
                            message = "Contacts permission is required for call blocking"
                        }
                    },
                )

                val roleRequestLauncher = rememberLauncherForActivityResult(
                    contract = ActivityResultContracts.StartActivityForResult(),
                    onResult = {
                        if (isCallScreeningRoleGranted() && hasContactsPermission()) {
                            settings = settings.copy(blockUnknownCallsEnabled = true)
                            message = "Unknown caller blocking enabled"
                        } else {
                            settings = settings.copy(blockUnknownCallsEnabled = false)
                            message = "Set this app as call screening app to enable blocking"
                        }
                    },
                )

                val hasPermissions = hasSmsPermissions()
                val hasContactsPermission = hasContactsPermission()
                val hasCallScreeningRole = isCallScreeningRoleGranted()

                if (showLogScreen) {
                    Column(modifier = Modifier.fillMaxSize().padding(16.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(text = "SMS Forwarder", style = MaterialTheme.typography.titleLarge)
                            Button(onClick = { showLogScreen = false }) {
                                Text("Settings")
                            }
                        }

                        Spacer(modifier = Modifier.padding(top = 8.dp))

                        Button(
                            onClick = { logs = logRepository.loadLogs() },
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text("Refresh Logs")
                        }

                        Button(
                            onClick = {
                                logRepository.clear()
                                logs = emptyList()
                            },
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text("Clear Logs")
                        }

                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            items(logs) { log ->
                                Card(modifier = Modifier.fillMaxWidth()) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(12.dp),
                                        verticalArrangement = Arrangement.spacedBy(4.dp),
                                    ) {
                                        Text("Time: ${formatTime(log.timestamp)}")
                                        Text("From: ${log.sender}")
                                        Text("Preview: ${log.preview}")
                                        Text("Decision: ${log.decision}")
                                        Text("SMS: ${log.smsResult}, Email: ${log.emailResult}")
                                    }
                                }
                            }
                        }
                    }
                    return@MaterialTheme
                }

                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(text = "SMS Forwarder", style = MaterialTheme.typography.titleLarge)
                        Button(onClick = { showLogScreen = true }) {
                            Text("Logs")
                        }
                    }

                    Text(text = "Forwarding Settings", style = MaterialTheme.typography.titleMedium)

                    if (!hasPermissions) {
                        Button(onClick = {
                            permissionLauncher.launch(
                                arrayOf(
                                    Manifest.permission.RECEIVE_SMS,
                                    Manifest.permission.RECEIVE_MMS,
                                    Manifest.permission.READ_SMS,
                                    Manifest.permission.SEND_SMS,
                                    Manifest.permission.ACCESS_COARSE_LOCATION,
                                    Manifest.permission.ACCESS_FINE_LOCATION,
                                )
                            )
                        }) {
                            Text("Grant Messaging Permissions")
                        }
                    }

                    OutlinedTextField(
                        value = settings.forwardingPhone,
                        onValueChange = { settings = settings.copy(forwardingPhone = it) },
                        label = { Text("Forward To Phone") },
                        modifier = Modifier.fillMaxWidth(),
                    )

                    OutlinedTextField(
                        value = settings.forwardEmail,
                        onValueChange = { settings = settings.copy(forwardEmail = it) },
                        label = { Text("Forward To Email") },
                        modifier = Modifier.fillMaxWidth(),
                    )

                    Button(
                        onClick = { showEmailSettings = true },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text("Configure SMTP Settings")
                    }

                    if (showEmailSettings) {
                        SmtpSettingsDialog(
                            settings = settings,
                            onDismiss = { showEmailSettings = false },
                            onSave = { newSettings -> settings = newSettings }
                        )
                    }

                    Spacer(modifier = Modifier.padding(top = 4.dp))
                    Text(text = "Keyword Rules", style = MaterialTheme.typography.titleMedium)

                    OutlinedTextField(
                        value = settings.keywordsCsv,
                        onValueChange = { settings = settings.copy(keywordsCsv = it) },
                        label = { Text("Keywords (comma separated)") },
                        modifier = Modifier.fillMaxWidth(),
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("Match mode")
                        Text(
                            text = settings.keywordMatchMode,
                            modifier = Modifier.clickable {
                                settings = settings.copy(
                                    keywordMatchMode = if (settings.keywordMatchMode == KeywordMatchMode.CONTAINS.name) {
                                        KeywordMatchMode.REGEX.name
                                    } else {
                                        KeywordMatchMode.CONTAINS.name
                                    }
                                )
                            }
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(stringResource(R.string.keyword_send_policy))
                        Text(
                            text = when (settings.parsedKeywordSendPolicy()) {
                                KeywordSendPolicy.SEND_WHEN_MATCHED -> stringResource(R.string.policy_send_when_matched)
                                KeywordSendPolicy.SEND_WHEN_UNMATCHED -> stringResource(R.string.policy_send_when_unmatched)
                            },
                            modifier = Modifier.clickable {
                                val nextPolicy = when (settings.parsedKeywordSendPolicy()) {
                                    KeywordSendPolicy.SEND_WHEN_MATCHED -> KeywordSendPolicy.SEND_WHEN_UNMATCHED
                                    KeywordSendPolicy.SEND_WHEN_UNMATCHED -> KeywordSendPolicy.SEND_WHEN_MATCHED
                                }
                                settings = settings.withKeywordSendPolicy(nextPolicy)
                            }
                        )
                    }

                    Text(
                        text = stringResource(R.string.keyword_send_policy_hint),
                        style = MaterialTheme.typography.bodySmall,
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("Forwarding enabled")
                        Switch(
                            checked = settings.forwardingEnabled,
                            onCheckedChange = {
                                settings = settings.copy(forwardingEnabled = it)
                            },
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("Block unknown calls")
                        Switch(
                            checked = settings.blockUnknownCallsEnabled,
                            onCheckedChange = { enabled ->
                                if (!enabled) {
                                    settings = settings.copy(blockUnknownCallsEnabled = false)
                                    return@Switch
                                }

                                if (!hasContactsPermission) {
                                    contactsPermissionLauncher.launch(Manifest.permission.READ_CONTACTS)
                                    return@Switch
                                }

                                if (!hasCallScreeningRole) {
                                    val roleIntent = createCallScreeningRoleIntent()
                                    if (roleIntent != null) {
                                        roleRequestLauncher.launch(roleIntent)
                                    } else {
                                        message = "Call screening role is not available on this device"
                                    }
                                    return@Switch
                                }

                                settings = settings.copy(blockUnknownCallsEnabled = true)
                                message = "Unknown caller blocking enabled"
                            },
                        )
                    }

                    if (settings.blockUnknownCallsEnabled && (!hasContactsPermission || !hasCallScreeningRole)) {
                        Text("Unknown caller blocking needs Contacts permission and call screening role")
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("Send boot confirmation SMS")
                        Switch(
                            checked = settings.sendBootConfirmationSms,
                            onCheckedChange = {
                                settings = settings.copy(sendBootConfirmationSms = it)
                            },
                        )
                    }

                    Button(
                        onClick = {
                            repository.save(settings)
                            message = "Settings saved"
                            logs = logRepository.loadLogs()
                        },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text("Save")
                    }

                    if (message.isNotBlank()) {
                        Text(text = message)
                    }
                }
            }
        }
    }

    private fun formatTime(timestamp: Long): String {
        val formatter = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault())
        return formatter.format(Date(timestamp))
    }

    private fun hasSmsPermissions(): Boolean {
        val receivePermission = ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.RECEIVE_SMS,
        ) == PackageManager.PERMISSION_GRANTED

        val sendPermission = ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.SEND_SMS,
        ) == PackageManager.PERMISSION_GRANTED

        val readPermission = ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.READ_SMS,
        ) == PackageManager.PERMISSION_GRANTED

        val coarseLocation = ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.ACCESS_COARSE_LOCATION,
        ) == PackageManager.PERMISSION_GRANTED

        val fineLocation = ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.ACCESS_FINE_LOCATION,
        ) == PackageManager.PERMISSION_GRANTED

        return receivePermission && sendPermission && readPermission && (coarseLocation || fineLocation)
    }

    private fun hasContactsPermission(): Boolean {
        return ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.READ_CONTACTS,
        ) == PackageManager.PERMISSION_GRANTED
    }

    private fun isCallScreeningRoleGranted(): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
            return false
        }

        val roleManager = getSystemService(ROLE_SERVICE) as? RoleManager ?: return false
        return roleManager.isRoleHeld(RoleManager.ROLE_CALL_SCREENING)
    }

    private fun createCallScreeningRoleIntent(): Intent? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
            return null
        }

        val roleManager = getSystemService(ROLE_SERVICE) as? RoleManager ?: return null
        if (!roleManager.isRoleAvailable(RoleManager.ROLE_CALL_SCREENING)) {
            return null
        }

        return roleManager.createRequestRoleIntent(RoleManager.ROLE_CALL_SCREENING)
    }
}

@Composable
private fun SmtpSettingsDialog(
    settings: AppSettings,
    onDismiss: () -> Unit,
    onSave: (AppSettings) -> Unit,
) {
    var smtpHost by remember { mutableStateOf(settings.smtpHost) }
    var smtpPort by remember { mutableStateOf(settings.smtpPort.toString()) }
    var smtpUsername by remember { mutableStateOf(settings.smtpUsername) }
    var smtpPassword by remember { mutableStateOf(settings.smtpPassword) }
    var useStartTls by remember { mutableStateOf(settings.smtpUseStartTls) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("SMTP Settings") },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                OutlinedTextField(
                    value = smtpHost,
                    onValueChange = { smtpHost = it },
                    label = { Text("SMTP Host") },
                    modifier = Modifier.fillMaxWidth(),
                )

                OutlinedTextField(
                    value = smtpPort,
                    onValueChange = { smtpPort = it },
                    label = { Text("SMTP Port") },
                    modifier = Modifier.fillMaxWidth(),
                )

                OutlinedTextField(
                    value = smtpUsername,
                    onValueChange = { smtpUsername = it },
                    label = { Text("SMTP Username") },
                    modifier = Modifier.fillMaxWidth(),
                )

                OutlinedTextField(
                    value = smtpPassword,
                    onValueChange = { smtpPassword = it },
                    label = { Text("SMTP Password") },
                    modifier = Modifier.fillMaxWidth(),
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Use STARTTLS")
                    Switch(
                        checked = useStartTls,
                        onCheckedChange = { useStartTls = it },
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val port = smtpPort.toIntOrNull() ?: 587
                    val newSettings = settings.copy(
                        smtpHost = smtpHost,
                        smtpPort = port,
                        smtpUsername = smtpUsername,
                        smtpPassword = smtpPassword,
                        smtpUseStartTls = useStartTls,
                    )
                    onSave(newSettings)
                    onDismiss()
                },
            ) {
                Text("Save")
            }
        },
        dismissButton = {
            Button(onClick = onDismiss) {
                Text("Cancel")
            }
        },
    )
}

