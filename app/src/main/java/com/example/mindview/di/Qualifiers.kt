package com.example.mindview.di

import javax.inject.Qualifier

/** Marks the dispatcher used for disk and content-provider work. */
@Qualifier
@Retention(AnnotationRetention.BINARY)
annotation class IoDispatcher
