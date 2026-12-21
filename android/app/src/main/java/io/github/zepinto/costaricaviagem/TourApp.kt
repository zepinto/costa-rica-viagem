package io.github.zepinto.costaricaviagem

import android.app.Application

class TourApp : Application() {
    lateinit var tour: Tour
        private set

    override fun onCreate() {
        super.onCreate()
        tour = loadTour(this)
        TourState.loadPlayed(this)
    }
}
