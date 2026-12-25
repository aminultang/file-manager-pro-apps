package com.hridoyit.filemanager.ui

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.runtime.staticCompositionLocalOf
import com.hridoyit.filemanager.R
import com.hridoyit.filemanager.data.FileKind
import java.io.File

/** [kinds] are the files it works on; empty means any. [screen] is set when the tool is a screen of its own. */
enum class Tool(
    @StringRes val title: Int,
    @DrawableRes val icon: Int,
    val kinds: Set<FileKind> = emptySet(),
    val many: Boolean = false,
    /** Nothing has to be chosen before it opens. */
    val direct: Boolean = false,
    val screen: Screen? = null,
) {
    SCAN(R.string.t_scan, R.drawable.ic_scan, direct = true),
    MERGE(R.string.t_merge, R.drawable.ic_merge, setOf(FileKind.PDF), many = true),
    IMAGES_PDF(R.string.t_img_pdf, R.drawable.ic_image, setOf(FileKind.IMAGE), many = true),
    PASSWORD(R.string.t_password, R.drawable.ic_lock, setOf(FileKind.PDF)),
    SPLIT(R.string.t_split, R.drawable.ic_split, setOf(FileKind.PDF)),
    COMPRESS(R.string.t_compress, R.drawable.ic_comp, setOf(FileKind.PDF)),
    SIGN(R.string.t_sign, R.drawable.ic_sign, setOf(FileKind.PDF)),
    NID(R.string.t_nid, R.drawable.ic_nid, setOf(FileKind.IMAGE), direct = true),

    OCR(R.string.t_ocr, R.drawable.ic_ocr, setOf(FileKind.IMAGE)),
    RESIZE(R.string.t_resize, R.drawable.ic_down, setOf(FileKind.IMAGE), many = true),
    CONVERT(R.string.t_convert, R.drawable.ic_conv, setOf(FileKind.IMAGE), many = true),
    QR(R.string.t_qr, R.drawable.ic_qr, direct = true),

    ZIP(R.string.t_make_zip, R.drawable.ic_zip, many = true),
    EXTRACT(R.string.t_extract, R.drawable.ic_folder, setOf(FileKind.ZIP)),
    RENAME(R.string.t_rename, R.drawable.ic_edit, many = true),
    EDITOR(R.string.t_editor, R.drawable.ic_doc, direct = true),
    DUPLICATE(R.string.t_duplicate, R.drawable.ic_copy, direct = true),

    VIDEO_EDIT(R.string.t_vedit, R.drawable.ic_cut, setOf(FileKind.VIDEO)),
    VIDEO_JOIN(R.string.t_vjoin, R.drawable.ic_merge, setOf(FileKind.VIDEO), many = true),
    VIDEO_AUDIO(R.string.t_vmp3, R.drawable.ic_ext, setOf(FileKind.VIDEO)),
    VIDEO_PLAYER(R.string.t_vplayer, R.drawable.ic_video, screen = Screen.VIDEOS),
    MUSIC(R.string.t_mp3, R.drawable.ic_audio, screen = Screen.AUDIO),

    BACKUP(R.string.t_backup, R.drawable.ic_up, screen = Screen.APPS),
    UNINSTALL(R.string.t_uninstall, R.drawable.ic_trash, screen = Screen.APPS),
    INSTALL(R.string.t_install, R.drawable.ic_app, screen = Screen.APK_FILES),
    APP_SIZE(R.string.t_appsize, R.drawable.ic_server, screen = Screen.APPS),
}

/** Opens a tool with files already chosen; every list of files uses it. */
val LocalOpenTool = staticCompositionLocalOf<(Tool, List<File>) -> Unit> { { _, _ -> } }
