package com.rateflow.app

import android.content.Context
import app.cash.sqldelight.driver.android.AndroidSqliteDriver
import com.rateflow.data.database.RateFlowDatabase
import com.rateflow.data.repository.SqlDelightRateFlowRepository
import com.rateflow.data.repository.AndroidKeystoreSensitiveValueProtector
import com.rateflow.di.RateFlowComponent
import com.rateflow.domain.workflow.IdGenerator
import com.rateflow.platform.AndroidPlatformServices
import com.rateflow.platform.PlatformServices
import kotlinx.coroutines.CoroutineScope
import java.util.UUID

class AndroidRuntime private constructor(
    val component: RateFlowComponent,
    val repository: SqlDelightRateFlowRepository,
    val platformServices: PlatformServices,
) {
    companion object {
        fun create(context: Context, scope: CoroutineScope): AndroidRuntime {
            val driver = AndroidSqliteDriver(
                schema = RateFlowDatabase.Schema,
                context = context.applicationContext,
                name = "rateflow.db",
            )
            val repository = SqlDelightRateFlowRepository(
                RateFlowDatabase(driver),
                AndroidKeystoreSensitiveValueProtector(),
            )
            val platformServices = AndroidPlatformServices(context.applicationContext)
            return AndroidRuntime(
                component = RateFlowComponent(
                    repository = repository,
                    idGenerator = AndroidIdGenerator(),
                    platformServices = platformServices,
                    scope = scope,
                ),
                repository = repository,
                platformServices = platformServices,
            )
        }
    }
}

private class AndroidIdGenerator : IdGenerator {
    override fun create(prefix: String): String = "$prefix-${UUID.randomUUID()}"
}