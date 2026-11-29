package com.example.fluxio.transfer.upload

object OutageRetry {
    fun shouldRetry(message: String?): Boolean {
        val status = Regex("HTTP (\\d{3})").find(message.orEmpty())?.groupValues?.get(1)?.toIntOrNull()
            ?: return true // connection reset, DNS, timeout, or backend unavailable
        return status == 403 || status == 408 || status == 429 || status >= 500
    }
}
