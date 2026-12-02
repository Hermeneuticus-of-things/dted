package com.dted.android

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import android.view.inputmethod.InputMethodManager
import android.widget.Toast
import androidx.core.content.ContextCompat

/**
 * Compatibilitate universală Android (API 26–37, AOSP / Pixel / Samsung One UI / Xiaomi HyperOS /
 * vivo OriginOS / OPPO-OnePlus ColorOS / Huawei-Honor MagicOS / Motorola) pentru:
 * - detectarea în timp real dacă Tastatura D&Ted este activată și setată ca tastatură implicită (default);
 * - deschiderea sigură (cu fallback) a setărilor sistemului Android fără crash-uri OEM;
 * - ghidaj contextual specific producătorului și verificare optimizare baterie.
 */
object ImeSetupHelper {

    const val IME_PACKAGE = "com.dted.android"
    const val IME_CLASS_FULL = "com.dted.android.DtedInputMethodService"
    const val IME_ID_SHORT = "com.dted.android/.DtedInputMethodService"
    const val IME_ID_FULL = "com.dted.android/com.dted.android.DtedInputMethodService"

    enum class SetupStep {
        ENABLE_IME,
        PICK_DEFAULT_IME,
        GRANT_MIC,
        DOWNLOAD_MODEL,
        READY,
    }

    data class SetupStatus(
        val imeEnabled: Boolean,
        val imeDefault: Boolean,
        val micGranted: Boolean,
        val modelReady: Boolean,
        val batteryUnrestricted: Boolean,
    ) {
        val nextStep: SetupStep
            get() = computeNextStep(imeEnabled, imeDefault, micGranted, modelReady)

        val isFullyReady: Boolean
            get() = nextStep == SetupStep.READY
    }

    data class OemProfile(
        val vendorName: String,
        val romFamily: String,
        val keyboardSettingsPath: String,
        val backgroundTip: String,
    )

    fun computeNextStep(
        imeEnabled: Boolean,
        imeDefault: Boolean,
        micGranted: Boolean,
        modelReady: Boolean,
    ): SetupStep = when {
        !imeEnabled -> SetupStep.ENABLE_IME
        !imeDefault -> SetupStep.PICK_DEFAULT_IME
        !micGranted -> SetupStep.GRANT_MIC
        !modelReady -> SetupStep.DOWNLOAD_MODEL
        else -> SetupStep.READY
    }

    /** Verifică dacă un token component (`pkg/.Cls` sau `pkg/pkg.Cls`) corespunde serviciului IME D&Ted. */
    fun matchesComponentToken(
        token: String?,
        packageName: String = IME_PACKAGE,
        serviceClass: String = IME_CLASS_FULL,
    ): Boolean {
        val clean = token?.trim().orEmpty()
        if (clean.isEmpty()) return false
        val slash = clean.indexOf('/')
        if (slash <= 0 || slash == clean.lastIndex) return false
        val pkg = clean.substring(0, slash)
        val rawCls = clean.substring(slash + 1)
        if (pkg != packageName) return false
        val resolvedCls = if (rawCls.startsWith(".")) "$pkg$rawCls" else rawCls
        return resolvedCls == serviceClass
    }

    /** Verifică dacă componenta D&Ted apare în valoarea Settings.Secure.ENABLED_INPUT_METHODS. */
    fun isComponentInEnabledList(
        enabledRaw: String?,
        packageName: String = IME_PACKAGE,
        serviceClass: String = IME_CLASS_FULL,
    ): Boolean {
        if (enabledRaw.isNullOrBlank()) return false
        return enabledRaw.split(':').any { entry ->
            val componentToken = entry.substringBefore(';').trim()
            matchesComponentToken(componentToken, packageName, serviceClass)
        }
    }

    /** Verifică dacă componenta D&Ted este valoarea Settings.Secure.DEFAULT_INPUT_METHOD. */
    fun isComponentDefault(
        defaultRaw: String?,
        packageName: String = IME_PACKAGE,
        serviceClass: String = IME_CLASS_FULL,
    ): Boolean = matchesComponentToken(defaultRaw, packageName, serviceClass)

    /** Mapează locale/languageTag din subtipul Android IME către codul intern (ro / fr / en). */
    fun subtypeLocaleToLangCode(localeOrTag: String?): String {
        val norm = localeOrTag.orEmpty().trim().lowercase().replace('-', '_')
        return when {
            norm.startsWith("fr") -> "fr"
            norm.startsWith("en") -> "en"
            else -> "ro"
        }
    }

