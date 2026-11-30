package com.al3ab.app

import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.text.Editable
import android.text.TextWatcher
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.*
import java.io.File
import java.util.concurrent.Executors

class MainActivity : Activity() {
    private enum class Page { HOME, LIBRARY, INSTALLED, SETTINGS, DETAILS }
    private val io = Executors.newSingleThreadExecutor()
    private val main = Handler(Looper.getMainLooper())
    private var page = Page.HOME
    private var games: List<Game> = emptyList()
    private var selectedGame: Game? = null
    private var query = ""
    private var category = "all"
    private var catalogMessage = "جارٍ تجهيز مكتبة الألعاب..."
    private var catalogSource = ""
    private var loadingCatalog = false
    private var installingId: String? = null
    private var installMessage = ""
    private lateinit var host: FrameLayout

    private var themeMode = "system"
    private var dark = true
    private var bg = Color.rgb(13, 20, 29)
    private var panel = Color.rgb(25, 36, 49)
    private var soft = Color.rgb(36, 51, 66)
    private var accent = Color.rgb(101, 214, 196)
    private var accentText = Color.rgb(8, 44, 43)
    private var blue = accent
    private var green = accent
    private var orange = Color.rgb(233, 185, 104)
    private var white = Color.rgb(242, 245, 247)
    private var muted = Color.rgb(165, 177, 189)
    private var danger = Color.rgb(87, 50, 60)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        themeMode = getSharedPreferences("al3ab_preferences", MODE_PRIVATE).getString("theme_mode", "system") ?: "system"
        applyPalette()
        render()
        refreshCatalog(false)
    }


    private fun applyPalette() {
        val systemDark = (resources.configuration.uiMode and android.content.res.Configuration.UI_MODE_NIGHT_MASK) == android.content.res.Configuration.UI_MODE_NIGHT_YES
        dark = when (themeMode) { "dark" -> true; "light" -> false; else -> systemDark }
        bg = Color.parseColor(if (dark) "#0D141D" else "#F4F7F8")
        panel = Color.parseColor(if (dark) "#192431" else "#FFFFFF")
        soft = Color.parseColor(if (dark) "#243342" else "#E8EFF1")
        accent = Color.parseColor("#65D6C4")
        accentText = Color.parseColor("#082C2B")
        blue = accent; green = accent
        orange = Color.parseColor("#E9B968")
        white = Color.parseColor(if (dark) "#F2F5F7" else "#17232D")
        muted = Color.parseColor(if (dark) "#A5B1BD" else "#687985")
        danger = Color.parseColor(if (dark) "#57323C" else "#F7E6E9")
        window.statusBarColor = bg
        window.navigationBarColor = bg
        var flags = 0
        if (!dark) flags = flags or View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR
        if (!dark && android.os.Build.VERSION.SDK_INT >= 26) flags = flags or View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR
        window.decorView.systemUiVisibility = flags
    }

    private fun render() {
        applyPalette()
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(bg)
            layoutDirection = View.LAYOUT_DIRECTION_RTL
        }
        val header = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(19), dp(14), dp(19), dp(10))
            setBackgroundColor(bg)
        }
        val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        val titles = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; layoutParams = LinearLayout.LayoutParams(0, -2, 1f) }
        titles.addView(text("ألعاب", 25f, white, true))
        titles.addView(text("مساحتك لاكتشاف الألعاب", 12f, muted))
        row.addView(titles)
        row.addView(button(if (loadingCatalog) "..." else "تحديث", blue, Color.WHITE) { refreshCatalog(true) })
        header.addView(row)
        header.addView(text(catalogMessage, 11f, muted).apply { setPadding(0, dp(7), 0, 0) })
        root.addView(header)

        host = FrameLayout(this)
        root.addView(host, LinearLayout.LayoutParams(-1, 0, 1f))
        val scroll = ScrollView(this).apply { isFillViewport = true; setBackgroundColor(bg) }
        val content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(18), dp(8), dp(18), dp(18))
            layoutDirection = View.LAYOUT_DIRECTION_RTL
        }
        scroll.addView(content)
        host.addView(scroll)

        when (page) {
            Page.HOME -> buildHome(content)
            Page.LIBRARY -> buildLibrary(content)
            Page.INSTALLED -> buildInstalled(content)
            Page.SETTINGS -> buildSettings(content)
            Page.DETAILS -> buildDetails(content)
        }
        root.addView(bottomNav())
        setContentView(root)
    }

    private fun buildHome(parent: LinearLayout) {
        val featured = games.firstOrNull()
        val hero = card().apply {
            setPadding(dp(19), dp(18), dp(19), dp(18))
            background = GradientDrawable(GradientDrawable.Orientation.TL_BR,
                if (dark) intArrayOf(Color.parseColor("#183B43"), Color.parseColor("#172B3C"))
                else intArrayOf(Color.parseColor("#D4F3EC"), Color.parseColor("#DCEAF4"))).apply { cornerRadius = dp(22).toFloat() }
        }
        hero.addView(text("✦  اختيار مميز", 12f, orange, true))
        hero.addView(text(featured?.name ?: "عالم من الألعاب بانتظارك", 25f, white, true), margins(top = 14))
        hero.addView(text(featured?.description ?: "اكتشف ألعاباً ممتعة، نزّل ما تحب، والعب في أي وقت.", 13f, muted), margins(top = 7, bottom = 16))
        val actionRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        actionRow.addView(button(if (featured == null) "استكشف المكتبة" else "اكتشف اللعبة", accent, accentText) {
            if (featured != null) { selectedGame = featured; page = Page.DETAILS } else page = Page.LIBRARY
            render()
        }, LinearLayout.LayoutParams(0, dp(44), 1f))
        actionRow.addView(TextView(this).apply { text = "🎮"; textSize = 38f; gravity = Gravity.CENTER }, LinearLayout.LayoutParams(dp(68), dp(52)))
        hero.addView(actionRow)
        parent.addView(hero, margins(bottom = 20))

        parent.addView(section("تصفح حسب النوع", 5))
        parent.addView(categoryStrip())
        parent.addView(section("اكتشف ألعاباً", games.size))
        if (games.isEmpty()) {
            empty(parent, "🎮", "المكتبة تستعد", if (loadingCatalog) "جارٍ تحميل الألعاب..." else "اسحب للتحديث أو تحقق من الاتصال.")
        } else {
            val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; layoutDirection = View.LAYOUT_DIRECTION_RTL }
            games.take(8).forEach { game ->
                val tile = card().apply { setPadding(dp(11), dp(11), dp(11), dp(11)); isClickable = true; isFocusable = true
                    setOnClickListener { selectedGame = game; page = Page.DETAILS; render() } }
                tile.addView(TextView(this).apply {
                    text = categoryEmoji(game.category); textSize = 38f; gravity = Gravity.CENTER
                    background = rounded(soft, 14)
                }, LinearLayout.LayoutParams(-1, dp(92)))
                tile.addView(text(game.name, 14f, white, true), margins(top = 9))
                tile.addView(text(categoryName(game.category), 11f, muted), margins(top = 3))
                row.addView(tile, LinearLayout.LayoutParams(dp(165), dp(165)).apply { marginStart = dp(10) })
            }
            parent.addView(HorizontalScrollView(this).apply { isHorizontalScrollBarEnabled = false; addView(row) }, margins(bottom = 12))
        }
        parent.addView(section("جميع الألعاب", games.size))
        val list = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; tag = "game-list" }
        parent.addView(list)
        renderGameCards(list, filteredGames().take(4))
    }

    private fun buildLibrary(parent: LinearLayout) {
        parent.addView(text("مكتبة الألعاب", 24f, white, true))
        parent.addView(text("تُحدّث القائمة من الفهرس المركزي دون تحديث التطبيق.", 13f, muted), margins(top = 5, bottom = 14))
        searchBox(parent)
        parent.addView(categoryStrip())
        val list = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; tag = "game-list" }
        parent.addView(list, margins(top = 12))
        renderGameCards(list, filteredGames())
    }

    private fun searchBox(parent: LinearLayout) {
        val search = EditText(this).apply {
            hint = "ابحث عن لعبة..."
            setHintTextColor(muted)
            setTextColor(white)
            textSize = 14f
            setSingleLine(true)
            setPadding(dp(15), dp(10), dp(15), dp(10))
            background = rounded(soft, 13)
            layoutDirection = View.LAYOUT_DIRECTION_RTL
            setText(query)
            addTextChangedListener(object : TextWatcher {
                override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
                override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                    query = s?.toString().orEmpty()
                    val list = findCurrentGameList(parent)
                    if (list != null) renderGameCards(list, filteredGames())
                }
                override fun afterTextChanged(s: Editable?) = Unit
            })
        }
        parent.addView(search, margins(bottom = 13))
    }

    // Find the game-list container on the current page without keeping stale view references.
    private fun findCurrentGameList(parent: LinearLayout): LinearLayout? {
        for (i in parent.childCount - 1 downTo 0) {
            val child = parent.getChildAt(i)
            if (child is LinearLayout && child.tag == "game-list") return child
        }
        return null
    }

    private fun buildInstalled(parent: LinearLayout) {
        val installed = GameInstaller.installedGames(this)
        parent.addView(text("ألعابي", 24f, white, true))
        parent.addView(text("الألعاب المخزنة على جهازك", 13f, muted), margins(top = 5, bottom = 16))
        if (installed.isEmpty()) {
            empty(parent, "🎮", "لا توجد ألعاب مثبتة بعد", "عندما تنزّل لعبة من المكتبة ستظهر هنا.")
            return
        }
        installed.forEach { game ->
            val box = card().apply { setPadding(dp(15), dp(14), dp(15), dp(14)) }
            box.addView(text(game.name, 16f, white, true))
            box.addView(text("الإصدار ${game.version}", 12f, muted), margins(top = 4, bottom = 11))
            val actions = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
            actions.addView(button("تشغيل", accent, accentText) { launch(game.id) }, LinearLayout.LayoutParams(0, dp(42), 1f).apply { marginEnd = dp(5) })
            actions.addView(button("حذف", danger, white) { confirmDelete(game) }, LinearLayout.LayoutParams(0, dp(42), 1f).apply { marginStart = dp(5) })
            box.addView(actions)
            parent.addView(box, margins(bottom = 10))
        }
    }

    private fun buildSettings(parent: LinearLayout) {
        val version = runCatching { packageManager.getPackageInfo(packageName, 0).versionName ?: "?" }.getOrDefault("?")
        val appearance = card().apply { setPadding(dp(16), dp(16), dp(16), dp(16)) }
        appearance.addView(text("المظهر", 18f, white, true))
        appearance.addView(text("يتبع الهاتف تلقائياً أو اختر ما تفضله", 12f, muted), margins(top = 4, bottom = 13))
        listOf(
            Triple("system", "حسب إعدادات الهاتف", "يتبدل تلقائياً مع مظهر الجهاز"),
            Triple("dark", "الوضع الداكن", "خلفية داكنة ولمسات تركوازية"),
            Triple("light", "الوضع الفاتح", "خلفية فاتحة وألوان هادئة")
        ).forEach { option ->
            val selected = themeMode == option.first
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(dp(12), dp(11), dp(12), dp(11))
                background = rounded(if (selected) (if (dark) Color.parseColor("#244B4B") else Color.parseColor("#DDF5EF")) else soft, 13)
                isClickable = true; isFocusable = true
                setOnClickListener {
                    themeMode = option.first
                    getSharedPreferences("al3ab_preferences", MODE_PRIVATE).edit().putString("theme_mode", themeMode).apply()
                    render()
                }
            }
            val titleRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
            titleRow.addView(text(option.second, 14f, white, true), LinearLayout.LayoutParams(0, -2, 1f))
            titleRow.addView(text(if (selected) "●" else "○", 18f, if (selected) accent else muted, true))
            row.addView(titleRow)
            row.addView(text(option.third, 11f, muted), margins(top = 4))
            appearance.addView(row, margins(bottom = 8))
        }
        parent.addView(appearance, margins(bottom = 12))

        val library = card().apply { setPadding(dp(16), dp(16), dp(16), dp(16)) }
        library.addView(text("مكتبة الألعاب", 16f, white, true))
        library.addView(text("المصدر: ${when (catalogSource) { \"network\" -> \"الخادم\"; \"cache\" -> \"نسخة محفوظة\"; else -> \"غير متاح\" }}", 12f, muted), margins(top = 5, bottom = 12))
        library.addView(button("تحديث المكتبة", accent, accentText) { refreshCatalog(true) })
        parent.addView(library, margins(bottom = 12))

        val storage = card().apply { setPadding(dp(16), dp(16), dp(16), dp(16)) }
        val used = GameInstaller.installedGames(this).sumOf { directorySize(it.directory) }
        storage.addView(text("التخزين", 16f, white, true))
        storage.addView(text("المساحة المستخدمة: ${formatBytes(used)}", 12f, muted), margins(top = 7))
        parent.addView(storage, margins(bottom = 12))
        parent.addView(text("ألعاب  •  الإصدار $version", 11f, muted).apply { gravity = Gravity.CENTER }, margins(top = 12))
    }

    private fun buildDetails(parent: LinearLayout) {
        val game = selectedGame ?: run { page = Page.HOME; render(); return }
        val installed = GameInstaller.installedGames(this).firstOrNull { it.id == game.id }
        parent.addView(button("رجوع إلى المكتبة", soft, white) { page = Page.LIBRARY; render() }, margins(bottom = 14))
        val hero = card().apply { setPadding(dp(18), dp(19), dp(18), dp(19)) }
        hero.addView(text(categoryEmoji(game.category), 34f, white))
        hero.addView(text(game.name, 24f, white, true), margins(top = 9))
        hero.addView(text("الإصدار ${game.version} • ${categoryName(game.category)}", 12f, muted), margins(top = 5, bottom = 11))
        hero.addView(text(game.description.ifBlank { "لا يوجد وصف لهذه اللعبة بعد." }, 14f, muted))
        parent.addView(hero, margins(bottom = 12))
        val info = card().apply { setPadding(dp(16), dp(15), dp(16), dp(15)) }
        info.addView(text("معلومات اللعبة", 16f, white, true))
        info.addView(text("حجم الحزمة: ${if (game.sizeBytes > 0) formatBytes(game.sizeBytes) else "غير محدد"}", 12f, muted), margins(top = 8))
        info.addView(text("العمل دون إنترنت: ${if (game.offlineSupported) "مدعوم حسب بيانات الناشر" else "غير مؤكد"}", 12f, muted), margins(top = 5))
        info.addView(text("الحالة: ${if (game.canInstall) "متاحة للتنزيل" else "قيد التجهيز"}", 12f, if (game.canInstall) accent else orange), margins(top = 5))
        parent.addView(info, margins(bottom = 12))
        if (installingId == game.id) {
            val progress = card().apply { setPadding(dp(16), dp(14), dp(16), dp(14)) }
            progress.addView(text("جارٍ تجهيز اللعبة", 14f, white, true))
            progress.addView(text(installMessage, 12f, muted), margins(top = 7))
            progress.addView(ProgressBar(this).apply { isIndeterminate = true }, margins(top = 9))
            parent.addView(progress)
        } else if (installed != null) {
            parent.addView(button("تشغيل اللعبة", accent, accentText) { launch(game.id) }, margins(bottom = 8))
            parent.addView(button("حذف اللعبة", danger, white) { confirmDelete(installed) })
        } else if (game.canInstall) {
            parent.addView(button("تنزيل وتثبيت اللعبة", accent, accentText) { install(game) })
        } else {
            parent.addView(text("هذه اللعبة مدرجة في الفهرس، لكن حزمة ZIP وبصمة SHA-256 لم تُنشرا بعد.", 12f, orange), margins(top = 5))
        }
    }

    private fun categoryStrip(): ScrollView {
        val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; layoutDirection = View.LAYOUT_DIRECTION_RTL }
        listOf("all" to "الكل", "adventure" to "مغامرة", "arcade" to "أركيد", "puzzle" to "ألغاز", "simulation" to "محاكاة").forEach { (key, title) ->
            row.addView(button(title, if (category == key) accent else soft, if (category == key) accentText else muted) {
                category = key
                render()
            }, LinearLayout.LayoutParams(-2, dp(38)).apply { marginEnd = dp(7) })
        }
        return ScrollView(this).apply { isHorizontalScrollBarEnabled = false; addView(row); layoutParams = margins(bottom = 8) }
    }

    private fun section(title: String, count: Int): View {
        val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL; setPadding(0, dp(10), 0, dp(9)) }
        row.addView(text(title, 17f, white, true), LinearLayout.LayoutParams(0, -2, 1f))
        row.addView(text("$count", 12f, muted))
        return row
    }

    private fun filteredGames(): List<Game> = games.filter {
        (category == "all" || it.category == category) &&
            (query.isBlank() || it.name.contains(query, true) || it.description.contains(query, true))
    }

    private fun renderGameCards(target: LinearLayout, list: List<Game>) {
        target.removeAllViews()
        if (list.isEmpty()) {
            empty(target, "🕹️", "لا توجد نتائج", if (games.isEmpty()) "الفهرس لا يحتوي ألعاباً منشورة بعد." else "لا توجد ألعاب تطابق البحث أو التصنيف.")
            return
        }
        list.forEach { game ->
            val box = card().apply { tag = "game-card"; setPadding(dp(14), dp(13), dp(14), dp(13)) }
            val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
            row.addView(TextView(this).apply {
                text = categoryEmoji(game.category)
                textSize = 26f
                gravity = Gravity.CENTER
                background = rounded(soft, 14)
                layoutParams = LinearLayout.LayoutParams(dp(55), dp(55)).apply { marginStart = dp(12) }
            })
            val titleCol = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; layoutParams = LinearLayout.LayoutParams(0, -2, 1f) }
            titleCol.addView(text(game.name, 16f, white, true))
            titleCol.addView(text("${game.version} • ${categoryName(game.category)}", 11f, muted), margins(top = 4))
            row.addView(titleCol)
            box.addView(row)
            box.addView(text(game.description, 12f, muted), margins(top = 10, bottom = 10))
            box.addView(text(if (game.canInstall) "متاحة للتنزيل" else "قيد التجهيز", 11f, if (game.canInstall) green else orange), margins(bottom = 9))
            box.addView(button("التفاصيل", soft, white) { selectedGame = game; page = Page.DETAILS; render() })
            target.addView(box, margins(bottom = 10))
        }
    }

    private fun bottomNav(): View {
        val nav = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; setPadding(dp(7), dp(7), dp(7), dp(8)); setBackgroundColor(panel); layoutDirection = View.LAYOUT_DIRECTION_RTL }
        val current = if (page == Page.DETAILS) Page.LIBRARY else page
        listOf(Triple(Page.HOME, "⌂", "الرئيسية"), Triple(Page.LIBRARY, "▦", "المكتبة"), Triple(Page.INSTALLED, "▣", "ألعابي"), Triple(Page.SETTINGS, "⚙", "الإعدادات")).forEach { (target, icon, label) ->
            val item = TextView(this).apply {
                text = "$icon\n$label"
                textSize = 11f
                gravity = Gravity.CENTER
                setTextColor(if (current == target) accent else muted)
                typeface = if (current == target) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
                setPadding(dp(3), dp(6), dp(3), dp(5))
                setOnClickListener { page = target; if (target == Page.HOME) category = "all"; render() }
            }
            nav.addView(item, LinearLayout.LayoutParams(0, -2, 1f))
        }
        return nav
    }

    private fun refreshCatalog(showError: Boolean) {
        if (loadingCatalog) return
        loadingCatalog = true
        catalogMessage = "جارٍ تحديث فهرس الألعاب..."
        render()
        io.execute {
            try {
                val result = CatalogRepository.load(this)
                main.post {
                    games = result.games
                    catalogSource = result.source
                    catalogMessage = if (result.source == "network") "تم تحديث المكتبة • ${games.size} لعبة" else "نسخة محفوظة • ${games.size} لعبة"
                    loadingCatalog = false
                    render()
                }
            } catch (error: Exception) {
                main.post {
                    loadingCatalog = false
                    catalogMessage = "تعذر تحميل المكتبة. تحقق من اتصال الإنترنت."
                    catalogSource = ""
                    render()
                    if (showError) Toast.makeText(this, error.message ?: "فشل تحديث المكتبة", Toast.LENGTH_LONG).show()
                }
            }
        }
    }

    private fun install(game: Game) {
        if (installingId != null) return
        selectedGame = game
        page = Page.DETAILS
        installingId = game.id
        installMessage = "بدء التنزيل..."
        render()
        io.execute {
            try {
                var lastProgressUi = 0L
                GameInstaller.install(this, game) { done, total, stage ->
                    val now = System.currentTimeMillis()
                    if (stage == "complete" || now - lastProgressUi >= 500L) {
                        lastProgressUi = now
                        val msg = when (stage) {
                            "download" -> "تم تنزيل ${formatBytes(done)} من ${formatBytes(total)}"
                            "extract" -> "جارٍ فك ضغط الملفات بأمان..."
                            else -> "اكتمل التثبيت"
                        }
                        main.post {
                            installMessage = msg
                            if (page == Page.DETAILS && selectedGame?.id == game.id) render()
                        }
                    }
                }
                main.post {
                    installingId = null
                    catalogMessage = "تم تثبيت ${game.name} بنجاح"
                    render()
                    Toast.makeText(this, "تم تثبيت اللعبة", Toast.LENGTH_LONG).show()
                }
            } catch (error: Exception) {
                main.post {
                    installingId = null
                    render()
                    Toast.makeText(this, error.message ?: "فشل التثبيت", Toast.LENGTH_LONG).show()
                }
            }
        }
    }

    private fun launch(id: String) {
        startActivity(Intent(this, GamePlayerActivity::class.java).putExtra(GamePlayerActivity.EXTRA_GAME_ID, id))
    }

    private fun confirmDelete(game: InstalledGame) {
        AlertDialog.Builder(this)
            .setTitle("حذف اللعبة")
            .setMessage("سيتم حذف ملفات ${game.name} من الجهاز. هل تريد المتابعة؟")
            .setNegativeButton("إلغاء", null)
            .setPositiveButton("حذف") { _, _ ->
                io.execute {
                    val ok = runCatching { GameInstaller.delete(this, game.id) }.getOrDefault(false)
                    main.post {
                        Toast.makeText(this, if (ok) "تم حذف اللعبة" else "تعذر حذف اللعبة", Toast.LENGTH_SHORT).show()
                        render()
                    }
                }
            }.show()
    }

    private fun empty(parent: LinearLayout, icon: String, title: String, description: String) {
        val box = card().apply { gravity = Gravity.CENTER; setPadding(dp(20), dp(26), dp(20), dp(26)) }
        box.addView(text(icon, 34f, white))
        box.addView(text(title, 16f, white, true), margins(top = 9))
        box.addView(text(description, 12f, muted).apply { gravity = Gravity.CENTER }, margins(top = 7))
        parent.addView(box, margins(top = 8, bottom = 10))
    }

    private fun card() = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        background = rounded(panel, 17)
        layoutDirection = View.LAYOUT_DIRECTION_RTL
    }

    private fun text(value: String, size: Float, color: Int, bold: Boolean = false) = TextView(this).apply {
        text = value; textSize = size; setTextColor(color); gravity = Gravity.CENTER_VERTICAL
        layoutDirection = View.LAYOUT_DIRECTION_RTL
        if (bold) typeface = Typeface.DEFAULT_BOLD
    }

    private fun button(value: String, color: Int, foreground: Int, action: () -> Unit) = TextView(this).apply {
        text = value; textSize = 13f; typeface = Typeface.DEFAULT_BOLD; gravity = Gravity.CENTER
        setTextColor(foreground); setPadding(dp(14), dp(9), dp(14), dp(9))
        background = rounded(color, 12); isClickable = true; isFocusable = true
        setOnClickListener { action() }
    }

    private fun rounded(color: Int, radius: Int) = GradientDrawable().apply {
        setColor(color); cornerRadius = dp(radius).toFloat()
    }

    private fun margins(top: Int = 0, bottom: Int = 0, start: Int = 0, end: Int = 0) =
        LinearLayout.LayoutParams(-1, -2).apply { setMargins(dp(start), dp(top), dp(end), dp(bottom)) }

    private fun categoryEmoji(value: String) = when (value) {
        "adventure" -> "🪐"; "arcade" -> "👾"; "puzzle" -> "🧩"; "simulation" -> "🌍"; else -> "🎮"
    }

    private fun categoryName(value: String) = when (value) {
        "adventure" -> "مغامرة"; "arcade" -> "أركيد"; "puzzle" -> "ألغاز"; "simulation" -> "محاكاة"; else -> "أخرى"
    }

    private fun formatBytes(bytes: Long): String {
        if (bytes < 1024) return "$bytes بايت"
        val mb = bytes / (1024.0 * 1024.0)
        return if (mb < 1024) String.format("%.1f MB", mb) else String.format("%.2f GB", mb / 1024.0)
    }

    private fun directorySize(directory: File): Long =
        directory.walkTopDown().filter { it.isFile }.sumOf { it.length() }

    private fun dp(value: Int) = (value * resources.displayMetrics.density).toInt()

    @Suppress("DEPRECATION")
    override fun onBackPressed() {
        if (page == Page.DETAILS) { page = Page.LIBRARY; render() } else super.onBackPressed()
    }

    override fun onDestroy() {
        io.shutdownNow()
        super.onDestroy()
    }
}
