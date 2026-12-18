package party.jml.partyboi.entries

import arrow.core.Either
import arrow.core.raise.either
import arrow.core.raise.ensureNotNull
import com.sksamuel.scrimage.ImmutableImage
import com.sksamuel.scrimage.nio.JpegWriter
import kotliquery.Row
import kotliquery.queryOf
import org.apache.commons.compress.archivers.zip.ZipFile
import party.jml.partyboi.AppServices
import party.jml.partyboi.data.NotFound
import party.jml.partyboi.data.Notice
import party.jml.partyboi.data.ValidationError
import party.jml.partyboi.db.exec
import party.jml.partyboi.db.one
import party.jml.partyboi.form.FileUpload
import party.jml.partyboi.form.Label
import party.jml.partyboi.system.AppResult
import party.jml.partyboi.system.createTemporaryFile
import party.jml.partyboi.system.useTempFile
import party.jml.partyboi.validation.NotEmpty
import party.jml.partyboi.validation.Validateable
import party.jml.partyboi.workqueue.GeneratePreviewForAudio
import party.jml.partyboi.workqueue.GeneratePreviewForVideo
import java.awt.image.BufferedImage
import java.nio.file.Path
import java.util.*

class PreviewRepository(val app: AppServices) {
    private val videoExtensions = FileFormatCategory.video.formats().flatMap { it.extensions }.toSet()

    fun scanForScreenshotSource(file: FileDesc): Path? {
        if (file.type == FileDesc.IMAGE) {
            return file.getStorageFile().toPath()
        }
        if (file.type == FileDesc.ZIP_ARCHIVE) {
            return ZipFile.builder()
                .setFile(file.getStorageFile())
                .get()
                .use { zip ->
                    zip.entries.iterator().asSequence()
                        .filter { FileDesc.getType(it.name) == FileDesc.IMAGE }
                        .map { it to heuristicsScore(it.name) }
                        .sortedBy { -it.second }
                        .firstOrNull()
                        ?.let { (entry, _) ->
                            val tempFile = createTemporaryFile().toPath()
                            zip.getInputStream(entry).use { inputStream ->
                                tempFile.toFile().outputStream().use { outputStream ->
                                    inputStream.transferTo(outputStream)
                                }
                            }
                            tempFile
                        }
                }
        }
        return null
    }

    suspend fun store(entryId: UUID, source: Path): AppResult<Unit> = either {
        // Normalize to plain RGB: JpegWriter cannot encode every color model an uploaded
        // image may decode to (e.g. 16-bit channels), and a decode failure must surface as a
        // form error instead of an exception.
        val inputImage = Either.catch {
            ImmutableImage.loader().fromPath(source).copy(BufferedImage.TYPE_INT_RGB)
        }.mapLeft {
            ValidationError("file", "Unsupported or broken image file", source.fileName.toString())
        }.bind()
        val writer = JpegWriter()
        useTempFile { thumbnailImage ->
            inputImage.scaleToHeight(400).output(writer, thumbnailImage)
            useTempFile { previewImage ->
                inputImage.output(writer, previewImage)
                storeAssets(
                    entryId = entryId,
                    thumbnailFile = thumbnailImage,
                    previewFile = previewImage,
                    thumbnailFilename = "screenshot-${entryId}-thumbnail.jpg",
                    previewFilename = "screenshot-${entryId}.jpg",
                ).bind()
            }
        }
    }

    suspend fun store(entryId: UUID, upload: FileUpload): AppResult<Unit> = either {
        useTempFile { tempFile ->
            upload.write(tempFile).bind()
            store(entryId, tempFile).bind()
        }
    }

    suspend fun get(entryId: UUID): AppResult<Preview> = either {
        val entry = getPreviewEntry(entryId).bind()
        val previewFileDesc = entry.previewFileId?.let { app.files.getById(it).bind() }
        Preview(
            entryId = entryId,
            systemPath = app.files.getStorageFile(entry.fileId).toPath(),
            previewFilePath = entry.previewFileId?.let { app.files.getStorageFile(it).toPath() },
            previewFileIsVideo = previewFileDesc?.extension in videoExtensions,
            previewAudioFilePath = entry.previewAudioFileId?.let { app.files.getStorageFile(it).toPath() },
            thumbnailFileId = entry.fileId,
            previewFileId = entry.previewFileId ?: entry.fileId,
            previewAudioFileId = entry.previewAudioFileId,
        )
    }

