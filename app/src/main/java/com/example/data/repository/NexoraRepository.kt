package com.example.data.repository

import android.content.Context
import com.example.R
import com.example.data.model.AppLanguage
import com.example.data.model.AppNotification
import com.example.data.model.ChatMessage
import com.example.data.model.Conversation
import com.example.data.model.GeneratedImageRecord
import com.example.data.model.NotificationCategory
import com.example.data.model.Project
import com.example.data.model.ProjectFile
import com.example.data.model.ProjectStatus
import com.example.data.model.ProjectType
import com.example.data.model.ResearchReport
import com.example.data.model.ThemeMode
import com.example.data.model.UsageRecord
import com.example.data.model.UserProfile
import com.example.data.remote.OperationType
import com.example.data.remote.handleFirestoreError
import com.example.security.isFirebaseConfigured
import com.example.update.AppReleaseMetadata
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.tasks.await
import java.util.UUID

private object LocalWorkspaceStore {
    val profile = MutableStateFlow(
        UserProfile(
            id = "local_openrouter_user",
            userId = "local_openrouter_user",
            displayName = "OpenRouter Workspace",
            email = "Local Mode • Add GOOGLE_SERVICES_JSON for Cloud Sync",
            defaultModelId = "google/gemini-2.5-flash",
            createdAt = Timestamp.now(),
            updatedAt = Timestamp.now()
        )
    )
    val conversations = MutableStateFlow<List<Conversation>>(emptyList())
    val messagesByConversation = MutableStateFlow<Map<String, List<ChatMessage>>>(emptyMap())
    val projects = MutableStateFlow<List<Project>>(emptyList())
    val filesByProject = MutableStateFlow<Map<String, List<ProjectFile>>>(emptyMap())
    val notifications = MutableStateFlow(
        listOf(
            AppNotification(
                id = "local_welcome",
                title = "OpenRouter Local Mode Active",
                body = "Nexora AI launched in Local Mode because google-services.json is not bundled in this APK. Configure your OpenRouter key in Models & OpenRouter to start building.",
                category = NotificationCategory.SYSTEM.name,
                read = false,
                createdAt = Timestamp.now()
            )
        )
    )
    val usageRecords = MutableStateFlow<List<UsageRecord>>(emptyList())
    val generatedImages = MutableStateFlow<List<GeneratedImageRecord>>(emptyList())
    val researchReports = MutableStateFlow<List<ResearchReport>>(emptyList())

    fun clear() {
        conversations.value = emptyList()
        messagesByConversation.value = emptyMap()
        projects.value = emptyList()
        filesByProject.value = emptyMap()
        notifications.value = emptyList()
        usageRecords.value = emptyList()
        generatedImages.value = emptyList()
        researchReports.value = emptyList()
        profile.value = UserProfile(
            id = "local_openrouter_user",
            userId = "local_openrouter_user",
            displayName = "OpenRouter Workspace",
            email = "Local Mode • OpenRouter Ready",
            defaultModelId = "google/gemini-2.5-flash",
            createdAt = Timestamp.now(),
            updatedAt = Timestamp.now()
        )
    }
}

