package com.rateflow.app

import androidx.compose.runtime.Composable
import com.rateflow.navigation.RateFlowApp
import com.rateflow.presentation.RateFlowStore

@Composable
fun App(store: RateFlowStore) {
    RateFlowApp(store)
}