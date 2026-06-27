package com.xiaoyi.mhp3qst.data

import android.os.Parcelable
import kotlinx.parcelize.Parcelize

/**
 * A managed distribution quest ("配信任务").
 *
 * @property name   The user-given display name (unique within the app).
 * @property dirName The internal directory name backing this quest (sanitized
 *                   from [name], guaranteed filesystem-safe and unique).
 * @property iconPath Optional cached path to the quest's ICON0.PNG for display.
 * @property isActive Whether this is currently the active quest in the workspace.
 */
@Parcelize
data class Quest(
    val name: String,
    val dirName: String,
    val iconPath: String? = null,
    val isActive: Boolean = false
) : Parcelable
