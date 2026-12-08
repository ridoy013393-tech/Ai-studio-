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
import com.google.firebase.Firebase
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
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class NexoraRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String {
        return auth.currentUser?.uid?.takeIf { it.isNotBlank() }
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
    }

    private fun <T> Flow<T>.logAndRethrow(uid: String, op: OperationType, path: String): Flow<T> =
        this.catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val exceptionToLog = firestoreError ?: (error as? Exception)
            if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                handleFirestoreError(exceptionToLog, op, path)
            }
            throw error
        }

    // --- USER PROFILE ---

    suspend fun ensureUserProfile(user: FirebaseUser): Result<Unit> {
        val path = "users/${user.uid}"
        return try {
            val docRef = db.collection("users").document(user.uid)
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

                // Seed a single real onboarding notification for first-time account creation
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

    fun observeUserProfile(userId: String): Flow<UserProfile?> = flow {
        val path = "users/$userId"
        emitAll(
            db.collection("users").document(userId)
                .snapshots()
                .map { it.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .logAndRethrow(userId, OperationType.GET, path)
        )
    }

    suspend fun updateUserPreferences(
        userId: String,
        displayName: String? = null,
        theme: ThemeMode? = null,
        language: AppLanguage? = null,
        defaultModelId: String? = null,
        notificationsEnabled: Boolean? = null
    ): Result<Unit> {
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

            db.collection("users").document(uid).update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // --- CONVERSATIONS & MESSAGES ---

    fun observeConversations(userId: String): Flow<List<Conversation>> = flow {
        val path = "users/$userId/conversations"
        emitAll(
            db.collection("users").document(userId).collection("conversations")
                .orderBy("updatedAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { snap -> snap.toObjects(Conversation::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .logAndRethrow(userId, OperationType.LIST, path)
        )
    }

    fun observeMessages(userId: String, conversationId: String): Flow<List<ChatMessage>> = flow {
        val path = "users/$userId/conversations/$conversationId/messages"
        emitAll(
            db.collection("users").document(userId)
                .collection("conversations").document(conversationId)
                .collection("messages")
                .orderBy("createdAt", Query.Direction.ASCENDING)
                .snapshots()
                .map { snap -> snap.toObjects(ChatMessage::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .logAndRethrow(userId, OperationType.LIST, path)
        )
    }

    suspend fun createConversation(
        title: String,
        modelId: String,
        providerName: String,
        language: AppLanguage
    ): Result<String> {
        var path = "users/unknown/conversations"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid).collection("conversations").document()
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
        var path = "conversations/$conversationId"
        return try {
            val uid = requireUserId()
            val safeTitle = newTitle.trim().take(120)
            require(safeTitle.isNotBlank()) { "Title cannot be blank" }
            val docRef = db.collection("users").document(uid).collection("conversations").document(conversationId)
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
        var path = "conversations/$conversationId"
        return try {
            val uid = requireUserId()
            val convRef = db.collection("users").document(uid).collection("conversations").document(conversationId)
            path = convRef.path
            val msgs = convRef.collection("messages").get().await()
            val batch = db.batch()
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
        var path = "conversations/$conversationId/messages"
        return try {
            val uid = requireUserId()
            val convRef = db.collection("users").document(uid).collection("conversations").document(conversationId)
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

            val batch = db.batch()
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

    fun observeProjects(userId: String): Flow<List<Project>> = flow {
        val path = "users/$userId/projects"
        emitAll(
            db.collection("users").document(userId).collection("projects")
                .orderBy("updatedAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { snap -> snap.toObjects(Project::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .logAndRethrow(userId, OperationType.LIST, path)
        )
    }

    fun observeProjectFiles(userId: String, projectId: String): Flow<List<ProjectFile>> = flow {
        val path = "users/$userId/projects/$projectId/files"
        emitAll(
            db.collection("users").document(userId)
                .collection("projects").document(projectId)
                .collection("files")
                .orderBy("path", Query.Direction.ASCENDING)
                .snapshots()
                .map { snap -> snap.toObjects(ProjectFile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .logAndRethrow(userId, OperationType.LIST, path)
        )
    }

    suspend fun getProjectFilesOnce(projectId: String): Result<List<ProjectFile>> {
        var path = "projects/$projectId/files"
        return try {
            val uid = requireUserId()
            val ref = db.collection("users").document(uid).collection("projects").document(projectId).collection("files")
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
        var path = "users/unknown/projects"
        return try {
            val uid = requireUserId()
            val projRef = db.collection("users").document(uid).collection("projects").document()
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

            val batch = db.batch()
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
        var path = "projects/$projectId/files"
        return try {
            val uid = requireUserId()
            val projRef = db.collection("users").document(uid).collection("projects").document(projectId)
            val safeContent = content.take(60000)
            val safePath = filePath.trim().take(240).ifBlank { "untitled.txt" }
            val safeLang = language.trim().take(40).ifBlank { "plaintext" }
            val bytes = safeContent.toByteArray(Charsets.UTF_8).size.toLong()

            if (existingFileId.isNullOrBlank()) {
                val fileRef = projRef.collection("files").document()
                path = fileRef.path
                val batch = db.batch()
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
                val batch = db.batch()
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
        var path = "projects/$projectId/files/$fileId"
        return try {
            val uid = requireUserId()
            val projRef = db.collection("users").document(uid).collection("projects").document(projectId)
            val fileRef = projRef.collection("files").document(fileId)
            path = fileRef.path
            val batch = db.batch()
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
        var path = "projects/$projectId"
        return try {
            val uid = requireUserId()
            val projRef = db.collection("users").document(uid).collection("projects").document(projectId)
            path = projRef.path
            val files = projRef.collection("files").get().await()
            val batch = db.batch()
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

    fun observeNotifications(userId: String): Flow<List<AppNotification>> = flow {
        val path = "users/$userId/notifications"
        emitAll(
            db.collection("users").document(userId).collection("notifications")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { snap -> snap.toObjects(AppNotification::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .logAndRethrow(userId, OperationType.LIST, path)
        )
    }

    suspend fun addNotification(
        title: String,
        body: String,
        category: NotificationCategory
    ): Result<Unit> {
        var path = "users/unknown/notifications"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid).collection("notifications").document()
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
        var path = "notifications/$notificationId"
        return try {
            val uid = requireUserId()
            val ref = db.collection("users").document(uid).collection("notifications").document(notificationId)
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
        var path = "notifications/$notificationId"
        return try {
            val uid = requireUserId()
            val ref = db.collection("users").document(uid).collection("notifications").document(notificationId)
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

    fun observeUsageRecords(userId: String): Flow<List<UsageRecord>> = flow {
        val path = "users/$userId/usageRecords"
        emitAll(
            db.collection("users").document(userId).collection("usageRecords")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .limit(100)
                .snapshots()
                .map { snap -> snap.toObjects(UsageRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .logAndRethrow(userId, OperationType.LIST, path)
        )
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
        var path = "users/unknown/usageRecords"
        return try {
            val uid = auth.currentUser?.uid ?: return Result.success(Unit)
            val userRef = db.collection("users").document(uid)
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

            val batch = db.batch()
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

    fun observeGeneratedImages(userId: String): Flow<List<GeneratedImageRecord>> = flow {
        val path = "users/$userId/generatedImages"
        emitAll(
            db.collection("users").document(userId).collection("generatedImages")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { snap -> snap.toObjects(GeneratedImageRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .logAndRethrow(userId, OperationType.LIST, path)
        )
    }

    suspend fun saveGeneratedImageRecord(
        prompt: String,
        style: String,
        aspectRatio: String,
        modelId: String,
        localFileName: String?
    ): Result<Unit> {
        var path = "users/unknown/generatedImages"
        return try {
            val uid = requireUserId()
            val ref = db.collection("users").document(uid).collection("generatedImages").document()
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

    fun observeResearchReports(userId: String): Flow<List<ResearchReport>> = flow {
        val path = "users/$userId/researchReports"
        emitAll(
            db.collection("users").document(userId).collection("researchReports")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { snap -> snap.toObjects(ResearchReport::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .logAndRethrow(userId, OperationType.LIST, path)
        )
    }

    suspend fun saveResearchReport(
        title: String,
        query: String,
        summary: String,
        sourceType: String,
        sources: List<String>
    ): Result<Unit> {
        var path = "users/unknown/researchReports"
        return try {
            val uid = requireUserId()
            val ref = db.collection("users").document(uid).collection("researchReports").document()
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
        val user = auth.currentUser ?: return Result.failure(IllegalStateException("Not signed in"))
        val uid = user.uid
        return try {
            val userDoc = db.collection("users").document(uid)
            val subCollections = listOf("notifications", "usageRecords", "generatedImages", "researchReports")
            subCollections.forEach { col ->
                val docs = userDoc.collection(col).get().await()
                docs.documents.chunked(400).forEach { chunk ->
                    val b = db.batch()
                    chunk.forEach { b.delete(it.reference) }
                    b.commit().await()
                }
            }
            val convs = userDoc.collection("conversations").get().await()
            convs.documents.forEach { conv ->
                val msgs = conv.reference.collection("messages").get().await()
                val b = db.batch()
                msgs.documents.forEach { b.delete(it.reference) }
                b.delete(conv.reference)
                b.commit().await()
            }
            val projs = userDoc.collection("projects").get().await()
            projs.documents.forEach { proj ->
                val files = proj.reference.collection("files").get().await()
                val b = db.batch()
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
}
