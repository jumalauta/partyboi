package party.jml.partyboi.sync

import arrow.core.flatten
import arrow.core.raise.either
import io.ktor.client.*
import io.ktor.client.call.*
import io.ktor.client.engine.cio.*
import io.ktor.client.plugins.*
import io.ktor.client.plugins.contentnegotiation.*
import io.ktor.client.request.*
import io.ktor.client.request.forms.*
import io.ktor.client.statement.*
import io.ktor.http.*
import io.ktor.serialization.kotlinx.json.*
import io.ktor.utils.io.*
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonPrimitive
import org.mindrot.jbcrypt.BCrypt
import org.postgresql.util.PSQLException
import party.jml.partyboi.AppServices
import party.jml.partyboi.Service
import party.jml.partyboi.data.*
import party.jml.partyboi.entries.FileDesc
import party.jml.partyboi.form.Field
import party.jml.partyboi.form.FieldPresentation
import party.jml.partyboi.signals.Signal
import party.jml.partyboi.system.AppResult
import party.jml.partyboi.system.catchResult
import party.jml.partyboi.system.encodeToStringSafe
import party.jml.partyboi.validation.NotEmpty
import party.jml.partyboi.validation.ValidURI
import party.jml.partyboi.validation.Validateable
import java.util.*
import kotlin.io.path.createTempFile
import kotlin.io.path.fileSize

enum class SyncedTable(
    val tableName: String,
    val exceptionResolver: ExceptionResolver? = null
) {
    Users("appuser", { error, row ->
        if (error is PSQLException) {
            if (error.message?.contains("appuser_name_key") == true) {
                row["name"]?.jsonPrimitive?.content?.let { name ->
                    row.plus(mapOf("name" to JsonPrimitive("$name-${randomShortId()}")))
                }
            } else if (error.message?.contains("appuser_email_key") == true) {
                row.plus(mapOf("email" to JsonNull))
            } else null
        } else null
    }),
    Compos("compo"),
    Files("file"),
    Entries("entry"),
    EntryFiles("entry_file"),
    Previews("preview"),
    Events("event"),
    Messages("message"),
    Properties("property"),
    SlideSets("slideset"),
    InfoScreenSlides("slide"),
    Triggers("trigger"),
    Votes("vote"),
    VoteKeys("votekey")
}

class SyncService(app: AppServices) : Service(app) {
    // expectedApiKey is read straight from the property table on every call. Caching it
    // would race with syncDown, which rewrites the property row through a raw INSERT and
    // can't invalidate an in-memory cache on the owning instance. BCrypt dominates the cost
    // of validating a token anyway, so the extra DB round-trip is negligible.
    private val apiKeyPropertyKey = "SyncService.apiKey"
    val remoteInstance = property<RemoteInstance?>("remoteInstance", null, private = true)

    private val db = DbSyncService(app)
    private val syncLog = SyncLogRepository(app)

    private val jsonClient = HttpClient(CIO) {
        expectSuccess = true
        install(ContentNegotiation) {
            json(
                Json {
                    ignoreUnknownKeys = false
                    isLenient = false
                }
            )
        }
    }

    private val fileClient = HttpClient(CIO) {
        expectSuccess = false
        install(HttpTimeout) {
            requestTimeoutMillis = 10 * 60_000 // 10 minutes
            connectTimeoutMillis = 30_000
            socketTimeoutMillis = 10 * 60_000
        }
        engine {
            pipelining = false
        }
    }

    suspend fun generateNewToken(): AppResult<String> = either {
        val token = randomToken()
        setApiKey(hashToken(token)).bind()
        token
    }

    suspend fun isValidToken(token: String): AppResult<Boolean> =
        getApiKey().map { hashedToken ->
            hashedToken != null && BCrypt.checkpw(token, hashedToken)
        }

    suspend fun getApiKey(): AppResult<String?> =
        app.properties.get(apiKeyPropertyKey, private = false).map { row ->
            row?.let { runCatching { Json.decodeFromString<String?>(it.json) }.getOrNull() }
        }

