package com.rateflow.app

import android.app.Application
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import com.rateflow.app.retention.RetentionCleanupWorker

class RateFlowApplication : Application() {
    private val applicationScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    lateinit var runtime: AndroidRuntime
        private set

    override fun onCreate() {
        super.onCreate()
        runtime = AndroidRuntime.create(this, applicationScope)
        RetentionCleanupWorker.schedule(this)
    }
}