    // Re-run preview generation from the entry's latest uploaded file. Backfill for
    // entries whose automatic preview generation failed or was never triggered
    // (e.g. video formats that were unsupported at upload time).
    suspend fun regenerate(entryId: UUID): AppResult<String> = either {
        val file = app.files.getLatest(entryId, originalsOnly = true).bind()
        val screenshotSource = scanForScreenshotSource(file)
        if (screenshotSource != null) {
            store(entryId, screenshotSource).bind()
            "Preview made from ${file.originalFilename}"
        } else {
            val video = FileFormatCategory.video.formats().flatMap { it.extensions }
            val streamingAudio = FileFormatCategory.streamingAudio.formats().flatMap { it.extensions }
            when (file.extension) {
                in video -> {
                    app.workQueue.addTask(GeneratePreviewForVideo(file))
                    "The preview of ${file.originalFilename} is being made"
                }

                in streamingAudio -> {
                    app.workQueue.addTask(GeneratePreviewForAudio(file))
                    "The preview of ${file.originalFilename} is being made"
                }

                else -> raise(Notice("A preview can’t be made from ${file.originalFilename}. Upload one instead."))
            }
        }
    }

    suspend fun getEntryPreviews(entries: List<EntryBase>): List<Preview> =
        getEntryPreviewsById(entries.map { it.id })

    suspend fun getEntryPreviewsById(entryIds: List<UUID>): List<Preview> =
        entryIds
            .map { app.previews.get(it) }
            .flatMap { it.fold({ emptyList() }, { listOf(it) }) }

    suspend fun getFile(entryId: UUID): AppResult<Path> = either {
        val entry = getPreviewEntry(entryId).bind()
        app.files.getStorageFile(entry.fileId).toPath()
    }

    suspend fun getThumbnailFileDesc(entryId: UUID): AppResult<FileDesc> = either {
        val entry = getPreviewEntry(entryId).bind()
        app.files.getById(entry.fileId).bind()
    }

    suspend fun getPreviewFileDesc(entryId: UUID): AppResult<FileDesc> = either {
        val entry = getPreviewEntry(entryId).bind()
        val fileId = entry.previewFileId ?: entry.fileId
        app.files.getById(fileId).bind()
    }

    suspend fun getPreviewAudioFileDesc(entryId: UUID): AppResult<FileDesc> = either {
        val entry = getPreviewEntry(entryId).bind()
        val fileId = ensureNotNull(entry.previewAudioFileId) { NotFound("Audio preview is missing") }
        app.files.getById(fileId).bind()
    }

    suspend fun storeAssets(
        entryId: UUID,
        thumbnailFile: Path,
        previewFile: Path,
        thumbnailFilename: String,
        previewFilename: String,
    ): AppResult<Unit> = either {
        val thumbnailDesc = app.files.store(
            tempFile = thumbnailFile.toFile(),
            originalFilename = thumbnailFilename,
            processed = true,
        ).bind()
        val previewDesc = app.files.store(
            tempFile = previewFile.toFile(),
            originalFilename = previewFilename,
            processed = true,
        ).bind()
        savePreviewEntry(
            entryId = entryId,
            fileId = thumbnailDesc.id,
            previewFileId = previewDesc.id,
        ).bind()
    }

    suspend fun storeAudioPreview(
        entryId: UUID,
        audioFile: Path,
        audioFilename: String,
        waveformThumbnailFile: Path,
        waveformPreviewFile: Path,
        waveformThumbnailFilename: String,
        waveformPreviewFilename: String,
    ): AppResult<Unit> = either {
        val audioDesc = app.files.store(
            tempFile = audioFile.toFile(),
            originalFilename = audioFilename,
            processed = true,
        ).bind()
        val waveformThumbnailDesc = app.files.store(
            tempFile = waveformThumbnailFile.toFile(),
            originalFilename = waveformThumbnailFilename,
            processed = true,
        ).bind()
        val waveformPreviewDesc = app.files.store(
            tempFile = waveformPreviewFile.toFile(),
            originalFilename = waveformPreviewFilename,
            processed = true,
        ).bind()
        saveAudioPreviewEntry(
            entryId = entryId,
            waveformThumbnailFileId = waveformThumbnailDesc.id,
            waveformPreviewFileId = waveformPreviewDesc.id,
            audioFileId = audioDesc.id,
        ).bind()
    }