    private suspend fun setApiKey(hashed: String): AppResult<Unit> = either {
        val json = Json.encodeToStringSafe<String?>(hashed).bind()
        app.properties.store(apiKeyPropertyKey, private = false, json).bind()
        app.signals.emit(Signal.propertyUpdated(apiKeyPropertyKey))
    }

    suspend fun getTable(table: SyncedTable) = db.getTable(table.tableName)
    suspend fun putTable(table: Table) = either {
        // The identifier-charset check in DbSyncService alone would let a sync peer write to any
        // table (sessions, password resets, ...), so only allowlisted tables are accepted.
        val synced = SyncedTable.entries.find { it.tableName == table.table }
            ?: raise(InvalidInput("Unknown sync table '${table.table}'"))
        db.putTable(table = table, exceptionResolver = synced.exceptionResolver).bind()
    }

    suspend fun syncDown() = either {
        val instance = remoteInstance.get().bind()
        if (instance == null) {
            raise(InvalidConfiguration())
        }
        downloadAndMergeTables(instance).bind()
        downloadMissingFiles(instance).bind()
    }

    suspend fun syncUp() = either {
        val instance = remoteInstance.get().bind()
        if (instance == null) {
            raise(InvalidConfiguration())
        }
        uploadTables(instance).bind()
        uploadMissingFiles(instance).bind()
    }

    suspend fun getLog() = syncLog.getAll()

    private suspend fun downloadAndMergeTables(instance: RemoteInstance) = either {
        SyncedTable.entries.forEach { table ->
            val importedData = downloadTable(instance, table).bind()
            putTable(importedData).bind()
            log.info("Table ${table.tableName} synced successfully (${importedData.data.size} entries)")
        }
    }

    private suspend fun uploadTables(instance: RemoteInstance) = either {
        SyncedTable.entries.forEach { table ->
            val exportedData = getTable(table).bind()
            uploadTable(instance, exportedData).bind()
        }
    }

    private suspend fun downloadTable(instance: RemoteInstance, table: SyncedTable): AppResult<Table> =
        syncLog.use(TableDownSyncId(table.tableName)) {
            catchResult {
                jsonClient.get("${instance.address}/sync/table/${table.name.lowercase()}") {
                    accept(ContentType.Application.Json)
                    bearerAuth(instance.apiToken)
                }.body()
            }
        }

    private suspend fun uploadTable(instance: RemoteInstance, table: Table): AppResult<HttpResponse> =
        syncLog.use(TableUpSyncId(table.table)) {
            catchResult {
                jsonClient.post("${instance.address}/sync/table") {
                    contentType(ContentType.Application.Json)
                    bearerAuth(instance.apiToken)
                    setBody(table)
                }
            }
        }

    suspend fun getMissingFiles(): AppResult<List<FileDesc>> = either {
        val expectedFiles = app.files.getAll().bind()
        expectedFiles.filterNot { it.getStorageFile().exists() }
    }

    private suspend fun downloadMissingFiles(instance: RemoteInstance) =
        either {
            val missingFiles = getMissingFiles().bind()
            val totalSize = Filesize.humanFriendly(missingFiles.sumOf { it.size })
            log.info("Number of missing files: ${missingFiles.size} ($totalSize)")
            missingFiles
                .sortedBy { it.size }
                .forEach { file ->
                    log.info("Downloading ${file.id}: ${file.originalFilename} (${Filesize.humanFriendly(file.size)})")
                    downloadFile(instance, file).fold({
                        log.error("Error downloading ${file.id}: ${it.message}")
                    }, {
                        log.info("${file.originalFilename} downloaded")
                    })
                }
        }

