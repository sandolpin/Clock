package com.sandolpin.clock

import android.app.Application
import dagger.hilt.android.HiltAndroidApp

/**
 * アプリ全体の入口。
 * @HiltAndroidApp を付けると、Hilt が依存性注入のための土台コードを自動生成する。
 */
@HiltAndroidApp
class ClockApplication : Application()
