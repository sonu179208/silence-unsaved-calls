package com.silenceunsaved

import android.Manifest
import android.app.role.RoleManager
import android.content.Intent
import android.content.SharedPreferences
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.view.LayoutInflater
import android.view.View
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.widget.SwitchCompat
import androidx.core.content.ContextCompat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class MainActivity : AppCompatActivity() {

    private lateinit var prefs: AppPrefs
    private var roleManager: RoleManager? = null

    private lateinit var statusCard: View
    private lateinit var statusTitle: TextView
    private lateinit var statusSubtitle: TextView
    private lateinit var silencedCountText: TextView

    private lateinit var enableSwitch: SwitchCompat
    private lateinit var hiddenSwitch: SwitchCompat

    private lateinit var contactsStatusBadge: TextView
    private lateinit var contactsButton: Button

    private lateinit var roleStatusBadge: TextView
    private lateinit var roleButton: Button
    private lateinit var openDefaultAppsButton: Button

    private lateinit var fallbackSection: View
    private lateinit var fallbackSwitch: SwitchCompat
    private lateinit var fallbackSetupContainer: View
    private lateinit var phonePermsBadge: TextView
    private lateinit var phonePermsButton: Button
    private lateinit var dndStatusBadge: TextView
    private lateinit var dndButton: Button

    private lateinit var clearLogsButton: TextView
    private lateinit var emptyLogText: TextView
    private lateinit var logsContainer: LinearLayout

    private var contactsRequestedOnce = false
    private var phonePermsRequestedOnce = false

    private val requestContactsLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            if (!granted && !shouldShowRequestPermissionRationale(Manifest.permission.READ_CONTACTS)) {
                Toast.makeText(
                    this,
                    getString(R.string.contacts_open_settings_hint),
                    Toast.LENGTH_LONG
                ).show()
            }
            refreshUi()
        }

    private val requestPhonePermsLauncher =
        registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { results ->
            val allGranted = results.values.all { it }
            if (!allGranted) {
                val canAskAgain = shouldShowRequestPermissionRationale(Manifest.permission.READ_PHONE_STATE) ||
                    shouldShowRequestPermissionRationale(Manifest.permission.READ_CALL_LOG)
                if (!canAskAgain) {
                    Toast.makeText(
                        this,
                        getString(R.string.contacts_open_settings_hint),
                        Toast.LENGTH_LONG
                    ).show()
                }
            }
            refreshUi()
        }

    private val requestRoleLauncher =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) {
            refreshUi()
            if (!RingerController.hasCallScreeningRole(this)) {
                showRoleFallbackDialog()
            }
        }

    private val prefListener = SharedPreferences.OnSharedPreferenceChangeListener { _, _ ->
        runOnUiThread { refreshUi() }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        prefs = AppPrefs(this)
        roleManager = getSystemService(RoleManager::class.java)

        bindViews()
        setupListeners()
        refreshUi()
    }

    override fun onResume() {
        super.onResume()
        prefs.registerChangeListener(prefListener)
        refreshUi()
    }

    override fun onPause() {
        prefs.unregisterChangeListener(prefListener)
        super.onPause()
    }

    private fun bindViews() {
        statusCard = findViewById(R.id.statusCard)
        statusTitle = findViewById(R.id.statusTitle)
        statusSubtitle = findViewById(R.id.statusSubtitle)
        silencedCountText = findViewById(R.id.silencedCountText)

        enableSwitch = findViewById(R.id.enableSwitch)
        hiddenSwitch = findViewById(R.id.hiddenSwitch)

        contactsStatusBadge = findViewById(R.id.contactsStatusBadge)
        contactsButton = findViewById(R.id.contactsButton)

        roleStatusBadge = findViewById(R.id.roleStatusBadge)
        roleButton = findViewById(R.id.roleButton)
        openDefaultAppsButton = findViewById(R.id.openDefaultAppsButton)

        fallbackSection = findViewById(R.id.fallbackSection)
        fallbackSwitch = findViewById(R.id.fallbackSwitch)
        fallbackSetupContainer = findViewById(R.id.fallbackSetupContainer)
        phonePermsBadge = findViewById(R.id.phonePermsBadge)
        phonePermsButton = findViewById(R.id.phonePermsButton)
        dndStatusBadge = findViewById(R.id.dndStatusBadge)
        dndButton = findViewById(R.id.dndButton)

        clearLogsButton = findViewById(R.id.clearLogsButton)
        emptyLogText = findViewById(R.id.emptyLogText)
        logsContainer = findViewById(R.id.logsContainer)
    }

    private fun setupListeners() {
        enableSwitch.setOnCheckedChangeListener { _, isChecked ->
            if (prefs.isServiceEnabled != isChecked) {
                prefs.isServiceEnabled = isChecked
                refreshUi()
            }
        }

        hiddenSwitch.setOnCheckedChangeListener { _, isChecked ->
            if (prefs.silenceHiddenNumbers != isChecked) {
                prefs.silenceHiddenNumbers = isChecked
            }
        }

        contactsButton.setOnClickListener {
            if (ContactLookupHelper.hasContactsPermission(this)) {
                return@setOnClickListener
            }
            if (contactsRequestedOnce && !shouldShowRequestPermissionRationale(Manifest.permission.READ_CONTACTS)) {
                openAppSettings()
            } else {
                contactsRequestedOnce = true
                requestContactsLauncher.launch(Manifest.permission.READ_CONTACTS)
            }
        }

        roleButton.setOnClickListener {
            requestCallScreeningRole()
        }

        openDefaultAppsButton.setOnClickListener {
            openDefaultAppsSettings()
        }

        fallbackSwitch.setOnCheckedChangeListener { _, isChecked ->
            if (prefs.fallbackModeEnabled != isChecked) {
                prefs.fallbackModeEnabled = isChecked
                refreshUi()
            }
        }

        phonePermsButton.setOnClickListener {
            if (RingerController.hasFallbackPhonePermissions(this)) {
                return@setOnClickListener
            }
            val canAsk = !phonePermsRequestedOnce ||
                shouldShowRequestPermissionRationale(Manifest.permission.READ_PHONE_STATE) ||
                shouldShowRequestPermissionRationale(Manifest.permission.READ_CALL_LOG)
            if (!canAsk) {
                openAppSettings()
            } else {
                phonePermsRequestedOnce = true
                requestPhonePermsLauncher.launch(
                    arrayOf(
                        Manifest.permission.READ_PHONE_STATE,
                        Manifest.permission.READ_CALL_LOG
                    )
                )
            }
        }

        dndButton.setOnClickListener {
            openDndSettings()
        }

        clearLogsButton.setOnClickListener {
            prefs.clearLogs()
            refreshUi()
        }
    }

    private fun requestCallScreeningRole() {
        val manager = roleManager
        if (manager != null && manager.isRoleAvailable(RoleManager.ROLE_CALL_SCREENING)) {
            if (manager.isRoleHeld(RoleManager.ROLE_CALL_SCREENING)) {
                refreshUi()
                return
            }
            val launched = runCatching {
                val intent = manager.createRequestRoleIntent(RoleManager.ROLE_CALL_SCREENING)
                requestRoleLauncher.launch(intent)
            }.isSuccess
            if (!launched) {
                showRoleFallbackDialog()
            }
        } else {
            showRoleFallbackDialog()
        }
    }

    private fun showRoleFallbackDialog() {
        AlertDialog.Builder(this)
            .setTitle(R.string.role_dialog_title)
            .setMessage(R.string.role_dialog_message)
            .setPositiveButton(R.string.role_dialog_open_default) { _, _ ->
                openDefaultAppsSettings()
            }
            .setNeutralButton(R.string.role_dialog_use_fallback) { _, _ ->
                prefs.fallbackModeEnabled = true
                refreshUi()
            }
            .setNegativeButton(R.string.role_dialog_cancel, null)
            .show()
    }

    private fun openDefaultAppsSettings() {
        val intents = listOf(
            Intent(Settings.ACTION_MANAGE_DEFAULT_APPS_SETTINGS),
            Intent(Settings.ACTION_SETTINGS)
        )
        for (intent in intents) {
            if (runCatching { startActivity(intent) }.isSuccess) {
                Toast.makeText(this, getString(R.string.role_fallback_hint), Toast.LENGTH_LONG).show()
                return
            }
        }
        Toast.makeText(this, getString(R.string.settings_open_error), Toast.LENGTH_LONG).show()
    }

    private fun openDndSettings() {
        val intents = listOf(
            Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS),
            Intent(Settings.ACTION_SETTINGS)
        )
        for (intent in intents) {
            if (runCatching { startActivity(intent) }.isSuccess) {
                return
            }
        }
        Toast.makeText(this, getString(R.string.settings_open_error), Toast.LENGTH_LONG).show()
    }

    private fun openAppSettings() {
        val intent = Intent(
            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
            Uri.fromParts("package", packageName, null)
        )
        runCatching { startActivity(intent) }
    }

    private fun refreshUi() {
        val hasContacts = ContactLookupHelper.hasContactsPermission(this)
        val hasRole = RingerController.hasCallScreeningRole(this)
        val hasPhonePerms = RingerController.hasFallbackPhonePermissions(this)
        val hasDnd = RingerController.hasDndPolicyAccess(this)
        val fallbackOn = prefs.fallbackModeEnabled
        val fallbackReady = fallbackOn && hasPhonePerms && hasDnd
        val isEnabled = prefs.isServiceEnabled

        enableSwitch.isChecked = isEnabled
        hiddenSwitch.isChecked = prefs.silenceHiddenNumbers
        fallbackSwitch.isChecked = fallbackOn

        silencedCountText.text = getString(R.string.silenced_count_format, prefs.silencedCount)

        when {
            !isEnabled -> {
                statusCard.setBackgroundResource(R.drawable.bg_status_paused)
                statusTitle.text = getString(R.string.status_paused)
                statusSubtitle.text = getString(R.string.status_paused_subtitle)
            }
            hasContacts && hasRole -> {
                statusCard.setBackgroundResource(R.drawable.bg_status_active)
                statusTitle.text = getString(R.string.status_active)
                statusSubtitle.text = getString(R.string.status_active_subtitle)
            }
            hasContacts && fallbackReady -> {
                statusCard.setBackgroundResource(R.drawable.bg_status_active)
                statusTitle.text = getString(R.string.status_active_fallback)
                statusSubtitle.text = getString(R.string.status_active_fallback_subtitle)
            }
            else -> {
                statusCard.setBackgroundResource(R.drawable.bg_status_warning)
                statusTitle.text = getString(R.string.status_setup_needed)
                statusSubtitle.text = when {
                    !hasContacts && !hasRole && !fallbackReady -> getString(R.string.status_missing_both)
                    !hasContacts -> getString(R.string.status_missing_contacts)
                    else -> getString(R.string.status_missing_role)
                }
            }
        }

        updateBadgeAndButton(hasContacts, contactsStatusBadge, contactsButton, grantedRes = R.string.badge_granted)
        updateBadgeAndButton(hasRole, roleStatusBadge, roleButton, grantedRes = R.string.badge_active)
        openDefaultAppsButton.visibility = if (hasRole) View.GONE else View.VISIBLE

        fallbackSection.visibility = if (hasRole) View.GONE else View.VISIBLE
        fallbackSetupContainer.visibility = if (!hasRole && fallbackOn) View.VISIBLE else View.GONE
        updateBadgeAndButton(hasPhonePerms, phonePermsBadge, phonePermsButton, grantedRes = R.string.badge_granted)
        updateBadgeAndButton(hasDnd, dndStatusBadge, dndButton, grantedRes = R.string.badge_granted)

        renderRecentCalls(prefs.getRecentCalls())
    }

    private fun updateBadgeAndButton(
        granted: Boolean,
        badge: TextView,
        button: Button,
        grantedRes: Int
    ) {
        if (granted) {
            badge.text = getString(grantedRes)
            badge.setBackgroundResource(R.drawable.bg_badge_green)
            badge.setTextColor(ContextCompat.getColor(this, R.color.green_text))
            button.visibility = View.GONE
        } else {
            badge.text = getString(R.string.badge_required)
            badge.setBackgroundResource(R.drawable.bg_badge_amber)
            badge.setTextColor(ContextCompat.getColor(this, R.color.amber_text))
            button.visibility = View.VISIBLE
        }
    }

    private fun renderRecentCalls(entries: List<ScreenedCallEntry>) {
        logsContainer.removeAllViews()
        if (entries.isEmpty()) {
            emptyLogText.visibility = View.VISIBLE
            clearLogsButton.visibility = View.GONE
            return
        }

        emptyLogText.visibility = View.GONE
        clearLogsButton.visibility = View.VISIBLE

        val inflater = LayoutInflater.from(this)
        val formatter = SimpleDateFormat("dd MMM, hh:mm a", Locale.getDefault())

        entries.forEachIndexed { index, entry ->
            val itemView = inflater.inflate(R.layout.item_screened_call, logsContainer, false)
            val numberText = itemView.findViewById<TextView>(R.id.callNumberText)
            val timeText = itemView.findViewById<TextView>(R.id.callTimeText)
            val actionBadge = itemView.findViewById<TextView>(R.id.callActionBadge)
            val divider = itemView.findViewById<View>(R.id.callDivider)

            numberText.text = entry.numberLabel
            timeText.text = formatter.format(Date(entry.timestampMs))

            if (entry.silenced) {
                actionBadge.text = getString(R.string.log_silenced)
                actionBadge.setBackgroundResource(R.drawable.bg_badge_red)
                actionBadge.setTextColor(ContextCompat.getColor(this, R.color.red_text))
            } else {
                actionBadge.text = reasonText(entry.reason)
                actionBadge.setBackgroundResource(R.drawable.bg_badge_green)
                actionBadge.setTextColor(ContextCompat.getColor(this, R.color.green_text))
            }

            divider.visibility = if (index == entries.lastIndex) View.GONE else View.VISIBLE
            logsContainer.addView(itemView)
        }
    }

    private fun reasonText(reason: ScreenReason): String {
        return when (reason) {
            ScreenReason.SAVED_CONTACT -> getString(R.string.log_allowed_saved)
            ScreenReason.DISABLED -> getString(R.string.log_allowed_paused)
            ScreenReason.NO_CONTACTS_PERMISSION -> getString(R.string.log_allowed_no_perm)
            ScreenReason.HIDDEN_NUMBER_ALLOWED -> getString(R.string.log_allowed_hidden)
            else -> getString(R.string.log_allowed)
        }
    }
}
