package com.paperly.app.core.ui

import android.view.KeyEvent

/**
 * Lets the open EPUB reader take the volume keys for page turns. The reader sets [handler] while it is on screen
 * (true = forward); with no handler the keys behave as usual. Both key-down and key-up are swallowed while it is
 * set, so the volume never changes; a held key turns one page only.
 */
object VolumeKeyPaging {
    @Volatile
    var handler: ((forward: Boolean) -> Unit)? = null

    fun dispatch(event: KeyEvent): Boolean {
        val turn = handler ?: return false
        val forward = when (event.keyCode) {
            KeyEvent.KEYCODE_VOLUME_DOWN -> true
            KeyEvent.KEYCODE_VOLUME_UP -> false
            else -> return false
        }
        if (event.action == KeyEvent.ACTION_DOWN && event.repeatCount == 0) turn(forward)
        return true
    }
}