    /** Detectează producătorul Android și returnează traseul real al setărilor de tastatură + baterie. */
    fun oemGuidanceFor(manufacturer: String?, brand: String? = null): OemProfile {
        val m = "${manufacturer.orEmpty()} ${brand.orEmpty()}".lowercase()
        return when {
            "samsung" in m -> OemProfile(
                vendorName = "Samsung",
                romFamily = "One UI",
                keyboardSettingsPath = "Setări → Administrare generală → Listă de tastaturi și tastatură implicită",
                backgroundTip = "În Baterie → D&Ted alege «Nerestricționată» ca One UI să nu închidă motorul vocal.",
            )
            "xiaomi" in m || "redmi" in m || "poco" in m -> OemProfile(
                vendorName = "Xiaomi",
                romFamily = "HyperOS / MIUI",
                keyboardSettingsPath = "Setări → Setări suplimentare → Limbi și introducere → Gestionare tastaturi",
                backgroundTip = "În Informații aplicație → Economisire baterie alege «Fără restricții» și activează Pornire automată.",
            )
            "vivo" in m || "iqoo" in m -> OemProfile(
                vendorName = "vivo",
                romFamily = "OriginOS / FuntouchOS",
                keyboardSettingsPath = "Setări → Sistem → Limbă și introducere → Tastatură pe ecran",
                backgroundTip = "În Baterie / Consum fundal pentru D&Ted permite execuția nerestricționată în fundal.",
            )
            "oppo" in m || "oneplus" in m || "realme" in m -> OemProfile(
                vendorName = "OPPO / OnePlus",
                romFamily = "ColorOS / OxygenOS",
                keyboardSettingsPath = "Setări → Setări sistem → Tastatură și metodă de introducere",
                backgroundTip = "În Utilizare baterie → D&Ted activează «Permite activitate în fundal».",
            )
            "huawei" in m || "honor" in m -> OemProfile(
                vendorName = "Huawei / Honor",
                romFamily = "EMUI / MagicOS",
                keyboardSettingsPath = "Setări → Sistem și actualizări → Limbă și introducere",
                backgroundTip = "În Lansare aplicații → D&Ted dezactivează gestionarea automată.",
            )
            "google" in m -> OemProfile(
                vendorName = "Google Pixel",
                romFamily = "Android Stock",
                keyboardSettingsPath = "Setări → Sistem → Tastatură → Tastatură pe ecran",
                backgroundTip = "În Informații aplicație → Utilizare baterie aplicație alege «Nerestricționată».",
            )
            "motorola" in m -> OemProfile(
                vendorName = "Motorola",
                romFamily = "Hello UI / My UX",
                keyboardSettingsPath = "Setări → Sistem → Limbi și introducere → Tastatură pe ecran",
                backgroundTip = "În Baterie aplicație alege «Nerestricționată» pentru răspuns instant la dictare.",
            )
            else -> OemProfile(
                vendorName = manufacturer?.takeIf { it.isNotBlank() } ?: "Android",
                romFamily = "Android ${Build.VERSION.RELEASE}",
                keyboardSettingsPath = "Setări → Sistem → Limbă și introducere → Tastatură pe ecran",
                backgroundTip = "Pentru stabilitate maximă, exclude D&Ted din optimizarea bateriei.",
            )
        }
    }

    fun currentOemProfile(): OemProfile = oemGuidanceFor(Build.MANUFACTURER, Build.BRAND)

    fun isImeEnabled(context: Context): Boolean {
        val imm = context.getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
        val pkg = context.packageName
        if (imm != null) {
            try {
                val found = imm.enabledInputMethodList.any { info ->
                    info.packageName == pkg && info.serviceName == IME_CLASS_FULL
                }
                if (found) return true
            } catch (_: Exception) {
            }
        }
        return try {
            val raw = Settings.Secure.getString(context.contentResolver, Settings.Secure.ENABLED_INPUT_METHODS)
            isComponentInEnabledList(raw, pkg, IME_CLASS_FULL)
        } catch (_: Exception) {
            false
        }
    }

