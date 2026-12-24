package com.astra.mobile.memory

import java.util.UUID

data class AstraNote(
    val id: String = UUID.randomUUID().toString(),
    val content: String,
    val needsCloudMatch: Boolean = false
)
