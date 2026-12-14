package com.example.taskflow.data

import com.example.taskflow.R

object AvatarHelper {
    val avatarResIds = listOf(
        R.drawable.ic_avatar_1,
        R.drawable.ic_avatar_2,
        R.drawable.ic_avatar_3,
        R.drawable.ic_avatar_4,
        R.drawable.ic_avatar_5,
        R.drawable.ic_avatar_6
    )

    fun getAvatarRes(index: Int): Int {
        return avatarResIds.getOrElse(index) { R.drawable.ic_avatar_1 }
    }
}
