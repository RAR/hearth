package com.rar.hearth.voice

/**
 * Push [size] samples through [write] (offset, length -> count written), resuming short writes.
 * Returns false once [write] stops making progress, true when everything was written or [alive]
 * went false (a deliberate stop is not a failure).
 *
 * AudioTrack.write reports a dead audio server as a NEGATIVE return, not an exception. Adding
 * that to an offset walks it backwards and spins forever in silence, so any non-positive result
 * must end the loop and let the caller rebuild the track.
 */
internal fun writeFully(size: Int, alive: () -> Boolean, write: (Int, Int) -> Int): Boolean {
    var off = 0
    while (off < size && alive()) {
        val n = write(off, size - off)
        if (n <= 0) return !alive()
        off += n
    }
    return true
}
