package com.gamestick.android

import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.view.Gravity
import android.view.InputDevice
import android.view.KeyEvent
import android.view.MotionEvent
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.BitmapFactory
import android.view.View
import android.widget.*
import androidx.documentfile.provider.DocumentFile
import org.json.JSONArray
import org.json.JSONObject

data class GameEntry(val title: String, val uri: Uri, val platform: String, val cover: Uri? = null)

class MainActivity : Activity() {
    private val games = mutableListOf<GameEntry>()
    private lateinit var list: LinearLayout
    private lateinit var status: TextView
    private lateinit var count: TextView
    private var selectedFolder: Uri? = null
    private var filterPlatform = "Все"
    private var pendingCoverIndex = -1
    private var pendingTitle = ""
    private var pendingMapping: String? = null
    private val prefs by lazy { getSharedPreferences("gamestick_library", MODE_PRIVATE) }
    private val folderRequest = 101
    private val coverRequest = 102
    private val gameRequest = 103
    private val platforms = listOf(
        "Все",
        "Magnavox Odyssey",
        "Atari 2600",
        "Atari 5200",
        "Intellivision",
        "ColecoVision",
        "Atari 7800",
        "NES / Famicom",
        "Sega Master System",
        "Game Boy",
        "PC Engine / TurboGrafx-16",
        "Sega Mega Drive / Genesis",
        "Super Nintendo / SNES",
        "Neo Geo",
        "Game Boy Color",
        "Sega Game Gear",
        "Atari Lynx",
        "Sega 32X",
        "Sega CD / Mega-CD",
        "Atari Jaguar",
        "Sega Saturn",
        "PlayStation 1",
        "Неизвестная платформа"
    )

