package com.gamestick.android

import android.app.Activity
import android.app.AlertDialog
import android.os.Bundle
import android.content.Intent
import android.net.Uri
import android.view.InputDevice
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.Gravity
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.BitmapFactory
import android.widget.*
import androidx.documentfile.provider.DocumentFile

data class GameEntry(val title: String, val uri: Uri, val platform: String, val cover: Uri? = null)

class MainActivity : Activity() {
    private val games = mutableListOf<GameEntry>()
    private lateinit var list: LinearLayout
    private lateinit var status: TextView
    private var selectedFolder: Uri? = null
    private val folderRequest = 101
    private val coverRequest = 102
    private var pendingCoverIndex = -1

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.decorView.systemUiVisibility = 5894 or 1024 or 512
        render()
        updateControllerStatus()
    }

    private fun render() {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(24, 18, 24, 18)
            setBackgroundColor(Color.rgb(12, 15, 21))
        }
        val heading = TextView(this).apply {
            text = "GAMESTICK"
            textSize = 28f
            setTextColor(Color.WHITE)
            typeface = Typeface.create("sans-serif-black", Typeface.BOLD)
        }
        root.addView(heading)
        status = TextView(this).apply { textSize = 13f; setTextColor(Color.LTGRAY); text = "Подключённые контроллеры проверяются…" }
        root.addView(status)
        val actions = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        actions.addView(action("ИМПОРТ ПАПКИ") { chooseFolder() }, LinearLayout.LayoutParams(0, 52, 1f))
        actions.addView(action("ДОБАВИТЬ ИГРУ") { addManualGame() }, LinearLayout.LayoutParams(0, 52, 1f))
        root.addView(actions)
        val scroll = ScrollView(this)
        list = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(0, 12, 0, 0) }
        scroll.addView(list)
        root.addView(scroll, LinearLayout.LayoutParams(-1, 0, 1f))
        setContentView(root)
        refreshGames()
    }

    private fun action(label: String, click: () -> Unit) = Button(this).apply {
        text = label
        isAllCaps = false
        setTextColor(Color.WHITE)
        setBackgroundColor(Color.rgb(38, 53, 73))
        setOnClickListener { click() }
    }

    private fun chooseFolder() {
        val i = Intent(Intent.ACTION_OPEN_DOCUMENT_TREE)
        startActivityForResult(i, folderRequest)
    }

    private fun addManualGame() {
        val input = EditText(this).apply { hint = "Название игры" }
        AlertDialog.Builder(this).setTitle("Добавить игру").setView(input)
            .setPositiveButton("Выбрать файл") { _, _ ->
                val name = input.text.toString().trim()
                val i = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
                    type = "*/*"; addCategory(Intent.CATEGORY_OPENABLE)
                }
                startActivityForResult(i, 103)
                pendingTitle = name
            }.setNegativeButton("Отмена", null).show()
    }
    private var pendingTitle = ""

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (resultCode != RESULT_OK) return
        val uri = data?.data ?: return
        when (requestCode) {
            folderRequest -> {
                selectedFolder = uri
                contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
                scanFolder(uri)
            }
            103 -> {
                contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
                games.add(GameEntry(pendingTitle.ifBlank { DocumentFile.fromSingleUri(this, uri)?.name ?: "Новая игра" }, uri, detectPlatform(uri.toString())))
                refreshGames()
            }
            coverRequest -> {
                if (pendingCoverIndex in games.indices) games[pendingCoverIndex] = games[pendingCoverIndex].copy(cover = uri)
                refreshGames()
            }
        }
    }

    private fun scanFolder(treeUri: Uri) {
        val root = DocumentFile.fromTreeUri(this, treeUri) ?: return
        val found = mutableListOf<GameEntry>()
        fun walk(dir: DocumentFile) {
            dir.listFiles().forEach { file ->
                if (file.isDirectory) walk(file)
                else {
                    val name = file.name ?: return@forEach
                    val ext = name.substringAfterLast('.', "").lowercase()
                    val platform = extensions[ext]
                    if (platform != null) found.add(GameEntry(name.substringBeforeLast('.'), file.uri, platform))
                }
            }
        }
        walk(root)
        val existing = games.map { it.uri }.toSet()
        games.addAll(found.filter { it.uri !in existing })
        status.text = "Найдено игр: ${found.size} • Всего в библиотеке: ${games.size}"
        refreshGames()
    }

    private val extensions = mapOf(
        "gba" to "Game Boy Advance", "gbc" to "Game Boy Color", "gb" to "Game Boy",
        "nes" to "NES", "fds" to "Famicom Disk System", "smc" to "SNES", "sfc" to "SNES",
        "z64" to "Nintendo 64", "n64" to "Nintendo 64", "v64" to "Nintendo 64",
        "iso" to "Disc image", "cso" to "Disc image", "chd" to "Disc image",
        "cue" to "Disc image", "bin" to "Disc image", "pbp" to "PlayStation Portable",
        "nds" to "Nintendo DS", "3ds" to "Nintendo 3DS", "cia" to "Nintendo 3DS",
        "md" to "Mega Drive", "gen" to "Mega Drive", "sms" to "Master System",
        "gg" to "Game Gear", "32x" to "32X", "cdi" to "Dreamcast", "gdi" to "Dreamcast"
    )

    private fun detectPlatform(path: String): String =
        extensions[path.substringAfterLast('.', "").lowercase()] ?: "Неизвестная платформа"

    private fun refreshGames() {
        if (!::list.isInitialized) return
        list.removeAllViews()
        games.forEachIndexed { index, game ->
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
                setPadding(12, 10, 12, 10); setBackgroundColor(Color.rgb(25, 31, 41))
            }
            val info = TextView(this).apply {
                text = "${game.title}\n${game.platform}"
                textSize = 16f; setTextColor(Color.WHITE)
            }
            row.addView(info, LinearLayout.LayoutParams(0, -2, 1f))
            row.addView(Button(this).apply { text = "Обложка"; setOnClickListener { pendingCoverIndex = index; startActivityForResult(Intent(Intent.ACTION_OPEN_DOCUMENT).setType("image/*").addCategory(Intent.CATEGORY_OPENABLE), coverRequest) } })
            list.addView(row, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = 8 })
        }
        if (games.isEmpty()) list.addView(TextView(this).apply {
            text = "Библиотека пока пуста. Импортируйте папку с играми или добавьте игру вручную."
            textSize = 16f; setTextColor(Color.LTGRAY); setPadding(8, 28, 8, 28)
        })
    }

    private fun updateControllerStatus() {
        val devices = InputDevice.getDeviceIds().mapNotNull { InputDevice.getDevice(it) }
            .filter { it.sources and (InputDevice.SOURCE_GAMEPAD or InputDevice.SOURCE_JOYSTICK) != 0 }
        status.text = if (devices.isEmpty()) "Геймпад не подключён • USB / Bluetooth поддерживаются Android"
            else "Геймпад: " + devices.joinToString { it.name }
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        if (event.source and InputDevice.SOURCE_GAMEPAD == InputDevice.SOURCE_GAMEPAD) {
            status.text = "Геймпад активен: ${InputDevice.getDevice(event.deviceId)?.name ?: "Controller"}"
        }
        return super.dispatchKeyEvent(event)
    }

    override fun dispatchGenericMotionEvent(event: MotionEvent): Boolean {
        if (event.source and InputDevice.SOURCE_JOYSTICK == InputDevice.SOURCE_JOYSTICK) {
            status.text = "Стик геймпада активен: ${InputDevice.getDevice(event.deviceId)?.name ?: "Controller"}"
        }
        return super.dispatchGenericMotionEvent(event)
    }
}
