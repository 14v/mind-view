package com.example.mindview.domain.model

/** Display information read from the content provider that owns a document. */
data class DocumentMetadata(
    val name: String,
    val sizeBytes: Long?,
)
