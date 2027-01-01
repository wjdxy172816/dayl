package com.dayl.core.settings

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart

fun Flow<AppSettings>.themeModeReadings(): Flow<ThemeMode?> =
    map<AppSettings, ThemeMode?> { it.themeMode }.onStart { emit(null) }