    private suspend fun getPreviewEntry(entryId: UUID): AppResult<PreviewEntry> =
        app.db.use {
            one(
                queryOf(
                    "SELECT * FROM preview WHERE entry_id = ?",
                    entryId
                ).map(PreviewEntry.fromRow)
            )
        }

    private suspend fun savePreviewEntry(entryId: UUID, fileId: UUID, previewFileId: UUID?): AppResult<Unit> =
        app.db.use {
            exec(
                queryOf(
                    """
                    INSERT INTO preview (entry_id, file_id, preview_file_id)
                    VALUES (?, ?, ?)
                    ON CONFLICT(entry_id) DO UPDATE SET
                        file_id = EXCLUDED.file_id,
                        preview_file_id = EXCLUDED.preview_file_id
                    """.trimIndent(),
                    entryId,
                    fileId,
                    previewFileId,
                )
            )
        }

    // Insert waveform thumbnail/preview only when the entry has no preview row yet — if a row
    // already exists (e.g. the user uploaded a cover image), keep their thumbnail and preview
    // file and only update the audio column.
    private suspend fun saveAudioPreviewEntry(
        entryId: UUID,
        waveformThumbnailFileId: UUID,
        waveformPreviewFileId: UUID,
        audioFileId: UUID,
    ): AppResult<Unit> =
        app.db.use {
            exec(
                queryOf(
                    """
                    INSERT INTO preview (entry_id, file_id, preview_file_id, preview_audio_file_id)
                    VALUES (?, ?, ?, ?)
                    ON CONFLICT(entry_id) DO UPDATE SET
                        preview_audio_file_id = EXCLUDED.preview_audio_file_id
                    """.trimIndent(),
                    entryId,
                    waveformThumbnailFileId,
                    waveformPreviewFileId,
                    audioFileId,
                )
            )
        }

    private fun heuristicsScore(filename: String): Int {
        val magicWords = mapOf(
            "final" to 5,
            "screenshot" to 4,
            "preview" to 3,
            "thumbnail" to 3,
        )
        val lcName = filename.lowercase()
        return magicWords.map { (key, value) -> if (lcName.contains(key)) value else 0 }.sum()
    }
}

data class Preview(
    val entryId: UUID,
    val systemPath: Path,
    val previewFilePath: Path? = null,
    val previewFileIsVideo: Boolean = false,
    val previewAudioFilePath: Path? = null,
    // The stored files the addresses show. Each address names its file (?v=), so a new preview is a new address and a
    // browser's long cache of the old picture never stands in for it.
    val thumbnailFileId: UUID,
    val previewFileId: UUID,
    val previewAudioFileId: UUID? = null,
) {
    fun externalUrl() = "/entries/$entryId/preview-thumbnail?v=$thumbnailFileId"
    fun externalPreviewFileUrl() = "/entries/$entryId/preview-file?v=$previewFileId"
    fun externalPreviewAudioFileUrl() = "/entries/$entryId/preview-audio?v=$previewAudioFileId"
}

data class NewPreview(
    @Label("New preview")
    @NotEmpty
    val file: FileUpload
) : Validateable<NewPreview> {
    companion object {
        val Empty = NewPreview(FileUpload.Empty)
    }
}

data class PreviewEntry(
    val entryId: UUID,
    val fileId: UUID,
    val previewFileId: UUID?,
    val previewAudioFileId: UUID?,
) {
    companion object {
        val fromRow: (Row) -> PreviewEntry = { row ->
            PreviewEntry(
                entryId = row.uuid("entry_id"),
                fileId = row.uuid("file_id"),
                previewFileId = row.uuidOrNull("preview_file_id"),
                previewAudioFileId = row.uuidOrNull("preview_audio_file_id"),
            )
        }
    }
}