class NexoraRepository(
    private val db: FirebaseFirestore?,
    private val auth: FirebaseAuth?
) {
    constructor(context: Context) : this(
        db = if (isFirebaseConfigured(context)) {
            runCatching {
                FirebaseFirestore.getInstance(
                    context.applicationContext.getString(R.string.firestore_database_id)
                )
            }.getOrNull()
        } else {
            null
        },
        auth = if (isFirebaseConfigured(context)) {
            runCatching { Firebase.auth }.getOrNull()
        } else {
            null
        }
    )

    private fun requireCloudDb(): FirebaseFirestore =
        db ?: throw IllegalStateException("Cloud Firestore is unavailable in Local Mode.")

    private fun requireUserId(): String {
        return auth?.currentUser?.uid?.takeIf { it.isNotBlank() }
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
    }

    private fun <T> Flow<T>.logAndRethrow(uid: String, op: OperationType, path: String): Flow<T> =
        this.catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val exceptionToLog = firestoreError ?: (error as? Exception)
            if (exceptionToLog != null && auth?.currentUser?.uid == uid) {
                handleFirestoreError(exceptionToLog, op, path)
            }
            throw error
        }

    // --- USER PROFILE ---

    suspend fun ensureUserProfile(user: FirebaseUser): Result<Unit> {
        val cloudDb = db ?: return Result.success(Unit)
        val path = "users/${user.uid}"
        return try {
            val docRef = cloudDb.collection("users").document(user.uid)
            val snap = docRef.get().await()
            if (!snap.exists()) {
                val safeName = (user.displayName ?: "Nexora Architect").take(80).ifBlank { "Nexora User" }
                val safeEmail = (user.email ?: "").take(120)
                val payload = mapOf(
                    "userId" to user.uid,
                    "displayName" to safeName,
                    "email" to safeEmail,
                    "photoUrl" to user.photoUrl?.toString()?.take(500),
                    "preferredTheme" to ThemeMode.DARK.name,
                    "preferredLanguage" to AppLanguage.EN.name,
                    "defaultModelId" to "gemini-4-hydrogen",
                    "notificationsEnabled" to true,
                    "totalRequests" to 0L,
                    "totalEstimatedTokens" to 0L,
                    "totalErrors" to 0L,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }
                docRef.set(payload).await()

                addNotification(
                    title = "Welcome to Nexora AI",
                    body = "Workspace initialized with Firebase AI Logic & Cloud Sync.",
                    category = NotificationCategory.SYSTEM
                )
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    fun observeUserProfile(userId: String): Flow<UserProfile?> {
        val cloudDb = db ?: return LocalWorkspaceStore.profile
        return flow {
            val path = "users/$userId"
            emitAll(
                cloudDb.collection("users").document(userId)
                    .snapshots()
                    .map { it.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                    .logAndRethrow(userId, OperationType.GET, path)
            )
        }
    }

    suspend fun updateUserPreferences(
        userId: String,
        displayName: String? = null,
        theme: ThemeMode? = null,
        language: AppLanguage? = null,
        defaultModelId: String? = null,
        notificationsEnabled: Boolean? = null
    ): Result<Unit> {
        val cloudDb = db
        if (cloudDb == null) {
            LocalWorkspaceStore.profile.update { current ->
                current.copy(
                    displayName = displayName?.trim()?.take(80)?.takeIf { it.isNotBlank() } ?: current.displayName,
                    preferredTheme = theme?.name ?: current.preferredTheme,
                    preferredLanguage = language?.name ?: current.preferredLanguage,
                    defaultModelId = defaultModelId?.take(80)?.takeIf { it.isNotBlank() } ?: current.defaultModelId,
                    notificationsEnabled = notificationsEnabled ?: current.notificationsEnabled,
                    updatedAt = Timestamp.now()
                )
            }
            return Result.success(Unit)
        }

        val path = "users/$userId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Cross-user write refused." }
            val updates = mutableMapOf<String, Any>(
                "updatedAt" to FieldValue.serverTimestamp()
            )
            displayName?.trim()?.take(80)?.takeIf { it.isNotBlank() }?.let { updates["displayName"] = it }
            theme?.let { updates["preferredTheme"] = it.name }
            language?.let { updates["preferredLanguage"] = it.name }
            defaultModelId?.take(80)?.takeIf { it.isNotBlank() }?.let { updates["defaultModelId"] = it }
            notificationsEnabled?.let { updates["notificationsEnabled"] = it }

            cloudDb.collection("users").document(uid).update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // --- CONVERSATIONS & MESSAGES ---

    fun observeConversations(userId: String): Flow<List<Conversation>> {
        val cloudDb = db ?: return LocalWorkspaceStore.conversations
        return flow {
            val path = "users/$userId/conversations"
            emitAll(
                cloudDb.collection("users").document(userId).collection("conversations")
                    .orderBy("updatedAt", Query.Direction.DESCENDING)
                    .snapshots()
                    .map { snap -> snap.toObjects(Conversation::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                    .logAndRethrow(userId, OperationType.LIST, path)
            )
        }
    }

    fun observeMessages(userId: String, conversationId: String): Flow<List<ChatMessage>> {
        val cloudDb = db
        if (cloudDb == null) {
            return LocalWorkspaceStore.messagesByConversation.map { it[conversationId].orEmpty() }
        }
        return flow {
            val path = "users/$userId/conversations/$conversationId/messages"
            emitAll(
                cloudDb.collection("users").document(userId)
                    .collection("conversations").document(conversationId)
                    .collection("messages")
                    .orderBy("createdAt", Query.Direction.ASCENDING)
                    .snapshots()
                    .map { snap -> snap.toObjects(ChatMessage::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                    .logAndRethrow(userId, OperationType.LIST, path)
            )
        }
    }

    suspend fun createConversation(
        title: String,
        modelId: String,
        providerName: String,
        language: AppLanguage
    ): Result<String> {
        val cloudDb = db
        if (cloudDb == null) {
            val id = "conv_${UUID.randomUUID()}"
            val now = Timestamp.now()
            val conv = Conversation(
                id = id,
                title = title.trim().take(120).ifBlank { "New Conversation" },
                modelId = modelId.take(80).ifBlank { "google/gemini-2.5-flash" },
                providerName = providerName.take(60).ifBlank { "OpenRouter API" },
                language = language.name,
                lastMessagePreview = "",
                messageCount = 0L,
                createdAt = now,
                updatedAt = now
            )
            LocalWorkspaceStore.conversations.update { listOf(conv) + it }
            return Result.success(id)
        }

        var path = "users/unknown/conversations"
        return try {
            val uid = requireUserId()
            val docRef = cloudDb.collection("users").document(uid).collection("conversations").document()
            path = docRef.path
            val payload = mapOf(
                "title" to title.trim().take(120).ifBlank { "New Conversation" },
                "modelId" to modelId.take(80).ifBlank { "gemini-4-hydrogen" },
                "providerName" to providerName.take(60).ifBlank { "Firebase AI Logic" },
                "language" to language.name,
                "lastMessagePreview" to "",
                "messageCount" to 0L,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun renameConversation(conversationId: String, newTitle: String): Result<Unit> {
        val cloudDb = db
        if (cloudDb == null) {
            val safeTitle = newTitle.trim().take(120)
            if (safeTitle.isBlank()) return Result.failure(IllegalArgumentException("Title cannot be blank"))
            LocalWorkspaceStore.conversations.update { list ->
                list.map {
                    if (it.id == conversationId) it.copy(title = safeTitle, updatedAt = Timestamp.now()) else it
                }
            }
            return Result.success(Unit)
        }

        var path = "conversations/$conversationId"
        return try {
            val uid = requireUserId()
            val safeTitle = newTitle.trim().take(120)
            require(safeTitle.isNotBlank()) { "Title cannot be blank" }
            val docRef = cloudDb.collection("users").document(uid).collection("conversations").document(conversationId)
            path = docRef.path
            docRef.update(
                mapOf(
                    "title" to safeTitle,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteConversation(conversationId: String): Result<Unit> {
        val cloudDb = db
        if (cloudDb == null) {
            LocalWorkspaceStore.conversations.update { list -> list.filterNot { it.id == conversationId } }
            LocalWorkspaceStore.messagesByConversation.update { it - conversationId }
            return Result.success(Unit)
        }

        var path = "conversations/$conversationId"
        return try {
            val uid = requireUserId()
            val convRef = cloudDb.collection("users").document(uid).collection("conversations").document(conversationId)
            path = convRef.path
            val msgs = convRef.collection("messages").get().await()
            val batch = cloudDb.batch()
            msgs.documents.forEach { batch.delete(it.reference) }
            batch.delete(convRef)
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun appendMessage(
        conversationId: String,
        role: String,
        content: String,
        modelId: String? = null,
        attachmentName: String? = null,
        attachmentMime: String? = null
    ): Result<String> {
        val cloudDb = db
        if (cloudDb == null) {
            val safeContent = content.take(30000).ifBlank { "(empty)" }
            val estTokens = (safeContent.length / 4L).coerceAtLeast(1L)
            val msgId = "msg_${UUID.randomUUID()}"
            val msg = ChatMessage(
                id = msgId,
                role = role,
                content = safeContent,
                modelId = modelId?.take(80),
                attachmentName = attachmentName?.take(200),
                attachmentMime = attachmentMime?.take(100),
                estimatedTokens = estTokens,
                createdAt = Timestamp.now()
            )
            LocalWorkspaceStore.messagesByConversation.update { map ->
                map + (conversationId to (map[conversationId].orEmpty() + msg))
            }
            LocalWorkspaceStore.conversations.update { list ->
                val updated = list.map {
                    if (it.id == conversationId) {
                        it.copy(
                            lastMessagePreview = safeContent.replace('\n', ' ').take(280),
                            messageCount = it.messageCount + 1L,
                            updatedAt = Timestamp.now()
                        )
                    } else {
                        it
                    }
                }
                updated.sortedByDescending { it.updatedAt?.seconds ?: 0L }
            }
            return Result.success(msgId)
        }

        var path = "conversations/$conversationId/messages"
        return try {
            val uid = requireUserId()
            val convRef = cloudDb.collection("users").document(uid).collection("conversations").document(conversationId)
            val msgRef = convRef.collection("messages").document()
            path = msgRef.path

            val safeContent = content.take(30000).ifBlank { "(empty)" }
            val estTokens = (safeContent.length / 4L).coerceAtLeast(1L)
            val msgPayload = mapOf(
                "role" to role,
                "content" to safeContent,
                "modelId" to modelId?.take(80),
                "attachmentName" to attachmentName?.take(200),
                "attachmentMime" to attachmentMime?.take(100),
                "estimatedTokens" to estTokens,
                "createdAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }

            val convUpdates = mapOf(
                "lastMessagePreview" to safeContent.replace('\n', ' ').take(280),
                "messageCount" to FieldValue.increment(1L),
                "updatedAt" to FieldValue.serverTimestamp()
            )

            val batch = cloudDb.batch()
            batch.set(msgRef, msgPayload)
            batch.update(convRef, convUpdates)
            batch.commit().await()
            Result.success(msgRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    // --- PROJECTS & FILES ---

    fun observeProjects(userId: String): Flow<List<Project>> {
        val cloudDb = db ?: return LocalWorkspaceStore.projects
        return flow {
            val path = "users/$userId/projects"
            emitAll(
                cloudDb.collection("users").document(userId).collection("projects")
                    .orderBy("updatedAt", Query.Direction.DESCENDING)
                    .snapshots()
                    .map { snap -> snap.toObjects(Project::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                    .logAndRethrow(userId, OperationType.LIST, path)
            )
        }
    }

    fun observeProjectFiles(userId: String, projectId: String): Flow<List<ProjectFile>> {
        val cloudDb = db
        if (cloudDb == null) {
            return LocalWorkspaceStore.filesByProject.map { map ->
                map[projectId].orEmpty().sortedBy { it.path }
            }
        }
        return flow {
            val path = "users/$userId/projects/$projectId/files"
            emitAll(
                cloudDb.collection("users").document(userId)
                    .collection("projects").document(projectId)
                    .collection("files")
                    .orderBy("path", Query.Direction.ASCENDING)
                    .snapshots()
                    .map { snap -> snap.toObjects(ProjectFile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                    .logAndRethrow(userId, OperationType.LIST, path)
            )
        }
    }

    suspend fun getProjectFilesOnce(projectId: String): Result<List<ProjectFile>> {
        val cloudDb = db
        if (cloudDb == null) {
            return Result.success(LocalWorkspaceStore.filesByProject.value[projectId].orEmpty().sortedBy { it.path })
        }
        var path = "projects/$projectId/files"
        return try {
            val uid = requireUserId()
            val ref = cloudDb.collection("users").document(uid).collection("projects").document(projectId).collection("files")
            path = ref.path
            val snap = ref.orderBy("path", Query.Direction.ASCENDING).get().await()
            Result.success(snap.toObjects(ProjectFile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, path)
            Result.failure(e)
        }
    }

    suspend fun createProjectWithFiles(
        name: String,
        description: String,
        projectType: ProjectType,
        framework: String,
        readmeContent: String? = null,
        files: List<Triple<String, String, String>> // path, language, content
    ): Result<String> {
        val cloudDb = db
        if (cloudDb == null) {
            val projId = "proj_${UUID.randomUUID()}"
            val now = Timestamp.now()
            val proj = Project(
                id = projId,
                name = name.trim().take(100).ifBlank { "Nexora Project" },
                description = description.trim().take(500),
                projectType = projectType.name,
                framework = framework.trim().take(60).ifBlank { "Kotlin" },
                status = ProjectStatus.ACTIVE.name,
                fileCount = files.size.toLong(),
                readmeContent = readmeContent?.take(15000),
                createdAt = now,
                updatedAt = now
            )
            val projFiles = files.map { (filePath, lang, content) ->
                val safeContent = content.take(60000)
                ProjectFile(
                    id = "file_${UUID.randomUUID()}",
                    path = filePath.trim().take(240).ifBlank { "file.txt" },
                    language = lang.trim().take(40).ifBlank { "plaintext" },
                    content = safeContent,
                    sizeBytes = safeContent.toByteArray(Charsets.UTF_8).size.toLong(),
                    createdAt = now,
                    updatedAt = now
                )
            }
            LocalWorkspaceStore.filesByProject.update { it + (projId to projFiles) }
            LocalWorkspaceStore.projects.update { listOf(proj) + it }
            return Result.success(projId)
        }

        var path = "users/unknown/projects"
        return try {
            val uid = requireUserId()
            val projRef = cloudDb.collection("users").document(uid).collection("projects").document()
            path = projRef.path

            val safeName = name.trim().take(100).ifBlank { "Nexora Project" }
            val safeDesc = description.trim().take(500)
            val safeFramework = framework.trim().take(60).ifBlank { "Kotlin" }

            val projPayload = mapOf(
                "name" to safeName,
                "description" to safeDesc,
                "projectType" to projectType.name,
                "framework" to safeFramework,
                "status" to ProjectStatus.ACTIVE.name,
                "fileCount" to files.size.toLong(),
                "readmeContent" to readmeContent?.take(15000),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }

            val batch = cloudDb.batch()
            batch.set(projRef, projPayload)
            files.forEach { (filePath, lang, content) ->
                val fRef = projRef.collection("files").document()
                val safeContent = content.take(60000)
                batch.set(
                    fRef,
                    mapOf(
                        "path" to filePath.trim().take(240).ifBlank { "file.txt" },
                        "language" to lang.trim().take(40).ifBlank { "plaintext" },
                        "content" to safeContent,
                        "sizeBytes" to safeContent.toByteArray(Charsets.UTF_8).size.toLong(),
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            batch.commit().await()
            Result.success(projRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun upsertProjectFile(
        projectId: String,
        existingFileId: String?,
        filePath: String,
        language: String,
        content: String
    ): Result<String> {
        val cloudDb = db
        if (cloudDb == null) {
            val safeContent = content.take(60000)
            val safePath = filePath.trim().take(240).ifBlank { "untitled.txt" }
            val safeLang = language.trim().take(40).ifBlank { "plaintext" }
            val bytes = safeContent.toByteArray(Charsets.UTF_8).size.toLong()
            val fileId = existingFileId?.takeIf { it.isNotBlank() } ?: "file_${UUID.randomUUID()}"
            val now = Timestamp.now()

            LocalWorkspaceStore.filesByProject.update { map ->
                val existingList = map[projectId].orEmpty()
                val updatedList = if (existingFileId.isNullOrBlank()) {
                    existingList + ProjectFile(fileId, safePath, safeLang, safeContent, bytes, now, now)
                } else {
                    existingList.map {
                        if (it.id == existingFileId) it.copy(path = safePath, language = safeLang, content = safeContent, sizeBytes = bytes, updatedAt = now)
                        else it
                    }
                }
                map + (projectId to updatedList)
            }
            LocalWorkspaceStore.projects.update { list ->
                val newCount = LocalWorkspaceStore.filesByProject.value[projectId].orEmpty().size.toLong()
                list.map {
                    if (it.id == projectId) it.copy(fileCount = newCount, updatedAt = now) else it
                }
            }
            return Result.success(fileId)
        }

        var path = "projects/$projectId/files"
        return try {
            val uid = requireUserId()
            val projRef = cloudDb.collection("users").document(uid).collection("projects").document(projectId)
            val safeContent = content.take(60000)
            val safePath = filePath.trim().take(240).ifBlank { "untitled.txt" }
            val safeLang = language.trim().take(40).ifBlank { "plaintext" }
            val bytes = safeContent.toByteArray(Charsets.UTF_8).size.toLong()

            if (existingFileId.isNullOrBlank()) {
                val fileRef = projRef.collection("files").document()
                path = fileRef.path
                val batch = cloudDb.batch()
                batch.set(
                    fileRef,
                    mapOf(
                        "path" to safePath,
                        "language" to safeLang,
                        "content" to safeContent,
                        "sizeBytes" to bytes,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                batch.update(
                    projRef,
                    mapOf(
                        "fileCount" to FieldValue.increment(1L),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                batch.commit().await()
                Result.success(fileRef.id)
            } else {
                val fileRef = projRef.collection("files").document(existingFileId)
                path = fileRef.path
                val batch = cloudDb.batch()
                batch.update(
                    fileRef,
                    mapOf(
                        "path" to safePath,
                        "language" to safeLang,
                        "content" to safeContent,
                        "sizeBytes" to bytes,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                batch.update(projRef, mapOf("updatedAt" to FieldValue.serverTimestamp()))
                batch.commit().await()
                Result.success(existingFileId)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteProjectFile(projectId: String, fileId: String): Result<Unit> {
        val cloudDb = db
        if (cloudDb == null) {
            LocalWorkspaceStore.filesByProject.update { map ->
                map + (projectId to map[projectId].orEmpty().filterNot { it.id == fileId })
            }
            LocalWorkspaceStore.projects.update { list ->
                val newCount = LocalWorkspaceStore.filesByProject.value[projectId].orEmpty().size.toLong()
                list.map { if (it.id == projectId) it.copy(fileCount = newCount, updatedAt = Timestamp.now()) else it }
            }
            return Result.success(Unit)
        }

        var path = "projects/$projectId/files/$fileId"
        return try {
            val uid = requireUserId()
            val projRef = cloudDb.collection("users").document(uid).collection("projects").document(projectId)
            val fileRef = projRef.collection("files").document(fileId)
            path = fileRef.path
            val batch = cloudDb.batch()
            batch.delete(fileRef)
            batch.update(
                projRef,
                mapOf(
                    "fileCount" to FieldValue.increment(-1L),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteProject(projectId: String): Result<Unit> {
        val cloudDb = db
        if (cloudDb == null) {
            LocalWorkspaceStore.projects.update { list -> list.filterNot { it.id == projectId } }
            LocalWorkspaceStore.filesByProject.update { it - projectId }
            return Result.success(Unit)
        }

        var path = "projects/$projectId"
        return try {
            val uid = requireUserId()
            val projRef = cloudDb.collection("users").document(uid).collection("projects").document(projectId)
            path = projRef.path
            val files = projRef.collection("files").get().await()
            val batch = cloudDb.batch()
            files.documents.forEach { batch.delete(it.reference) }
            batch.delete(projRef)
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- NOTIFICATIONS ---

    fun observeNotifications(userId: String): Flow<List<AppNotification>> {
        val cloudDb = db ?: return LocalWorkspaceStore.notifications
        return flow {
            val path = "users/$userId/notifications"
            emitAll(
                cloudDb.collection("users").document(userId).collection("notifications")
                    .orderBy("createdAt", Query.Direction.DESCENDING)
                    .snapshots()
                    .map { snap -> snap.toObjects(AppNotification::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                    .logAndRethrow(userId, OperationType.LIST, path)
            )
        }
    }

    suspend fun addNotification(
        title: String,
        body: String,
        category: NotificationCategory
    ): Result<Unit> {
        val cloudDb = db
        if (cloudDb == null) {
            val item = AppNotification(
                id = "notif_${UUID.randomUUID()}",
                title = title.take(120).ifBlank { "Notice" },
                body = body.take(500).ifBlank { "Update recorded." },
                category = category.name,
                read = false,
                createdAt = Timestamp.now()
            )
            LocalWorkspaceStore.notifications.update { listOf(item) + it }
            return Result.success(Unit)
        }

        var path = "users/unknown/notifications"
        return try {
            val uid = requireUserId()
            val docRef = cloudDb.collection("users").document(uid).collection("notifications").document()
            path = docRef.path
            docRef.set(
                mapOf(
                    "title" to title.take(120).ifBlank { "Notice" },
                    "body" to body.take(500).ifBlank { "Update recorded." },
                    "category" to category.name,
                    "read" to false,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun markNotificationRead(notificationId: String, read: Boolean): Result<Unit> {
        val cloudDb = db
        if (cloudDb == null) {
            LocalWorkspaceStore.notifications.update { list ->
                list.map { if (it.id == notificationId) it.copy(read = read) else it }
            }
            return Result.success(Unit)
        }

        var path = "notifications/$notificationId"
        return try {
            val uid = requireUserId()
            val ref = cloudDb.collection("users").document(uid).collection("notifications").document(notificationId)
            path = ref.path
            ref.update(mapOf("read" to read)).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteNotification(notificationId: String): Result<Unit> {
        val cloudDb = db
        if (cloudDb == null) {
            LocalWorkspaceStore.notifications.update { list -> list.filterNot { it.id == notificationId } }
            return Result.success(Unit)
        }

        var path = "notifications/$notificationId"
        return try {
            val uid = requireUserId()
            val ref = cloudDb.collection("users").document(uid).collection("notifications").document(notificationId)
            path = ref.path
            ref.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- USAGE RECORDS ---

    fun observeUsageRecords(userId: String): Flow<List<UsageRecord>> {
        val cloudDb = db ?: return LocalWorkspaceStore.usageRecords
        return flow {
            val path = "users/$userId/usageRecords"
            emitAll(
                cloudDb.collection("users").document(userId).collection("usageRecords")
                    .orderBy("createdAt", Query.Direction.DESCENDING)
                    .limit(100)
                    .snapshots()
                    .map { snap -> snap.toObjects(UsageRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                    .logAndRethrow(userId, OperationType.LIST, path)
            )
        }
    }

    suspend fun recordUsage(
        module: String,
        provider: String,
        modelId: String,
        estimatedInputTokens: Long,
        estimatedOutputTokens: Long,
        success: Boolean,
        errorMessage: String? = null,
        latencyMs: Long = 0L
    ): Result<Unit> {
        val cloudDb = db
        if (cloudDb == null) {
            val safeIn = estimatedInputTokens.coerceAtLeast(0L)
            val safeOut = estimatedOutputTokens.coerceAtLeast(0L)
            val rec = UsageRecord(
                id = "usage_${UUID.randomUUID()}",
                module = module.take(60),
                provider = provider.take(60),
                modelId = modelId.take(80),
                estimatedInputTokens = safeIn,
                estimatedOutputTokens = safeOut,
                success = success,
                errorMessage = errorMessage?.take(300),
                latencyMs = latencyMs.coerceAtLeast(0L),
                createdAt = Timestamp.now()
            )
            LocalWorkspaceStore.usageRecords.update { (listOf(rec) + it).take(100) }
            LocalWorkspaceStore.profile.update { current ->
                current.copy(
                    totalRequests = current.totalRequests + 1L,
                    totalEstimatedTokens = current.totalEstimatedTokens + safeIn + safeOut,
                    totalErrors = current.totalErrors + if (success) 0L else 1L,
                    updatedAt = Timestamp.now()
                )
            }
            return Result.success(Unit)
        }

        var path = "users/unknown/usageRecords"
        return try {
            val uid = auth?.currentUser?.uid ?: return Result.success(Unit)
            val userRef = cloudDb.collection("users").document(uid)
            val recRef = userRef.collection("usageRecords").document()
            path = recRef.path
            val payload = mapOf(
                "module" to module.take(60),
                "provider" to provider.take(60),
                "modelId" to modelId.take(80),
                "estimatedInputTokens" to estimatedInputTokens.coerceAtLeast(0L),
                "estimatedOutputTokens" to estimatedOutputTokens.coerceAtLeast(0L),
                "success" to success,
                "errorMessage" to errorMessage?.take(300),
                "latencyMs" to latencyMs.coerceAtLeast(0L),
                "createdAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }

            val batch = cloudDb.batch()
            batch.set(recRef, payload)
            batch.update(
                userRef,
                mapOf(
                    "totalRequests" to FieldValue.increment(1L),
                    "totalEstimatedTokens" to FieldValue.increment((estimatedInputTokens + estimatedOutputTokens).coerceAtLeast(0L)),
                    "totalErrors" to FieldValue.increment(if (success) 0L else 1L),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    // --- GENERATED IMAGES & RESEARCH REPORTS ---

    fun observeGeneratedImages(userId: String): Flow<List<GeneratedImageRecord>> {
        val cloudDb = db ?: return LocalWorkspaceStore.generatedImages
        return flow {
            val path = "users/$userId/generatedImages"
            emitAll(
                cloudDb.collection("users").document(userId).collection("generatedImages")
                    .orderBy("createdAt", Query.Direction.DESCENDING)
                    .snapshots()
                    .map { snap -> snap.toObjects(GeneratedImageRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                    .logAndRethrow(userId, OperationType.LIST, path)
            )
        }
    }

    suspend fun saveGeneratedImageRecord(
        prompt: String,
        style: String,
        aspectRatio: String,
        modelId: String,
        localFileName: String?
    ): Result<Unit> {
        val cloudDb = db
        if (cloudDb == null) {
            val item = GeneratedImageRecord(
                id = "img_${UUID.randomUUID()}",
                prompt = prompt.take(1000).ifBlank { "Image" },
                style = style.take(60),
                aspectRatio = aspectRatio.take(20),
                modelId = modelId.take(80),
                localFileName = localFileName?.take(200),
                createdAt = Timestamp.now()
            )
            LocalWorkspaceStore.generatedImages.update { listOf(item) + it }
            return Result.success(Unit)
        }

        var path = "users/unknown/generatedImages"
        return try {
            val uid = requireUserId()
            val ref = cloudDb.collection("users").document(uid).collection("generatedImages").document()
            path = ref.path
            ref.set(
                mapOf(
                    "prompt" to prompt.take(1000).ifBlank { "Image" },
                    "style" to style.take(60),
                    "aspectRatio" to aspectRatio.take(20),
                    "modelId" to modelId.take(80),
                    "localFileName" to localFileName?.take(200),
                    "createdAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    fun observeResearchReports(userId: String): Flow<List<ResearchReport>> {
        val cloudDb = db ?: return LocalWorkspaceStore.researchReports
        return flow {
            val path = "users/$userId/researchReports"
            emitAll(
                cloudDb.collection("users").document(userId).collection("researchReports")
                    .orderBy("createdAt", Query.Direction.DESCENDING)
                    .snapshots()
                    .map { snap -> snap.toObjects(ResearchReport::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                    .logAndRethrow(userId, OperationType.LIST, path)
            )
        }
    }

    suspend fun saveResearchReport(
        title: String,
        query: String,
        summary: String,
        sourceType: String,
        sources: List<String>
    ): Result<Unit> {
        val cloudDb = db
        if (cloudDb == null) {
            val item = ResearchReport(
                id = "rep_${UUID.randomUUID()}",
                title = title.take(160).ifBlank { "Research Report" },
                query = query.take(500).ifBlank { "Query" },
                summary = summary.take(30000).ifBlank { "No content" },
                sourceType = sourceType,
                sources = sources.take(20),
                createdAt = Timestamp.now()
            )
            LocalWorkspaceStore.researchReports.update { listOf(item) + it }
            return Result.success(Unit)
        }

        var path = "users/unknown/researchReports"
        return try {
            val uid = requireUserId()
            val ref = cloudDb.collection("users").document(uid).collection("researchReports").document()
            path = ref.path
            ref.set(
                mapOf(
                    "title" to title.take(160).ifBlank { "Research Report" },
                    "query" to query.take(500).ifBlank { "Query" },
                    "summary" to summary.take(30000).ifBlank { "No content" },
                    "sourceType" to sourceType,
                    "sources" to sources.take(20),
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteUserAccountAndData(): Result<Unit> {
        val cloudDb = db
        if (cloudDb == null) {
            LocalWorkspaceStore.clear()
            return Result.success(Unit)
        }
        val user = auth?.currentUser ?: return Result.failure(IllegalStateException("Not signed in"))
        val uid = user.uid
        return try {
            val userDoc = cloudDb.collection("users").document(uid)
            val subCollections = listOf("notifications", "usageRecords", "generatedImages", "researchReports")
            subCollections.forEach { col ->
                val docs = userDoc.collection(col).get().await()
                docs.documents.chunked(400).forEach { chunk ->
                    val b = cloudDb.batch()
                    chunk.forEach { b.delete(it.reference) }
                    b.commit().await()
                }
            }
            val convs = userDoc.collection("conversations").get().await()
            convs.documents.forEach { conv ->
                val msgs = conv.reference.collection("messages").get().await()
                val b = cloudDb.batch()
                msgs.documents.forEach { b.delete(it.reference) }
                b.delete(conv.reference)
                b.commit().await()
            }
            val projs = userDoc.collection("projects").get().await()
            projs.documents.forEach { proj ->
                val files = proj.reference.collection("files").get().await()
                val b = cloudDb.batch()
                files.documents.forEach { b.delete(it.reference) }
                b.delete(proj.reference)
                b.commit().await()
            }
            userDoc.delete().await()
            user.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, "users/$uid")
            Result.failure(e)
        }
    }

    // --- APP VERSION & RELEASE MANAGEMENT ---

    suspend fun isCurrentUserAppAdmin(): Boolean {
        val cloudDb = db ?: return false
        val user = auth?.currentUser ?: return false
        return try {
            val tokenAdmin = runCatching { user.getIdToken(false).await().claims["admin"] == true }.getOrDefault(false)
            if (tokenAdmin) return true
            cloudDb.collection("appAdmins").document(user.uid).get().await().exists()
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            false
        }
    }

    suspend fun fetchLatestAppRelease(): Result<AppReleaseMetadata?> {
        val cloudDb = db ?: return Result.success(null)
        if (auth?.currentUser == null) return Result.success(null)
        val path = "appReleases/android_latest"
        return try {
            val snap = cloudDb.collection("appReleases").document("android_latest").get().await()
            if (!snap.exists()) {
                Result.success(null)
            } else {
                Result.success(snap.toObject(AppReleaseMetadata::class.java))
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, path)
            Result.failure(e)
        }
    }

    suspend fun publishAppRelease(release: AppReleaseMetadata): Result<Unit> {
        val cloudDb = db ?: return Result.failure(
            IllegalStateException("Cloud Firestore is unavailable in Local Mode. Export JSON below to host on an HTTPS update endpoint.")
        )
        val path = "appReleases/android_latest"
        return try {
            requireUserId()
            val payload = mapOf(
                "versionName" to release.versionName.trim().take(40),
                "versionCode" to release.versionCode.coerceAtLeast(1L),
                "minimumSupportedVersionCode" to release.minimumSupportedVersionCode.coerceAtLeast(1L),
                "mandatory" to release.mandatory,
                "releaseDate" to release.releaseDate.trim().take(40),
                "description" to release.description.trim().take(1000),
                "releaseNotes" to release.releaseNotes.take(25),
                "downloadUrl" to release.downloadUrl.trim().take(500),
                "sha256" to release.sha256.trim().lowercase().take(128),
                "fileSizeBytes" to release.fileSizeBytes.coerceAtLeast(0L),
                "expectedPackageName" to release.expectedPackageName.trim().take(120),
                "expectedSigningSha256" to release.expectedSigningSha256.trim().lowercase().take(128),
                "enabled" to release.enabled,
                "playStoreUrl" to release.playStoreUrl.trim().take(500)
            )
            cloudDb.collection("appReleases").document("android_latest").set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }
}
