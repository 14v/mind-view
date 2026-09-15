package com.example.mindview.domain.model

import kotlinx.serialization.Serializable

/**
 * A document the user has opened, identified by a persistable SAF content URI.
 *
 * Kept as a [String] rather than an `android.net.Uri` so the domain layer stays free of
 * framework types and the model can be serialized straight into storage.
 */
@Serializable
data class DocumentRef(
    val uri: String,
    val name: String,
    val sizeBytes: Long?,
    val lastOpenedAt: Long,
)
