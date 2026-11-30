package com.islamic.sangi.logic

/**
 * The volume buttons as a counter: the Tasbeeh page sets [onVolumeKey] while it is shown and the setting is on, and
 * MainActivity sends the volume keys to it (the volume does not change then). Null = the keys act as usual.
 */
object TasbeehKeys {
    @Volatile
    var onVolumeKey: (() -> Unit)? = null
}
