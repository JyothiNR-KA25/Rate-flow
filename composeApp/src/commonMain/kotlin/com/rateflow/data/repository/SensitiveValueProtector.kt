package com.rateflow.data.repository

interface SensitiveValueProtector {
    fun protect(value: String): String
    fun reveal(value: String): String
}

object PlaintextSensitiveValueProtector : SensitiveValueProtector {
    override fun protect(value: String): String = value
    override fun reveal(value: String): String = value
}