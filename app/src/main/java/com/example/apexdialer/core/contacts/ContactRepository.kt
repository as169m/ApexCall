package com.example.apexdialer.core.contacts

import android.Manifest
import android.content.ContentProviderOperation
import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.ContactsContract
import androidx.core.content.ContextCompat
import com.example.apexdialer.core.common.PhoneUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class DeviceContact(
    val id: Long,
    val lookupKey: String,
    val displayName: String,
    val phoneNumbers: List<LabeledPhone>,
    val emails: List<String> = emptyList(),
    val photoUri: String? = null,
    val company: String = "",
    val jobTitle: String = "",
    val address: String = "",
    val website: String = "",
    val birthday: String = "",
    val isStarred: Boolean = false
) {
    val primaryNumber: String get() = phoneNumbers.firstOrNull()?.number.orEmpty()
    val normalizedPrimaryNumber: String get() = PhoneUtils.normalizeNumber(primaryNumber)
}

data class LabeledPhone(
    val number: String,
    val label: String = "Mobile"
)

data class DuplicateContactCluster(
    val normalizedKey: String,
    val contacts: List<DeviceContact>,
    val reason: String
)

class ContactRepository(private val context: Context) {

    fun hasReadPermission(): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CONTACTS) == PackageManager.PERMISSION_GRANTED

    fun hasWritePermission(): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.WRITE_CONTACTS) == PackageManager.PERMISSION_GRANTED

    suspend fun loadAllContacts(): List<DeviceContact> = withContext(Dispatchers.IO) {
        if (!hasReadPermission()) return@withContext emptyList()
        val byId = LinkedHashMap<Long, MutableContactBuilder>()
        try {
            val projection = arrayOf(
                ContactsContract.CommonDataKinds.Phone.CONTACT_ID,
                ContactsContract.CommonDataKinds.Phone.LOOKUP_KEY,
                ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME_PRIMARY,
                ContactsContract.CommonDataKinds.Phone.NUMBER,
                ContactsContract.CommonDataKinds.Phone.TYPE,
                ContactsContract.CommonDataKinds.Phone.LABEL,
                ContactsContract.CommonDataKinds.Phone.PHOTO_URI,
                ContactsContract.CommonDataKinds.Phone.STARRED
            )
            context.contentResolver.query(
                ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
                projection,
                null,
                null,
                "${ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME_PRIMARY} ASC"
            )?.use { cursor ->
                val idxId = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.CONTACT_ID)
                val idxKey = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.LOOKUP_KEY)
                val idxName = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME_PRIMARY)
                val idxNum = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.NUMBER)
                val idxType = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.TYPE)
                val idxLabel = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.LABEL)
                val idxPhoto = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.PHOTO_URI)
                val idxStar = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.STARRED)

                while (cursor.moveToNext()) {
                    val id = cursor.getLong(idxId)
                    val lookup = cursor.getString(idxKey) ?: id.toString()
                    val name = cursor.getString(idxName) ?: "Unnamed"
                    val number = cursor.getString(idxNum) ?: continue
                    val type = cursor.getInt(idxType)
                    val customLabel = cursor.getString(idxLabel)
                    val label = ContactsContract.CommonDataKinds.Phone.getTypeLabel(
                        context.resources, type, customLabel
                    ).toString()
                    val photo = cursor.getString(idxPhoto)
                    val starred = cursor.getInt(idxStar) == 1

                    val builder = byId.getOrPut(id) {
                        MutableContactBuilder(id, lookup, name, photo, starred)
                    }
                    val norm = PhoneUtils.normalizeNumber(number)
                    if (builder.phones.none { PhoneUtils.normalizeNumber(it.number) == norm }) {
                        builder.phones.add(LabeledPhone(number, label))
                    }
                }
            }

            // Enrich organization (company & job title)
            context.contentResolver.query(
                ContactsContract.Data.CONTENT_URI,
                arrayOf(
                    ContactsContract.Data.CONTACT_ID,
                    ContactsContract.CommonDataKinds.Organization.COMPANY,
                    ContactsContract.CommonDataKinds.Organization.TITLE
                ),
                "${ContactsContract.Data.MIMETYPE} = ?",
                arrayOf(ContactsContract.CommonDataKinds.Organization.CONTENT_ITEM_TYPE),
                null
            )?.use { c ->
                val idxId = c.getColumnIndex(ContactsContract.Data.CONTACT_ID)
                val idxComp = c.getColumnIndex(ContactsContract.CommonDataKinds.Organization.COMPANY)
                val idxTitle = c.getColumnIndex(ContactsContract.CommonDataKinds.Organization.TITLE)
                while (c.moveToNext()) {
                    val b = byId[c.getLong(idxId)] ?: continue
                    b.company = c.getString(idxComp).orEmpty()
                    b.jobTitle = c.getString(idxTitle).orEmpty()
                }
            }
        } catch (_: Throwable) {
            return@withContext emptyList()
        }
        byId.values.map { it.build() }
    }

    suspend fun lookupContactByNumber(phoneNumber: String): DeviceContact? = withContext(Dispatchers.IO) {
        if (!hasReadPermission() || phoneNumber.isBlank()) return@withContext null
        try {
            val uri = Uri.withAppendedPath(
                ContactsContract.PhoneLookup.CONTENT_FILTER_URI,
                Uri.encode(phoneNumber)
            )
            val projection = arrayOf(
                ContactsContract.PhoneLookup._ID,
                ContactsContract.PhoneLookup.LOOKUP_KEY,
                ContactsContract.PhoneLookup.DISPLAY_NAME,
                ContactsContract.PhoneLookup.NUMBER,
                ContactsContract.PhoneLookup.PHOTO_URI,
                ContactsContract.PhoneLookup.STARRED
            )
            context.contentResolver.query(uri, projection, null, null, null)?.use { c ->
                if (c.moveToFirst()) {
                    val id = c.getLong(0)
                    val lookup = c.getString(1) ?: id.toString()
                    val name = c.getString(2) ?: phoneNumber
                    val num = c.getString(3) ?: phoneNumber
                    val photo = c.getString(4)
                    val starred = c.getInt(5) == 1
                    return@withContext DeviceContact(
                        id = id,
                        lookupKey = lookup,
                        displayName = name,
                        phoneNumbers = listOf(LabeledPhone(num)),
                        photoUri = photo,
                        isStarred = starred
                    )
                }
            }
        } catch (_: Throwable) {
            return@withContext null
        }
        null
    }

    suspend fun createContact(
        displayName: String,
        phoneNumber: String,
        email: String = "",
        company: String = "",
        jobTitle: String = ""
    ): Result<Boolean> = withContext(Dispatchers.IO) {
        if (!hasWritePermission()) return@withContext Result.failure(SecurityException("WRITE_CONTACTS permission required"))
        runCatching {
            val ops = ArrayList<ContentProviderOperation>()
            ops.add(
                ContentProviderOperation.newInsert(ContactsContract.RawContacts.CONTENT_URI)
                    .withValue(ContactsContract.RawContacts.ACCOUNT_TYPE, null)
                    .withValue(ContactsContract.RawContacts.ACCOUNT_NAME, null)
                    .build()
            )
            ops.add(
                ContentProviderOperation.newInsert(ContactsContract.Data.CONTENT_URI)
                    .withValueBackReference(ContactsContract.Data.RAW_CONTACT_ID, 0)
                    .withValue(ContactsContract.Data.MIMETYPE, ContactsContract.CommonDataKinds.StructuredName.CONTENT_ITEM_TYPE)
                    .withValue(ContactsContract.CommonDataKinds.StructuredName.DISPLAY_NAME, displayName.trim())
                    .build()
            )
            if (phoneNumber.isNotBlank()) {
                ops.add(
                    ContentProviderOperation.newInsert(ContactsContract.Data.CONTENT_URI)
                        .withValueBackReference(ContactsContract.Data.RAW_CONTACT_ID, 0)
                        .withValue(ContactsContract.Data.MIMETYPE, ContactsContract.CommonDataKinds.Phone.CONTENT_ITEM_TYPE)
                        .withValue(ContactsContract.CommonDataKinds.Phone.NUMBER, phoneNumber.trim())
                        .withValue(ContactsContract.CommonDataKinds.Phone.TYPE, ContactsContract.CommonDataKinds.Phone.TYPE_MOBILE)
                        .build()
                )
            }
            if (email.isNotBlank()) {
                ops.add(
                    ContentProviderOperation.newInsert(ContactsContract.Data.CONTENT_URI)
                        .withValueBackReference(ContactsContract.Data.RAW_CONTACT_ID, 0)
                        .withValue(ContactsContract.Data.MIMETYPE, ContactsContract.CommonDataKinds.Email.CONTENT_ITEM_TYPE)
                        .withValue(ContactsContract.CommonDataKinds.Email.ADDRESS, email.trim())
                        .withValue(ContactsContract.CommonDataKinds.Email.TYPE, ContactsContract.CommonDataKinds.Email.TYPE_WORK)
                        .build()
                )
            }
            if (company.isNotBlank() || jobTitle.isNotBlank()) {
                ops.add(
                    ContentProviderOperation.newInsert(ContactsContract.Data.CONTENT_URI)
                        .withValueBackReference(ContactsContract.Data.RAW_CONTACT_ID, 0)
                        .withValue(ContactsContract.Data.MIMETYPE, ContactsContract.CommonDataKinds.Organization.CONTENT_ITEM_TYPE)
                        .withValue(ContactsContract.CommonDataKinds.Organization.COMPANY, company.trim())
                        .withValue(ContactsContract.CommonDataKinds.Organization.TITLE, jobTitle.trim())
                        .build()
                )
            }
            context.contentResolver.applyBatch(ContactsContract.AUTHORITY, ops)
            true
        }
    }

    suspend fun deleteContact(contactId: Long): Result<Boolean> = withContext(Dispatchers.IO) {
        if (!hasWritePermission()) return@withContext Result.failure(SecurityException("WRITE_CONTACTS permission required"))
        runCatching {
            val rows = context.contentResolver.delete(
                ContactsContract.RawContacts.CONTENT_URI,
                "${ContactsContract.RawContacts.CONTACT_ID} = ?",
                arrayOf(contactId.toString())
            )
            rows > 0
        }
    }

    fun detectDuplicates(contacts: List<DeviceContact>): List<DuplicateContactCluster> {
        val byNumber = contacts
            .filter { it.normalizedPrimaryNumber.length >= 7 }
            .groupBy { PhoneUtils.lastDigitsKey(it.normalizedPrimaryNumber, 10) }
            .filter { it.value.size > 1 }
            .map { DuplicateContactCluster(it.key, it.value, "Matching phone number") }

        val byName = contacts
            .filter { it.displayName.isNotBlank() }
            .groupBy { it.displayName.trim().lowercase() }
            .filter { it.value.size > 1 }
            .map { DuplicateContactCluster("name:${it.key}", it.value, "Matching display name") }

        return (byNumber + byName).distinctBy { cluster -> cluster.contacts.map { it.id }.sorted() }
    }

    fun buildVCard(contact: DeviceContact): String = buildString {
        appendLine("BEGIN:VCARD")
        appendLine("VERSION:3.0")
        appendLine("FN:${contact.displayName}")
        contact.phoneNumbers.forEach {
            appendLine("TEL;TYPE=${it.label.uppercase()}:${it.number}")
        }
        contact.emails.forEach { appendLine("EMAIL:$it") }
        if (contact.company.isNotBlank()) appendLine("ORG:${contact.company}")
        if (contact.jobTitle.isNotBlank()) appendLine("TITLE:${contact.jobTitle}")
        appendLine("END:VCARD")
    }

    private class MutableContactBuilder(
        val id: Long,
        val lookupKey: String,
        val displayName: String,
        val photoUri: String?,
        val isStarred: Boolean
    ) {
        val phones = mutableListOf<LabeledPhone>()
        var company: String = ""
        var jobTitle: String = ""

        fun build() = DeviceContact(
            id = id,
            lookupKey = lookupKey,
            displayName = displayName,
            phoneNumbers = phones.toList(),
            photoUri = photoUri,
            company = company,
            jobTitle = jobTitle,
            isStarred = isStarred
        )
    }
}
