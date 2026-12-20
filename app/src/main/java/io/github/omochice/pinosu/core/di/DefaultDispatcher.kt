package io.github.omochice.pinosu.core.di

import javax.inject.Qualifier

/** Qualifies the coroutine dispatcher that CPU-bound work runs on */
@Qualifier annotation class DefaultDispatcher
