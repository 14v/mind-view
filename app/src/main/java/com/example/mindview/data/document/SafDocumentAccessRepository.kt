package com.example.mindview.data.document

import android.content.ContentResolver
import android.content.Context
import android.content.Intent
import android.database.Cursor
import android.net.Uri
import android.provider.OpenableColumns
import com.example.mindview.di.IoDispatcher
import com.example.mindview.domain.model.DocumentMetadata
import com.example.mindview.domain.repository.DocumentAccessRepository
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext
import javax.inject.Inject

/** [DocumentAccessRepository] backed by the Storage Access Framework. */
class SafDocumentAccessRepository @Inject constructor(
    @ApplicationContext context: Context,
    @IoDispatcher private val ioDispatcher: CoroutineDispatcher,
) : DocumentAccessRepository {

    private val contentResolver: ContentResolver = context.applicationContext.contentResolver

    override suspend fun persistAccess(uri: String): Boolean = withContext(ioDispatcher) {
        runCatching {
            contentResolver.takePersistableUriPermission(
                Uri.parse(uri),
                Intent.FLAG_GRANT_READ_URI_PERMISSION,
            )
        }.isSuccess
    }

    override suspend fun releaseAccess(uri: String) {
        withContext(ioDispatcher) {
            runCatching {
                contentResolver.releasePersistableUriPermission(
                    Uri.parse(uri),
                    Intent.FLAG_GRANT_READ_URI_PERMISSION,
                )
            }
        }
    }

    override suspend fun readMetadata(uri: String): DocumentMetadata? = withContext(ioDispatcher) {
        runCatching {
            contentResolver.query(Uri.parse(uri), METADATA_COLUMNS, null, null, null)
                ?.use { cursor -> cursor.readMetadata(uri) }
        }.getOrNull()
    }

    private fun Cursor.readMetadata(uri: String): DocumentMetadata? {
        if (!moveToFirst()) return null
        val nameIndex = getColumnIndex(OpenableColumns.DISPLAY_NAME)
        val sizeIndex = getColumnIndex(OpenableColumns.SIZE)
        val name = if (nameIndex >= 0 && !isNull(nameIndex)) getString(nameIndex) else null
        val size = if (sizeIndex >= 0 && !isNull(sizeIndex)) getLong(sizeIndex) else null
        return DocumentMetadata(
            name = name ?: Uri.parse(uri).lastPathSegment.orEmpty().substringAfterLast('/'),
            sizeBytes = size,
        )
    }

    private companion object {
        val METADATA_COLUMNS = arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE)
    }
}
