package io.github.omochice.pinosu.core.di

import javax.inject.Qualifier

/** Qualifies the coroutine dispatcher that blocking I/O runs on */
@Qualifier annotation class IoDispatcher
