package com.accounting.quote.drive

import android.accounts.Account
import android.content.Context
import com.google.android.gms.auth.GoogleAuthUtil
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.asRequestBody
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.io.File
import java.util.concurrent.TimeUnit

/**
 * Uploads the quotation workbook to Google Drive using the Drive REST v3 API.
 *
 * Files are placed in a folder named "Quotations" (created on first sync). Each
 * workbook is uploaded once and updated in place afterwards, so the Drive
 * file IDs and share links stay stable. Uses the drive.file scope: the app
 * can only see files it created itself.
 */
class DriveSync(private val context: Context, private val account: Account) {

    companion object {
        const val SCOPE = "oauth2:https://www.googleapis.com/auth/drive.file"
        private const val API = "https://www.googleapis.com/drive/v3"
        private const val UPLOAD = "https://www.googleapis.com/upload/drive/v3"
        private val XLSX_TYPE =
            "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet".toMediaType()
        private val JSON_TYPE = "application/json; charset=utf-8".toMediaType()
    }

    private val http = OkHttpClient.Builder()
        .connectTimeout(30, TimeUnit.SECONDS)
        .writeTimeout(120, TimeUnit.SECONDS)
        .readTimeout(120, TimeUnit.SECONDS)
        .build()

    /** Blocking; call from a background thread. Returns a per-file result log. */
    fun uploadAll(files: List<File>): List<String> {
        val token = GoogleAuthUtil.getToken(context, account, SCOPE)
        val folderId = findOrCreateFolder(token, "Quotations")
        return files.map { f ->
            try {
                val existing = findFile(token, f.name, folderId)
                if (existing == null) create(token, f, folderId) else update(token, f, existing)
                "${f.name}: uploaded"
            } catch (e: Exception) {
                "${f.name}: FAILED - ${e.message}"
            }
        }
    }

    private fun findOrCreateFolder(token: String, name: String): String {
        val q = "name='$name' and mimeType='application/vnd.google-apps.folder' and trashed=false"
        val res = get(token, "$API/files?q=${enc(q)}&fields=files(id)")
        val files = JSONObject(res).getJSONArray("files")
        if (files.length() > 0) return files.getJSONObject(0).getString("id")

        val meta = JSONObject()
            .put("name", name)
            .put("mimeType", "application/vnd.google-apps.folder")
        val req = Request.Builder()
            .url("$API/files?fields=id")
            .header("Authorization", "Bearer $token")
            .post(meta.toString().toRequestBody(JSON_TYPE))
            .build()
        http.newCall(req).execute().use { r ->
            check(r.isSuccessful) { "Create folder failed: HTTP ${r.code}" }
            return JSONObject(r.body!!.string()).getString("id")
        }
    }

    private fun findFile(token: String, name: String, folderId: String): String? {
        val q = "name='$name' and '$folderId' in parents and trashed=false"
        val res = get(token, "$API/files?q=${enc(q)}&fields=files(id)")
        val files = JSONObject(res).getJSONArray("files")
        return if (files.length() > 0) files.getJSONObject(0).getString("id") else null
    }

    private fun create(token: String, file: File, folderId: String) {
        val meta = JSONObject()
            .put("name", file.name)
            .put("parents", org.json.JSONArray().put(folderId))
        val body = MultipartBody.Builder().setType("multipart/related".toMediaType())
            .addPart(meta.toString().toRequestBody(JSON_TYPE))
            .addPart(file.asRequestBody(XLSX_TYPE))
            .build()
        val req = Request.Builder()
            .url("$UPLOAD/files?uploadType=multipart")
            .header("Authorization", "Bearer $token")
            .post(body)
            .build()
        http.newCall(req).execute().use { r ->
            check(r.isSuccessful) { "Upload failed: HTTP ${r.code} ${r.body?.string()?.take(200)}" }
        }
    }

    private fun update(token: String, file: File, fileId: String) {
        val req = Request.Builder()
            .url("$UPLOAD/files/$fileId?uploadType=media")
            .header("Authorization", "Bearer $token")
            .patch(file.asRequestBody(XLSX_TYPE))
            .build()
        http.newCall(req).execute().use { r ->
            check(r.isSuccessful) { "Update failed: HTTP ${r.code} ${r.body?.string()?.take(200)}" }
        }
    }

    private fun get(token: String, url: String): String {
        val req = Request.Builder().url(url).header("Authorization", "Bearer $token").build()
        http.newCall(req).execute().use { r ->
            check(r.isSuccessful) { "Drive query failed: HTTP ${r.code}" }
            return r.body!!.string()
        }
    }

    private fun enc(s: String) = java.net.URLEncoder.encode(s, "UTF-8")
}