    private val extensions = mapOf(
        "a26" to "Atari 2600", "a52" to "Atari 5200", "a78" to "Atari 7800",
        "int" to "Intellivision", "col" to "ColecoVision",
        "nes" to "NES / Famicom", "fds" to "NES / Famicom",
        "sms" to "Sega Master System",
        "gb" to "Game Boy", "gbc" to "Game Boy Color",
        "pce" to "PC Engine / TurboGrafx-16",
        "md" to "Sega Mega Drive / Genesis", "gen" to "Sega Mega Drive / Genesis",
        "smd" to "Sega Mega Drive / Genesis",
        "smc" to "Super Nintendo / SNES", "sfc" to "Super Nintendo / SNES",
        "gg" to "Sega Game Gear",
        "lnx" to "Atari Lynx",
        "32x" to "Sega 32X",
        "j64" to "Atari Jaguar", "jag" to "Atari Jaguar",
        "neo" to "Neo Geo",
        "chd" to "PlayStation 1", "pbp" to "PlayStation 1",
        "m3u" to "PlayStation 1"
    )

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.decorView.systemUiVisibility = 5894 or 1024 or 512
        loadLibrary()
        render()
        updateControllerStatus()
    }

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    private fun render() {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(22), dp(14), dp(22), dp(14))
            setBackgroundColor(Color.rgb(10, 13, 19))
        }
        val top = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        val brand = TextView(this).apply {
            text = "GAMESTICK"
            textSize = 27f
            setTextColor(Color.WHITE)
            typeface = Typeface.create("sans-serif-black", Typeface.BOLD)
        }
        top.addView(brand, LinearLayout.LayoutParams(0, -2, 1f))
        top.addView(action("НАСТРОЙКИ") { showSettings() })
        root.addView(top)
        status = TextView(this).apply {
            textSize = 12f; setTextColor(Color.LTGRAY); setPadding(0, dp(4), 0, dp(8))
        }
        root.addView(status)
        val actions = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        actions.addView(action("ИМПОРТ ПАПКИ") { chooseFolder() }, LinearLayout.LayoutParams(0, dp(46), 1f))
        actions.addView(action("ДОБАВИТЬ ИГРУ") { addManualGame() }, LinearLayout.LayoutParams(0, dp(46), 1f))
        actions.addView(action("ПЛАТФОРМЫ") { showPlatforms() }, LinearLayout.LayoutParams(0, dp(46), 1f))
        root.addView(actions)
        count = TextView(this).apply { setTextColor(Color.rgb(145, 169, 197)); textSize = 12f; setPadding(2, dp(8), 0, dp(4)) }
        root.addView(count)
        val spinner = Spinner(this).apply {
            adapter = ArrayAdapter(this@MainActivity, android.R.layout.simple_spinner_dropdown_item, platforms)
            setSelection(platforms.indexOf(filterPlatform).coerceAtLeast(0))
            onItemSelectedListener = object : android.widget.AdapterView.OnItemSelectedListener {
                override fun onNothingSelected(parent: android.widget.AdapterView<*>?) {}
                override fun onItemSelected(parent: android.widget.AdapterView<*>?, view: View?, position: Int, id: Long) {
                    filterPlatform = platforms[position]
                    refreshGames()
                }
            }
        }
        root.addView(spinner)
        val scroll = ScrollView(this)
        list = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(0, dp(8), 0, 0) }
        scroll.addView(list)
        root.addView(scroll, LinearLayout.LayoutParams(-1, 0, 1f))
        setContentView(root)
        refreshGames()
    }

    private fun action(label: String, click: () -> Unit) = Button(this).apply {
        text = label; textSize = 11f; isAllCaps = false
        setTextColor(Color.WHITE); setBackgroundColor(Color.rgb(34, 49, 68))
        setOnClickListener { click() }
    }

    private fun chooseFolder() {
        startActivityForResult(Intent(Intent.ACTION_OPEN_DOCUMENT_TREE), folderRequest)
    }

    private fun addManualGame() {
        val input = EditText(this).apply { hint = "Название игры" }
        AlertDialog.Builder(this).setTitle("Добавить игру").setView(input)
            .setPositiveButton("Выбрать файл") { _, _ ->
                pendingTitle = input.text.toString().trim()
                val intent = Intent(Intent.ACTION_OPEN_DOCUMENT).apply { type = "*/*"; addCategory(Intent.CATEGORY_OPENABLE) }
                startActivityForResult(intent, gameRequest)
            }.setNegativeButton("Отмена", null).show()
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (resultCode != RESULT_OK) return
        val uri = data?.data ?: return
        val flags = data.flags and (Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION)
        try { contentResolver.takePersistableUriPermission(uri, flags and Intent.FLAG_GRANT_READ_URI_PERMISSION) } catch (_: Exception) {}
        when (requestCode) {
            folderRequest -> {
                selectedFolder = uri
                prefs.edit().putString("folder", uri.toString()).apply()
                scanFolder(uri)
            }
            gameRequest -> {
                val name = pendingTitle.ifBlank { DocumentFile.fromSingleUri(this, uri)?.name ?: "Новая игра" }
                addGame(GameEntry(name, uri, detectPlatform(uri.toString())))
            }
            coverRequest -> {
                if (pendingCoverIndex in games.indices) {
                    games[pendingCoverIndex] = games[pendingCoverIndex].copy(cover = uri)
                    saveLibrary()
                    refreshGames()
                }
            }
        }
    }

    private fun addGame(game: GameEntry) {
        if (games.none { it.uri == game.uri }) games.add(game)
        saveLibrary(); refreshGames()
    }

    private fun scanFolder(treeUri: Uri) {
        val root = DocumentFile.fromTreeUri(this, treeUri) ?: return
        val found = mutableListOf<GameEntry>()
        fun walk(dir: DocumentFile, depth: Int) {
            if (depth > 12) return
            dir.listFiles().forEach { file ->
                if (file.isDirectory) walk(file, depth + 1)
                else {
                    val name = file.name ?: return@forEach
                    val ext = name.substringAfterLast('.', "").lowercase()
                    val platform = extensions[ext]
                    if (platform != null) found.add(GameEntry(name.substringBeforeLast('.'), file.uri, platform))
                }
            }
        }
        try { walk(root, 0) } catch (_: SecurityException) {
            status.text = "Нет доступа к папке. Выберите её повторно."
            return
        }
        val known = games.map { it.uri }.toSet()
        games.addAll(found.filter { it.uri !in known })
        saveLibrary()
        status.text = "Сканирование завершено • найдено: ${found.size} • добавлено: ${games.size - known.size}"
        refreshGames()
    }

    private fun detectPlatform(path: String): String =
        extensions[path.substringAfterLast('.', "").lowercase()] ?: "Неизвестная платформа"

    private fun saveLibrary() {
        val array = JSONArray()
        games.forEach { game ->
            array.put(JSONObject().put("title", game.title).put("uri", game.uri.toString())
                .put("platform", game.platform).put("cover", game.cover?.toString() ?: ""))
        }
        prefs.edit().putString("games", array.toString()).apply()
    }

    private fun loadLibrary() {
        try {
            val array = JSONArray(prefs.getString("games", "[]"))
            for (i in 0 until array.length()) {
                val item = array.getJSONObject(i)
                games.add(GameEntry(item.optString("title"), Uri.parse(item.optString("uri")),
                    item.optString("platform"), item.optString("cover").takeIf { it.isNotBlank() }?.let(Uri::parse)))
            }
            selectedFolder = prefs.getString("folder", null)?.let(Uri::parse)
        } catch (_: Exception) { games.clear() }
    }

    private fun refreshGames() {
        if (!::list.isInitialized) return
        list.removeAllViews()
        val visible = games.withIndex().filter { filterPlatform == "Все" || it.value.platform == filterPlatform }
        count.text = "ИГР В БИБЛИОТЕКЕ: ${games.size}   •   ПОКАЗАНО: ${visible.size}"
        visible.forEach { indexed ->
            val index = indexed.index
            val game = indexed.value
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
                setPadding(dp(10), dp(8), dp(8), dp(8)); setBackgroundColor(Color.rgb(24, 31, 42))
            }
            val cover = ImageView(this).apply {
                scaleType = ImageView.ScaleType.CENTER_CROP
                setBackgroundColor(Color.rgb(40, 49, 63))
                val uri = game.cover
                if (uri != null) try { contentResolver.openInputStream(uri)?.use { setImageBitmap(BitmapFactory.decodeStream(it)) } } catch (_: Exception) {}
            }
            row.addView(cover, LinearLayout.LayoutParams(dp(64), dp(76)))
            val info = TextView(this).apply {
                text = "${game.title}\n${game.platform}"
                textSize = 15f; setTextColor(Color.WHITE); setPadding(dp(12), 0, dp(4), 0)
            }
            row.addView(info, LinearLayout.LayoutParams(0, -2, 1f))
            row.addView(action("⋮") { showGameActions(index) })
            row.setOnClickListener { showGameDetails(index) }
            list.addView(row, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(7) })
        }
        if (visible.isEmpty()) list.addView(TextView(this).apply {
            text = if (games.isEmpty()) "Библиотека пуста. Выберите папку с ROM-файлами или добавьте игру вручную."
            else "В этой категории игр пока нет."
            textSize = 15f; setTextColor(Color.LTGRAY); setPadding(dp(8), dp(30), dp(8), dp(30))
        })
    }

    private fun showGameActions(index: Int) {
        if (index !in games.indices) return
        val options = arrayOf("Изменить название", "Выбрать обложку", "Настройки платформы", "Удалить из библиотеки")
        AlertDialog.Builder(this).setTitle(games[index].title).setItems(options) { _, which ->
            when (which) {
                0 -> editTitle(index)
                1 -> { pendingCoverIndex = index; startActivityForResult(Intent(Intent.ACTION_OPEN_DOCUMENT).setType("image/*").addCategory(Intent.CATEGORY_OPENABLE), coverRequest) }
                2 -> showEmulatorSettings(games[index].platform)
                3 -> AlertDialog.Builder(this).setMessage("Убрать игру из библиотеки? Сам файл не будет удалён.")
                    .setPositiveButton("Удалить") { _, _ -> games.removeAt(index); saveLibrary(); refreshGames() }
                    .setNegativeButton("Отмена", null).show()
            }
        }.show()
    }

    private fun editTitle(index: Int) {
        val input = EditText(this).apply { setText(games[index].title) }
        AlertDialog.Builder(this).setTitle("Название игры").setView(input)
            .setPositiveButton("Сохранить") { _, _ -> games[index] = games[index].copy(title = input.text.toString().trim().ifBlank { games[index].title }); saveLibrary(); refreshGames() }
            .setNegativeButton("Отмена", null).show()
    }

    private fun showGameDetails(index: Int) {
        val game = games[index]
        AlertDialog.Builder(this).setTitle(game.title)
            .setMessage("Платформа: ${game.platform}\nФайл: ${game.uri.lastPathSegment ?: game.uri}\n\nСостояние эмулятора: движок для этой платформы ещё не встроен в сборку.")
            .setPositiveButton("Настройки эмулятора") { _, _ -> showEmulatorSettings(game.platform) }
            .setNegativeButton("Закрыть", null).show()
    }

    private fun showEmulatorSettings(platform: String) {
        val key = "emu_" + platform.replace(Regex("[^A-Za-z0-9]"), "_")
        val layout = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(20), dp(8), dp(20), 0) }
        val renderer = Spinner(this).apply {
            adapter = ArrayAdapter(this@MainActivity, android.R.layout.simple_spinner_dropdown_item, listOf("Авто", "OpenGL", "Vulkan", "Программный"))
            setSelection(prefs.getInt("${key}_renderer", 0).coerceIn(0, 3))
        }
        val resolution = Spinner(this).apply {
            adapter = ArrayAdapter(this@MainActivity, android.R.layout.simple_spinner_dropdown_item, listOf("Авто", "1x", "2x", "3x", "4x"))
            setSelection(prefs.getInt("${key}_resolution", 0).coerceIn(0, 4))
        }
        val frameskip = CheckBox(this).apply { text = "Пропуск кадров (если поддерживается)"; isChecked = prefs.getBoolean("${key}_frameskip", false); setTextColor(Color.WHITE) }
        val vsync = CheckBox(this).apply { text = "Вертикальная синхронизация"; isChecked = prefs.getBoolean("${key}_vsync", true); setTextColor(Color.WHITE) }
        layout.addView(label("Рендерер")); layout.addView(renderer)
        layout.addView(label("Масштаб разрешения")); layout.addView(resolution)
        layout.addView(frameskip); layout.addView(vsync)
        AlertDialog.Builder(this).setTitle("Параметры • $platform").setView(layout)
            .setPositiveButton("Сохранить") { _, _ ->
                prefs.edit().putInt("${key}_renderer", renderer.selectedItemPosition)
                    .putInt("${key}_resolution", resolution.selectedItemPosition)
                    .putBoolean("${key}_frameskip", frameskip.isChecked)
                    .putBoolean("${key}_vsync", vsync.isChecked).apply()
            }.setNegativeButton("Закрыть", null).show()
    }

    private fun label(text: String) = TextView(this).apply { this.text = text; setTextColor(Color.LTGRAY); textSize = 13f }

    private fun showPlatforms() {
        val available = games.groupBy { it.platform }.map { "${it.key}  •  ${it.value.size} игр" }.toTypedArray()
        AlertDialog.Builder(this).setTitle("Платформы").setItems(available) { _, which ->
            filterPlatform = available[which].substringBefore("  •")
            render()
        }.setPositiveButton("Все игры") { _, _ -> filterPlatform = "Все"; render() }
            .setNegativeButton("Закрыть", null).show()
    }

    private fun showSettings() {
        val layout = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(18), dp(8), dp(18), 0) }
        val hideTouch = CheckBox(this).apply { text = "Скрывать сенсорные кнопки при геймпаде"; isChecked = prefs.getBoolean("hide_touch", true); setTextColor(Color.WHITE) }
        val vibration = CheckBox(this).apply { text = "Виброотклик интерфейса"; isChecked = prefs.getBoolean("vibration", false); setTextColor(Color.WHITE) }
        val autoScan = CheckBox(this).apply { text = "Сканировать выбранную папку при запуске"; isChecked = prefs.getBoolean("auto_scan", false); setTextColor(Color.WHITE) }
        layout.addView(hideTouch); layout.addView(vibration); layout.addView(autoScan)
        layout.addView(action("НАСТРОИТЬ ГЕЙМПАД") { showControllerSetup() })
        AlertDialog.Builder(this).setTitle("Настройки GameStick").setView(layout)
            .setPositiveButton("Сохранить") { _, _ ->
                prefs.edit().putBoolean("hide_touch", hideTouch.isChecked).putBoolean("vibration", vibration.isChecked)
                    .putBoolean("auto_scan", autoScan.isChecked).apply()
                if (autoScan.isChecked) selectedFolder?.let { scanFolder(it) }
            }.setNegativeButton("Закрыть", null).show()
    }


    private fun showControllerSetup() {
        val actions = arrayOf("Подтвердить / A", "Назад / B", "Меню / Start", "Пауза / Select", "Плечо L", "Плечо R")
        AlertDialog.Builder(this).setTitle("Назначение кнопок").setItems(actions) { _, which ->
            pendingMapping = actions[which]
            Toast.makeText(this, "Нажми кнопку геймпада для действия: " + actions[which], Toast.LENGTH_LONG).show()
        }.setPositiveButton("Проверка геймпада") { _, _ -> showControllerTest() }.setNegativeButton("Закрыть", null).show()
    }

    private fun showControllerTest() {
        val actions = arrayOf("Подтвердить / A", "Назад / B", "Меню / Start", "Пауза / Select", "Плечо L", "Плечо R")
        val summary = actions.joinToString("\n") { name ->
            val code = prefs.getInt("pad_" + name.hashCode(), -1)
            name + ": " + if (code < 0) "не назначено" else KeyEvent.keyCodeToString(code)
        }
        AlertDialog.Builder(this).setTitle("Профиль контроллера").setMessage("Назначенные кнопки и проверка ввода:\n\n" + summary)
            .setPositiveButton("Назначить") { _, _ -> showControllerSetup() }.setNegativeButton("Готово", null).show()
    }

    private fun updateControllerStatus() {
        val devices = mutableListOf<InputDevice>()
        for (deviceId: Int in InputDevice.getDeviceIds()) {
            val device: InputDevice? = InputDevice.getDevice(deviceId)
            if (device != null) {
                val gamepadSource = device.sources and InputDevice.SOURCE_GAMEPAD
                val joystickSource = device.sources and InputDevice.SOURCE_JOYSTICK
                if (gamepadSource == InputDevice.SOURCE_GAMEPAD || joystickSource == InputDevice.SOURCE_JOYSTICK) {
                    devices.add(device)
                }
            }
        }
        status.text = if (devices.isEmpty()) "Геймпад не подключён • USB и Bluetooth через Android"
            else "КОНТРОЛЛЕР: " + devices.joinToString(separator = ", ") { device -> device.name }
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        if (event.action == KeyEvent.ACTION_DOWN && event.source and InputDevice.SOURCE_GAMEPAD == InputDevice.SOURCE_GAMEPAD) {
            val keyName = KeyEvent.keyCodeToString(event.keyCode)
            val mapping = pendingMapping
            if (mapping != null) {
                prefs.edit().putInt("pad_" + mapping.hashCode(), event.keyCode).apply()
                pendingMapping = null
                Toast.makeText(this, mapping + " назначено: " + keyName, Toast.LENGTH_SHORT).show()
            }
            status.text = "КНОПКА: " + keyName + " • " + (InputDevice.getDevice(event.deviceId)?.name ?: "Gamepad")
        }
        return super.dispatchKeyEvent(event)
    }

    override fun dispatchGenericMotionEvent(event: MotionEvent): Boolean {
        if (event.source and InputDevice.SOURCE_JOYSTICK == InputDevice.SOURCE_JOYSTICK) {
            status.text = "СТИКИ / ТРИГГЕРЫ: ${InputDevice.getDevice(event.deviceId)?.name ?: "Gamepad"}"
        }
        return super.dispatchGenericMotionEvent(event)
    }

    override fun onResume() {
        super.onResume()
        if (::status.isInitialized) updateControllerStatus()
    }
}
