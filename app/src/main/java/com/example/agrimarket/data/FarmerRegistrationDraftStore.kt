package com.example.agrimarket.data

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.AtomicFile
import com.example.agrimarket.data.remote.supabase.FarmerVerificationDocument
import com.example.agrimarket.data.remote.supabase.FarmerVerificationDocumentUpload
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.security.KeyStore
import java.util.Properties
import java.util.UUID
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/** Local, encrypted recovery copy used only until a Farmer application reaches Admin review. */
data class FarmerRegistrationDraft(
    val displayName: String,
    val email: String,
    val documents: Map<FarmerVerificationDocument, FarmerVerificationDocumentUpload>
)

internal class FarmerRegistrationDraftStore(context: Context) {
    private val directory = File(context.noBackupFilesDir, "farmer-registration").apply { mkdirs() }
    private val metadata = AtomicFile(File(directory, "draft.properties"))

    @Synchronized
    fun save(draft: FarmerRegistrationDraft) {
        val oldProperties = readProperties()
        val nextProperties = Properties().apply {
            oldProperties.stringPropertyNames().forEach { key ->
                setProperty(key, oldProperties.getProperty(key))
            }
            setProperty("display_name", draft.displayName)
            setProperty("email", draft.email)
        }
        val newFiles = mutableListOf<File>()

        try {
            draft.documents.forEach { (document, upload) ->
                require(upload.document == document) { "Document type does not match its draft slot." }
                val fileName = "registration-${UUID.randomUUID()}.enc"
                val target = File(directory, fileName)
                val encrypted = encrypt(upload.bytes)
                FileOutputStream(target).use { output ->
                    output.write(encrypted)
                    output.fd.sync()
                }
                newFiles += target
                nextProperties.setProperty(fileKey(document), fileName)
                nextProperties.setProperty(extensionKey(document), upload.extension)
            }

            val stream = metadata.startWrite()
            try {
                nextProperties.store(stream, null)
                metadata.finishWrite(stream)
            } catch (failure: Exception) {
                metadata.failWrite(stream)
                throw failure
            }

        } catch (failure: Exception) {
            newFiles.forEach(File::delete)
            throw failure
        }

        val retainedFiles = FarmerVerificationDocument.entries.mapNotNull {
            nextProperties.getProperty(fileKey(it))
        }.toSet()
        oldProperties.values.filterIsInstance<String>()
            .filter { it.startsWith(FILE_PREFIX) && it !in retainedFiles }
            .forEach { File(directory, it).delete() }
        directory.listFiles()
            ?.filter { it.name.startsWith(FILE_PREFIX) && it.name !in retainedFiles }
            ?.forEach(File::delete)
    }

    @Synchronized
    fun remove(document: FarmerVerificationDocument) {
        val properties = readProperties()
        val removedFile = properties.getProperty(fileKey(document))
        properties.remove(fileKey(document))
        properties.remove(extensionKey(document))
        writeProperties(properties)
        removedFile?.let { File(directory, it).delete() }
    }

    @Synchronized
    fun load(): FarmerRegistrationDraft? {
        val properties = readProperties()
        val email = properties.getProperty("email")?.takeIf(String::isNotBlank) ?: return null
        val name = properties.getProperty("display_name").orEmpty()
        val documents = FarmerVerificationDocument.entries.mapNotNull { document ->
            val fileName = properties.getProperty(fileKey(document)) ?: return@mapNotNull null
            val extension = properties.getProperty(extensionKey(document)) ?: return@mapNotNull null
            val file = File(directory, fileName)
            if (!file.isFile) return@mapNotNull null
            runCatching {
                val bytes = decrypt(FileInputStream(file).use { it.readBytes() })
                document to FarmerVerificationDocumentUpload(document, extension, bytes)
            }.getOrNull()
        }.toMap()
        return FarmerRegistrationDraft(name, email, documents)
    }

    @Synchronized
    fun clear() {
        if (metadata.baseFile.exists()) metadata.baseFile.delete()
        directory.listFiles()
            ?.filter { it.name.startsWith(FILE_PREFIX) && it.name.endsWith(".enc") }
            ?.forEach { it.delete() }
    }

    private fun readProperties(): Properties = runCatching {
        Properties().also { properties ->
            if (metadata.baseFile.isFile) {
                FileInputStream(metadata.baseFile).use { input -> properties.load(input) }
            }
        }
    }.getOrElse { Properties() }

    private fun writeProperties(properties: Properties) {
        val stream = metadata.startWrite()
        try {
            properties.store(stream, null)
            metadata.finishWrite(stream)
        } catch (failure: Exception) {
            metadata.failWrite(stream)
            throw failure
        }
    }

    private fun encrypt(bytes: ByteArray): ByteArray {
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, getOrCreateKey())
        val encrypted = cipher.doFinal(bytes)
        return ByteArrayOutputStream(cipher.iv.size + encrypted.size).use { output ->
            output.write(cipher.iv)
            output.write(encrypted)
            output.toByteArray()
        }
    }

    private fun decrypt(payload: ByteArray): ByteArray {
        require(payload.size > GCM_IV_BYTES) { "Saved Farmer document is incomplete." }
        val iv = payload.copyOfRange(0, GCM_IV_BYTES)
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.DECRYPT_MODE, getOrCreateKey(), GCMParameterSpec(GCM_TAG_BITS, iv))
        return cipher.doFinal(payload, GCM_IV_BYTES, payload.size - GCM_IV_BYTES)
    }

    private fun getOrCreateKey(): SecretKey {
        val keyStore = KeyStore.getInstance(ANDROID_KEY_STORE).apply { load(null) }
        (keyStore.getKey(KEY_ALIAS, null) as? SecretKey)?.let { return it }
        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEY_STORE)
        generator.init(
            KeyGenParameterSpec.Builder(
                KEY_ALIAS,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
            )
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setRandomizedEncryptionRequired(true)
                .build()
        )
        return generator.generateKey()
    }

    private fun fileKey(document: FarmerVerificationDocument) = "file_${document.name}"
    private fun extensionKey(document: FarmerVerificationDocument) = "extension_${document.name}"

    private companion object {
        const val FILE_PREFIX = "registration-"
        const val KEY_ALIAS = "sama_farmer_registration_draft_v1"
        const val ANDROID_KEY_STORE = "AndroidKeyStore"
        const val TRANSFORMATION = "AES/GCM/NoPadding"
        const val GCM_IV_BYTES = 12
        const val GCM_TAG_BITS = 128
    }
}
