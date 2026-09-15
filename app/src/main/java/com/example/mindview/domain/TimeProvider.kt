package com.example.mindview.domain

/**
 * Wall-clock time, injected instead of called directly so use cases stay deterministic in tests.
 */
fun interface TimeProvider {
    fun nowMillis(): Long
}
