package com.hridoyit.filemanager.ui

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import com.hridoyit.filemanager.R

/** Every place in the app. [step] says in which build step an unfinished one arrives. */
enum class Screen(@StringRes val title: Int, @DrawableRes val picture: Int, val step: Int = 0) {
    HOME(R.string.home, R.drawable.il_folder),
    TOOLS(R.string.tools, R.drawable.il_app),
    THEME(R.string.theme, R.drawable.il_folder),
    LANGUAGE(R.string.language, R.drawable.il_folder),

    FILES(R.string.files, R.drawable.il_folder, 2),
    SEARCH(R.string.search, R.drawable.il_doc, 2),
    IMAGES(R.string.cat_images, R.drawable.il_image, 2),
    VIDEOS(R.string.cat_videos, R.drawable.il_video, 2),
    AUDIO(R.string.cat_audio, R.drawable.il_audio, 2),
    DOCUMENTS(R.string.cat_docs, R.drawable.il_doc, 2),
    DOWNLOADS(R.string.cat_downloads, R.drawable.il_downloads, 2),
    NEW_FILES(R.string.cat_new, R.drawable.il_clock, 2),
    FAVOURITE(R.string.favourite, R.drawable.il_folder, 2),
    RECYCLE_BIN(R.string.recycle_bin, R.drawable.il_trash, 2),
    CLEANER(R.string.cleaner, R.drawable.il_trash, 3),
    APPS(R.string.cat_apps, R.drawable.il_app, 3),
    VAULT(R.string.cat_vault, R.drawable.il_lock, 5),
    CLOUD(R.string.cloud, R.drawable.il_doc, 6),
    TRANSFER(R.string.transfer_pc, R.drawable.il_phone, 6),
    PHONE_SHARE(R.string.phone_share, R.drawable.il_phone, 6),
    TOOL_STEP_3(R.string.tools, R.drawable.il_app, 3),
    TOOL_STEP_4(R.string.tools, R.drawable.il_doc, 4),
    TOOL_STEP_5(R.string.tools, R.drawable.il_video, 5),
}
