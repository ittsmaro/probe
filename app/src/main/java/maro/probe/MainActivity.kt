package maro.probe

import android.app.Activity
import android.app.Dialog
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.ColorDrawable
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.text.Editable
import android.text.InputType
import android.text.TextWatcher
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.Window
import android.view.WindowManager
import android.view.inputmethod.EditorInfo
import android.widget.Button
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.ImageButton
import android.widget.TextView
import android.widget.Toast
import maro.probe.data.ApiResult
import maro.probe.data.AppPrefs
import maro.probe.data.ErrorKind
import maro.probe.data.Lang
import maro.probe.data.ProbeApi
import maro.probe.data.ProbeError
import maro.probe.data.ProbeParser
import maro.probe.data.ProbeResult
import maro.probe.data.Report
import maro.probe.data.SecretStore
import maro.probe.data.UrlCheck
import maro.probe.data.UrlRules
import maro.probe.ui.ReportBuilder
import maro.probe.ui.ResultBinder
import maro.probe.ui.Strings
import org.json.JSONObject
import java.util.Locale

class MainActivity : Activity() {

    private lateinit var prefs: AppPrefs
    private lateinit var s: Strings
    private lateinit var content: FrameLayout
    private lateinit var urlField: EditText
    private lateinit var inspectButton: Button

    private val handler = Handler(Looper.getMainLooper())
    private val api = ProbeApi()
    private var worker: Thread? = null
    private var elapsedTask: Runnable? = null
    private var loadingStartedAt = 0L

    private var lastLink: String? = null
    private var lastJson: String? = null
    private var pendingSave: String? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        prefs = AppPrefs(this)
        s = Strings.of(prefs.lang)
        setContentView(R.layout.activity_main)
        content = findViewById(R.id.content)
        urlField = findViewById(R.id.url)
        inspectButton = findViewById(R.id.inspect)

        applyDirection()
        applyInsets()
        bindChrome()

        if (savedInstanceState != null) {
            lastLink = savedInstanceState.getString(KEY_LINK)
            lastJson = savedInstanceState.getString(KEY_JSON)
        }
        val json = lastJson
        val link = lastLink
        if (json != null && link != null) {
            try {
                showResult(link, ProbeParser.parse(json), animate = false)
            } catch (e: Exception) {
                showIdle()
            }
        } else {
            showIdle()
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putString(KEY_LINK, lastLink)
        outState.putString(KEY_JSON, lastJson)
    }

    override fun onDestroy() {
        worker?.interrupt()
        elapsedTask?.let { handler.removeCallbacks(it) }
        super.onDestroy()
    }

    private fun applyDirection() {
        val direction = if (prefs.lang == Lang.AR) View.LAYOUT_DIRECTION_RTL else View.LAYOUT_DIRECTION_LTR
        window.decorView.layoutDirection = direction
        findViewById<View>(R.id.page).layoutDirection = direction
        Locale.setDefault(if (prefs.lang == Lang.AR) Locale("ar") else Locale.US)
    }

    private fun applyInsets() {
        val page = findViewById<View>(R.id.page)
        page.setOnApplyWindowInsetsListener { view, insets ->
            view.setPadding(0, insets.systemWindowInsetTop, 0, insets.systemWindowInsetBottom)
            insets
        }
    }

