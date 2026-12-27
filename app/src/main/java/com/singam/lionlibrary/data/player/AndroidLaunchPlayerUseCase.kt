package com.singam.lionlibrary.data.player

import android.content.Intent
import android.net.Uri
import com.singam.lionlibrary.domain.usecase.LaunchPlayerUseCase

class AndroidLaunchPlayerUseCase : LaunchPlayerUseCase {

    override fun invoke(fileUri: Uri, positionMs: Long): Intent {
        return Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(fileUri, "video/*")
            // Optional millisecond offset understood by compatible external players.
            putExtra("position", positionMs.coerceIn(0, Int.MAX_VALUE.toLong()).toInt())
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_GRANT_READ_URI_PERMISSION
        }
    }
}