    private suspend fun uploadMissingFiles(instance: RemoteInstance) =
        either {
            val missingFileIds = getListOfMissingRemoteFiles(instance).bind().fileIds.map { UUID.fromString(it) }
            val filesForUpload = app.files
                .getAll().bind()
                .filter { missingFileIds.contains(it.id) }
                .filter { it.getStorageFile().exists() }
                .sortedBy { it.size }
            log.info(
                "Remote instance is missing ${missingFileIds.size} files. We have ${filesForUpload.size} files to upload (${
                    Filesize.humanFriendly(
                        filesForUpload.sumOf { it.size })
                })"
            )
            filesForUpload.forEach { file -> uploadFile(instance, file).bind() }
        }

    private suspend fun uploadFile(instance: RemoteInstance, file: FileDesc) =
        syncLog.use(FileUploadId(file)) {
            log.info("Uploading ${file.id}: ${file.originalFilename}")
            catchResult {
                fileClient.post("${instance.address}/sync/file/${file.id}") {
                    bearerAuth(instance.apiToken)
                    setBody(
                        MultiPartFormDataContent(
                            formData {
                                append(
                                    "file",
                                    file.getChannelProvider(),
                                    Headers.build {
                                        append(HttpHeaders.ContentType, "application/octet-stream")
                                        append(
                                            HttpHeaders.ContentDisposition,
                                            "filename=\"${file.id}\""
                                        )
                                    })
                            }
                        )
                    )
                }
            }
        }

    private suspend fun downloadFile(instance: RemoteInstance, file: FileDesc): AppResult<FileDesc> =
        syncLog.use(FileDownloadId(file)) {
            catchResult {
                either {
                    val tempFile = catchResult {
                        val response = fileClient.get("${instance.address}/sync/file/${file.id}") {
                            bearerAuth(instance.apiToken)
                        }
                        val channel: ByteReadChannel = response.body()
                        val tempFile = createTempFile().toFile()

                        tempFile.outputStream().use { output ->
                            val buffer = ByteArray(DEFAULT_BUFFER_SIZE)

                            while (!channel.isClosedForRead) {
                                val bytesRead = channel.readAvailable(buffer)
                                if (bytesRead == -1) break

                                output.write(buffer, 0, bytesRead)
                                output.flush() // important for long downloads
                            }
                        }

                        val dlSize = tempFile.toPath().fileSize()
                        if (dlSize != file.size) {
                            raise(
                                SyncError(
                                    "File size mismatch: expected ${file.size} bytes (${Filesize.humanFriendly(file.size)}), got: $dlSize bytes (${
                                        Filesize.humanFriendly(dlSize)
                                    })"
                                )
                            )
                        }

                        file.checksum?.let {
                            val dlChecksum = FileChecksums.md5sum(tempFile).bind()
                            if (dlChecksum != file.checksum) {
                                raise(SyncError("Checksum mismatch: expected ${file.checksum}, got ${dlChecksum}"))
                            }
                        }

                        tempFile
                    }.bind()
                    app.files.replaceFile(file.id, tempFile).bind()
                }
            }.flatten()
        }

    private suspend fun getListOfMissingRemoteFiles(instance: RemoteInstance): AppResult<MissingFiles> =
        syncLog.use(MissingFileList()) {
            catchResult {
                jsonClient.get("${instance.address}/sync/missing-files") {
                    accept(ContentType.Application.Json)
                    bearerAuth(instance.apiToken)
                }.body()
            }
        }

    private fun hashToken(token: String): String = BCrypt.hashpw(token, BCrypt.gensalt())
}

@Serializable
data class RemoteInstance(
    // A string, not a URI: what isn't an address is refused by its check, beside the field, instead of failing
    // the whole form. It is stored as the same string as before.
    @Field("Address", presentation = FieldPresentation.url)
    @NotEmpty
    @ValidURI
    val address: String,
    @Field("Token", presentation = FieldPresentation.secret)
    @NotEmpty
    val apiToken: String,
) : Validateable<RemoteInstance> {
    companion object {
        val EMPTY = RemoteInstance("", "")
    }
}

@Serializable
data class MissingFiles(
    val fileIds: List<String>,
) {
    companion object {
        fun of(files: List<FileDesc>): MissingFiles =
            MissingFiles(
                fileIds = files.map { it.id.toString() }
            )
    }
}
