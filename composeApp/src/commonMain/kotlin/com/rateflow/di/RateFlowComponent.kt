package com.rateflow.di

import com.rateflow.data.repository.RateFlowRepository
import com.rateflow.domain.workflow.IdGenerator
import com.rateflow.domain.workflow.ProcessingWorkflow
import com.rateflow.platform.PlatformServices
import com.rateflow.presentation.RateFlowStore
import kotlinx.coroutines.CoroutineScope

class RateFlowComponent(
    repository: RateFlowRepository,
    idGenerator: IdGenerator,
    platformServices: PlatformServices,
    scope: CoroutineScope,
) {
    val workflow = ProcessingWorkflow(repository, idGenerator)
    val store = RateFlowStore(
        repository = repository,
        workflow = workflow,
        idGenerator = idGenerator,
        platformServices = platformServices,
        scope = scope,
    )
}