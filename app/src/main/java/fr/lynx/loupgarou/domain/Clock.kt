package fr.lynx.loupgarou.domain

/** Horloge monotone injectable (SystemClock.elapsedRealtime en prod, valeur fixe en test). */
fun interface Clock {
    fun elapsedRealtime(): Long
}