    private fun bindChrome() {
        findViewById<TextView>(R.id.subtitle).text = s["app.subtitle"]
        findViewById<TextView>(R.id.input_label).text = s["input.label"]
        urlField.hint = s["input.placeholder"]
        urlField.textDirection = View.TEXT_DIRECTION_LTR
        findViewById<Button>(R.id.paste).text = s["action.paste"]
        inspectButton.text = s["action.inspect"]
        findViewById<ImageButton>(R.id.settings).setOnClickListener { showSettings() }
        findViewById<Button>(R.id.paste).setOnClickListener {
            val clip = (getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager)
                .primaryClip?.getItemAt(0)?.text?.toString()
            if (!clip.isNullOrBlank()) urlField.setText(clip.trim())
        }
        inspectButton.setOnClickListener { probe() }
        urlField.setOnEditorActionListener { _, actionId, _ ->
            if (actionId == EditorInfo.IME_ACTION_GO) {
                probe()
                true
            } else {
                false
            }
        }
        urlField.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(t: CharSequence?, a: Int, b: Int, c: Int) = Unit
            override fun onTextChanged(t: CharSequence?, a: Int, b: Int, c: Int) {
                val enabled = !t.isNullOrBlank()
                inspectButton.isEnabled = enabled
                inspectButton.alpha = if (enabled) 1f else 0.4f
            }

            override fun afterTextChanged(t: Editable?) = Unit
        })
        inspectButton.isEnabled = false
        inspectButton.alpha = 0.4f
    }

    private fun swap(view: View, animate: Boolean) {
        val previous = if (content.childCount > 0) content.getChildAt(0) else null
        content.addView(
            view,
            FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT),
        )
        if (animate && previous != null) {
            view.alpha = 0f
            view.translationY = 16f * resources.displayMetrics.density
            view.animate().alpha(1f).translationY(0f).setDuration(280).start()
            previous.animate().alpha(0f).translationY(-8f * resources.displayMetrics.density)
                .setDuration(160)
                .withEndAction { content.removeView(previous) }
                .start()
        } else {
            previous?.let { content.removeView(it) }
        }
    }

    private fun showIdle() {
        stopTicker()
        val view = LayoutInflater.from(this).inflate(R.layout.view_idle, content, false)
        view.findViewById<TextView>(R.id.idle_title).text = s["idle.title"]
        view.findViewById<TextView>(R.id.idle_body).text = s["idle.body"]
        view.findViewById<TextView>(R.id.idle_note).text = s["idle.note"]
        view.findViewById<TextView>(R.id.example_label).text = s["action.example"]
        view.findViewById<TextView>(R.id.example_value).text = EXAMPLE_LINK
        view.findViewById<View>(R.id.example_row).setOnClickListener {
            urlField.setText(EXAMPLE_LINK)
            probe()
        }
        swap(view, animate = true)
    }

    private fun showLoading(link: String) {
        val view = LayoutInflater.from(this).inflate(R.layout.view_loading, content, false)
        view.findViewById<TextView>(R.id.loading_title).text = s["loading.title"]
        view.findViewById<TextView>(R.id.loading_body).text = s["loading.body"]
        view.findViewById<TextView>(R.id.slow).text = s["loading.slow"]
        view.findViewById<TextView>(R.id.loading_url).text = link
        swap(view, animate = true)
        loadingStartedAt = System.currentTimeMillis()
        val elapsed = view.findViewById<TextView>(R.id.elapsed)
        val slow = view.findViewById<View>(R.id.slow)
        val task = object : Runnable {
            override fun run() {
                val ms = System.currentTimeMillis() - loadingStartedAt
                elapsed.text = String.format(Locale.US, "%.1f", ms / 1000.0) + " " + s["loading.seconds"]
                slow.visibility = if (ms > 8000) View.VISIBLE else View.GONE
                handler.postDelayed(this, 100)
            }
        }
        elapsedTask = task
        handler.post(task)
    }

    private fun stopTicker() {
        elapsedTask?.let { handler.removeCallbacks(it) }
        elapsedTask = null
    }

    private fun showResult(link: String, result: ProbeResult, animate: Boolean) {
        stopTicker()
        val report = ReportBuilder(s).build(link, result)
        lastLink = link
        lastJson = result.rawJson

        val view = LayoutInflater.from(this).inflate(R.layout.view_result, content, false)
        val binder = ResultBinder(this, s, prefs.lang == Lang.AR) { text -> copy(text) }
        binder.bind(
            view,
            report,
            animate,
            onShowJson = { showRaw(result.rawJson) },
            onDownload = { saveJson(result.rawJson) },
        )
        view.findViewById<Button>(R.id.copy_summary).setOnClickListener { copy(binder.summaryText(report)) }
        view.findViewById<Button>(R.id.copy_link).setOnClickListener { copy(link) }
        view.findViewById<Button>(R.id.copy_json).setOnClickListener { copy(result.rawJson) }
        swap(view, animate = animate)
        urlField.setText(link)
    }

    private fun showError(error: ProbeError) {
        stopTicker()
        val view = LayoutInflater.from(this).inflate(R.layout.view_error, content, false)
        val text = errorText(error)
        view.findViewById<TextView>(R.id.err_title).text = text.first
        view.findViewById<TextView>(R.id.err_body).text = text.second
        val detail = view.findViewById<TextView>(R.id.err_detail)
        val detailText = error.detail
        if (detailText.isNullOrBlank()) {
            detail.visibility = View.GONE
        } else {
            detail.text = detailText
            detail.visibility = View.VISIBLE
        }
        view.findViewById<Button>(R.id.retry).text = s["action.retry"]
        view.findViewById<Button>(R.id.retry).setOnClickListener { probe() }
        val settings = view.findViewById<Button>(R.id.open_settings)
        if (error.kind == ErrorKind.NoKey || error.kind == ErrorKind.Unauthorized) {
            settings.visibility = View.VISIBLE
            settings.text = s["action.openSettings"]
            settings.setOnClickListener { showSettings() }
        }
        swap(view, animate = true)
    }

    private fun errorText(error: ProbeError): Pair<String, String> = when (error.kind) {
        ErrorKind.NoKey -> s["err.nokey.title"] to s["err.nokey.body"]
        ErrorKind.BadUrl -> s["err.badurl.title"] to s["err.badurl.body"]
        ErrorKind.PageLink -> s["err.page.title"] to s.format("err.page.body", error.detail ?: "")
        ErrorKind.Unauthorized -> s["err.401.title"] to s["err.401.body"]
        ErrorKind.Forbidden -> s["err.403.title"] to s["err.403.body"]
        ErrorKind.NotFound -> s["err.404.title"] to s["err.404.body"]
        ErrorKind.RateLimited -> s["err.429.title"] to s["err.429.body"]
        ErrorKind.Unreadable -> s["err.unreadable.title"] to s["err.unreadable.body"]
        ErrorKind.Server -> s["err.server.title"] to s["err.server.body"]
        ErrorKind.Timeout -> s["err.timeout.title"] to s["err.timeout.body"]
        ErrorKind.Network -> s["err.network.title"] to s["err.network.body"]
        ErrorKind.Unexpected -> s["err.unexpected.title"] to s["err.unexpected.body"]
    }

    private fun probe() {
        val typed = urlField.text.toString().trim()
        if (typed.isEmpty()) return
        val candidate = if (typed.contains("://")) typed else "https://$typed"
        urlField.setText(candidate)

        when (val check = UrlRules.check(candidate)) {
            is UrlCheck.Empty -> return
            is UrlCheck.Invalid -> {
                showError(ProbeError(ErrorKind.BadUrl))
                return
            }
            is UrlCheck.Page -> {
                showError(ProbeError(ErrorKind.PageLink, check.host))
                return
            }
            is UrlCheck.Ok -> Unit
        }

        val key = effectiveKey()
        if (key.isNullOrBlank()) {
            showError(ProbeError(ErrorKind.NoKey))
            return
        }

        worker?.interrupt()
        showLoading(candidate)
        worker = Thread {
            val outcome = api.probe(candidate, key)
            handler.post {
                if (isFinishing || isDestroyed) return@post
                when (outcome) {
                    is ApiResult.Success -> showResult(candidate, outcome.result, animate = true)
                    is ApiResult.Failure -> showError(outcome.error)
                }
            }
        }.also { it.start() }
    }

    private fun effectiveKey(): String? {
        SecretStore.load(this)?.let { return it }
        return BuildConfig.SHOTSTACK_KEY.takeIf { it.isNotBlank() }
    }

    // ---------------------------------------------------------------- sheets

    private fun sheet(layoutId: Int): Dialog {
        val dialog = Dialog(this)
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE)
        dialog.setContentView(layoutId)
        val window = dialog.window ?: return dialog
        window.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
        window.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        window.setGravity(Gravity.BOTTOM)
        window.setWindowAnimations(R.style.SheetAnimation)
        window.addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND)
        window.setDimAmount(0.45f)
        return dialog
    }

    private fun showSettings() {
        val dialog = sheet(R.layout.dialog_settings)
        val title = dialog.findViewById<TextView>(R.id.settings_title)
        val langLabel = dialog.findViewById<TextView>(R.id.lang_label)
        val langEn = dialog.findViewById<TextView>(R.id.lang_en)
        val langAr = dialog.findViewById<TextView>(R.id.lang_ar)
        val keyLabel = dialog.findViewById<TextView>(R.id.key_label)
        val keyStatus = dialog.findViewById<TextView>(R.id.key_status)
        val keyBody = dialog.findViewById<TextView>(R.id.key_body)
        val limitsLabel = dialog.findViewById<TextView>(R.id.limits_label)
        val limitsBody = dialog.findViewById<TextView>(R.id.limits_body)
        val version = dialog.findViewById<TextView>(R.id.version)
        val useKey = dialog.findViewById<Button>(R.id.key_use)
        val removeKey = dialog.findViewById<Button>(R.id.key_remove)

        title.text = s["settings.title"]
        langLabel.text = s["settings.language"]
        langEn.text = s["lang.en"]
        langAr.text = s["lang.ar"]
        keyLabel.text = s["settings.key"]
        keyBody.text = s["settings.key.body"]
        limitsLabel.text = s["settings.limits.title"]
        limitsBody.text = s["settings.limits.body"]
        version.text = s.format("settings.version", BuildConfig.VERSION_NAME)
        useKey.text = if (SecretStore.has(this)) s["settings.key.replace"] else s["settings.key.use"]
        removeKey.text = s["settings.key.remove"]
        removeKey.visibility = if (SecretStore.has(this)) View.VISIBLE else View.GONE
        keyStatus.text = when {
            SecretStore.has(this) -> s["settings.key.user"]
            BuildConfig.SHOTSTACK_KEY.isNotBlank() -> s["settings.key.builtin"]
            else -> s["settings.key.none"]
        }

        // The pair reads left to right in both languages: English on the left, Arabic on the right.
        (langEn.parent as? View)?.layoutDirection = View.LAYOUT_DIRECTION_LTR
        val selected = if (prefs.lang == Lang.AR) langAr else langEn
        val other = if (prefs.lang == Lang.AR) langEn else langAr
        selected.setBackgroundResource(R.drawable.bg_segment)
        selected.setTextColor(getColor(R.color.text))
        other.setBackgroundResource(0)
        other.setTextColor(getColor(R.color.text_muted))

        dialog.findViewById<ImageButton>(R.id.settings_close).setOnClickListener { dialog.dismiss() }
        langEn.setOnClickListener {
            prefs.lang = Lang.EN
            dialog.dismiss()
            recreate()
        }
        langAr.setOnClickListener {
            prefs.lang = Lang.AR
            dialog.dismiss()
            recreate()
        }
        useKey.setOnClickListener {
            dialog.dismiss()
            showKeySheet()
        }
        removeKey.setOnClickListener {
            SecretStore.clear(this)
            removeKey.visibility = View.GONE
            useKey.text = s["settings.key.use"]
            keyStatus.text = if (BuildConfig.SHOTSTACK_KEY.isNotBlank()) {
                s["settings.key.builtin"]
            } else {
                s["settings.key.none"]
            }
        }
        dialog.show()
    }

    private fun showKeySheet() {
        val dialog = sheet(R.layout.dialog_key)
        dialog.findViewById<TextView>(R.id.key_title).text = s["keysheet.title"]
        dialog.findViewById<TextView>(R.id.key_note).text = s["keysheet.note"]
        val input = dialog.findViewById<EditText>(R.id.key_input)
        input.hint = s["keysheet.hint"]
        input.inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
        input.typeface = Typeface.MONOSPACE
        val save = dialog.findViewById<Button>(R.id.key_save)
        save.text = s["action.save"]
        save.setOnClickListener {
            val value = input.text.toString().trim()
            if (value.isEmpty()) {
                toast(s["keysheet.empty"])
                return@setOnClickListener
            }
            if (SecretStore.save(this, value)) {
                dialog.dismiss()
                toast(s["settings.key.user"])
            } else {
                toast(s["err.unexpected.title"])
            }
        }
        dialog.findViewById<ImageButton>(R.id.key_close).setOnClickListener { dialog.dismiss() }
        dialog.show()
    }

    private fun showRaw(raw: String) {
        val dialog = Dialog(this)
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE)
        dialog.setContentView(R.layout.dialog_raw)
        val window = dialog.window ?: return
        window.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
        window.setLayout(
            ViewGroup.LayoutParams.MATCH_PARENT,
            (resources.displayMetrics.heightPixels * 0.88f).toInt(),
        )
        window.setGravity(Gravity.BOTTOM)
        window.setWindowAnimations(R.style.SheetAnimation)
        window.addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND)
        window.setDimAmount(0.45f)

        val pretty = try {
            JSONObject(raw).toString(2)
        } catch (e: Exception) {
            raw
        }
        dialog.findViewById<TextView>(R.id.raw_title).text = s["raw.title"]
        dialog.findViewById<TextView>(R.id.raw_text).text = pretty
        dialog.findViewById<Button>(R.id.raw_copy).text = s["raw.copy"]
        dialog.findViewById<Button>(R.id.raw_copy).setOnClickListener { copy(pretty) }
        dialog.findViewById<ImageButton>(R.id.raw_close).setOnClickListener { dialog.dismiss() }
        dialog.show()
    }

    // ---------------------------------------------------------------- actions

    private fun copy(text: String) {
        (getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager)
            .setPrimaryClip(ClipData.newPlainText("Probe", text))
        toast(s["action.copied"])
    }

    private fun toast(text: String) {
        Toast.makeText(this, text, Toast.LENGTH_SHORT).show()
    }

    private fun saveJson(raw: String) {
        pendingSave = raw
        val intent = Intent(Intent.ACTION_CREATE_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            type = "application/json"
            putExtra(Intent.EXTRA_TITLE, "probe.json")
        }
        try {
            @Suppress("DEPRECATION")
            startActivityForResult(intent, REQ_SAVE)
        } catch (e: Exception) {
            toast(s["err.unexpected.title"])
        }
    }

    @Deprecated("Uses the activity result callback the platform still delivers")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode != REQ_SAVE || resultCode != RESULT_OK) return
        val uri = data?.data ?: return
        val json = pendingSave ?: return
        try {
            contentResolver.openOutputStream(uri)?.use { it.write(json.toByteArray(Charsets.UTF_8)) }
            toast(s["action.copied"])
        } catch (e: Exception) {
            toast(s["err.unexpected.title"])
        }
    }

    private companion object {
        const val KEY_LINK = "link"
        const val KEY_JSON = "json"
        const val REQ_SAVE = 41
        const val EXAMPLE_LINK = "https://download.samplelib.com/mp4/sample-5s.mp4"
    }
}
