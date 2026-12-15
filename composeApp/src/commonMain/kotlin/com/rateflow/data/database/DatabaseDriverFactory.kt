package com.rateflow.data.database

import app.cash.sqldelight.db.SqlDriver

fun interface DatabaseDriverFactory {
    fun createDriver(): SqlDriver
}

fun createDatabase(driverFactory: DatabaseDriverFactory): RateFlowDatabase =
    RateFlowDatabase(driverFactory.createDriver())