    fun isImeDefault(context: Context): Boolean {
        val pkg = context.packageName
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            val imm = context.getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
            try {
                val cur = imm?.currentInputMethodInfo
                if (cur != null) {
                    return cur.packageName == pkg && cur.serviceName == IME_CLASS_FULL
                }
            } catch (_: Exception) {
            }
        }
        return try {
            val raw = Settings.Secure.getString(context.contentResolver, Settings.Secure.DEFAULT_INPUT_METHOD)
            isComponentDefault(raw, pkg, IME_CLASS_FULL)
        } catch (_: Exception) {
            false
        }
    }

    fun isMicPermissionGranted(context: Context): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
            PackageManager.PERMISSION_GRANTED

    fun isBatteryOptimizationIgnored(context: Context): Boolean {
        val pm = context.getSystemService(Context.POWER_SERVICE) as? PowerManager ?: return false
        return try {
            pm.isIgnoringBatteryOptimizations(context.packageName)
        } catch (_: Exception) {
            false
        }
    }

    fun inspectStatus(context: Context): SetupStatus {
        val modelReady = OfflineModelManager.findAnyInstalled(
            context.filesDir,
            DtedPrefs.getActiveModelId(context),
        ) != null
        return SetupStatus(
            imeEnabled = isImeEnabled(context),
            imeDefault = isImeDefault(context),
            micGranted = isMicPermissionGranted(context),
            modelReady = modelReady,
            batteryUnrestricted = isBatteryOptimizationIgnored(context),
        )
    }

    /** Deschide setările Android de activare a tastaturilor, cu fallback sigur pe orice OEM. */
    fun openInputMethodSettings(context: Context) {
        val primary = Intent(Settings.ACTION_INPUT_METHOD_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val fallback = Intent(Settings.ACTION_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        launchSafely(context, primary, fallback, "Deschide Setări → Limbă și introducere → Activează Tastatură D&Ted.")
    }

    /**
     * Deschide selectorul sistemului Android pentru alegerea tastaturii implicite (default).
     * Dacă tastatura nu este încă activată, ghidează utilizatorul direct la Pasul 1.
     */
    fun openDefaultKeyboardPicker(context: Context): Boolean {
        if (!isImeEnabled(context)) {
            Toast.makeText(
                context,
                "Pasul 1: activează mai întâi comutatorul «Tastatură D&Ted» în setările Android.",
                Toast.LENGTH_LONG,
            ).show()
            openInputMethodSettings(context)
            return false
        }
        val imm = context.getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
        if (imm == null) {
            openInputMethodSettings(context)
            return false
        }
        return try {
            imm.showInputMethodPicker()
            true
        } catch (_: Exception) {
            openInputMethodSettings(context)
            false
        }
    }

    /** Deschide setările de limbi/subtipuri ale tastaturii D&Ted din sistemul Android. */
    fun openSubtypeSettings(context: Context) {
        val imm = context.getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
        val imeId = try {
            imm?.inputMethodList?.firstOrNull { it.packageName == context.packageName }?.id ?: IME_ID_SHORT
        } catch (_: Exception) {
            IME_ID_SHORT
        }
        val primary = Intent(Settings.ACTION_INPUT_METHOD_SUBTYPE_SETTINGS).apply {
            putExtra(Settings.EXTRA_INPUT_METHOD_ID, imeId)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val fallback = Intent(Settings.ACTION_INPUT_METHOD_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        launchSafely(context, primary, fallback, "Nu s-au putut deschide setările de limbi ale tastaturii.")
    }

    /** Deschide setările de optimizare baterie pentru a preveni oprirea tastaturii în fundal pe orice OEM. */
    fun openBatterySettings(context: Context) {
        val primary = Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val fallback = Intent(
            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
            Uri.parse("package:${context.packageName}"),
        ).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        launchSafely(context, primary, fallback, "Deschide Detalii aplicație → Baterie → Nerestricționată.")
    }

    /** Deschide pagina Android «Detalii aplicație» (permisiuni, pornire automată, setări restricționate OEM). */
    fun openAppDetailsSettings(context: Context) {
        val primary = Intent(
            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
            Uri.parse("package:${context.packageName}"),
        ).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val fallback = Intent(Settings.ACTION_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        launchSafely(context, primary, fallback, "Nu s-a putut deschide pagina Detalii aplicație.")
    }

    /** Deschide setările de Accesibilitate cu fallback sigur. */
    fun openAccessibilitySettings(context: Context) {
        val primary = Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val fallback = Intent(Settings.ACTION_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        launchSafely(context, primary, fallback, "Deschide Setări → Accesibilitate → D&Ted.")
    }

    private fun launchSafely(context: Context, primary: Intent, fallback: Intent, errorHint: String) {
        try {
            context.startActivity(primary)
        } catch (_: ActivityNotFoundException) {
            try {
                context.startActivity(fallback)
            } catch (_: Exception) {
                Toast.makeText(context, errorHint, Toast.LENGTH_LONG).show()
            }
        } catch (_: SecurityException) {
            try {
                context.startActivity(fallback)
            } catch (_: Exception) {
                Toast.makeText(context, errorHint, Toast.LENGTH_LONG).show()
            }
        }
    }
}
