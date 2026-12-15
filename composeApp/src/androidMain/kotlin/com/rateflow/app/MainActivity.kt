package com.rateflow.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            App((application as RateFlowApplication).runtime.component.store)
        }
    }

    override fun onResume() {
        super.onResume()
        (application as RateFlowApplication).runtime.component.store.refresh()
    }
}