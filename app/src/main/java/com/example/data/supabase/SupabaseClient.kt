package com.example.data.supabase

import com.example.data.model.Song
import com.example.data.model.User
import com.example.data.model.UserRole
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

class SupabaseClient {
    private val client = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .build()

    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()

    suspend fun testConnection(): Result<String> = withContext(Dispatchers.IO) {
        if (!SupabaseConfig.isConfigured) {
            return@withContext Result.failure(Exception("Supabase URL or Anon Key is missing. Configure them in the Master Admin Panel."))
        }
        try {
            val url = "${SupabaseConfig.supabaseUrl}/auth/v1/settings"
            val request = Request.Builder()
                .url(url)
                .addHeader("apikey", SupabaseConfig.supabaseAnonKey)
                .addHeader("Authorization", "Bearer ${SupabaseConfig.supabaseAnonKey}")
                .get()
                .build()

            client.newCall(request).execute().use { response ->
                if (response.isSuccessful) {
                    Result.success("Connection successful! Connected to Supabase Project: ${SupabaseConfig.supabaseUrl.substringAfter("https://").substringBefore(".supabase")}")
                } else {
                    Result.failure(Exception("Supabase HTTP ${response.code}: ${response.message}"))
                }
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun signUp(email: String, pass: String, fullName: String, role: UserRole): Result<User> = withContext(Dispatchers.IO) {
        if (!SupabaseConfig.isConfigured) {
            val localUser = User(
                id = "u_" + System.currentTimeMillis(),
                email = email,
                fullName = fullName,
                role = role,
                isVerified = role == UserRole.ADMIN || SupabaseConfig.isOwnerEmail(email)
            )
            return@withContext Result.success(localUser)
        }
        try {
            val url = "${SupabaseConfig.supabaseUrl}/auth/v1/signup"
            val json = JSONObject().apply {
                put("email", email)
                put("password", pass)
                put("data", JSONObject().apply {
                    put("full_name", fullName)
                    put("role", role.name)
                })
            }
            val request = Request.Builder()
                .url(url)
                .addHeader("apikey", SupabaseConfig.supabaseAnonKey)
                .addHeader("Content-Type", "application/json")
                .post(json.toString().toRequestBody(jsonMediaType))
                .build()

            client.newCall(request).execute().use { resp ->
                val body = resp.body?.string().orEmpty()
                if (resp.isSuccessful) {
                    val jsonObj = JSONObject(body)
                    val userObj = jsonObj.optJSONObject("user") ?: jsonObj
                    val uid = userObj.optString("id", "u_${System.currentTimeMillis()}")
                    val user = User(
                        id = uid,
                        email = email,
                        fullName = fullName,
                        role = role,
                        authToken = jsonObj.optString("access_token", null),
                        isVerified = role == UserRole.ADMIN || SupabaseConfig.isOwnerEmail(email)
                    )
                    Result.success(user)
                } else {
                    Result.failure(Exception("Signup failed: $body"))
                }
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun signIn(email: String, pass: String): Result<User> = withContext(Dispatchers.IO) {
        if (!SupabaseConfig.isConfigured) {
            val isOwner = SupabaseConfig.isOwnerEmail(email) && SupabaseConfig.isOwnerPassword(pass)
            val user = User(
                id = if (isOwner) "u_master_owner" else "u_${System.currentTimeMillis()}",
                email = email,
                fullName = if (isOwner) "Platform Owner (Chisomo)" else email.substringBefore("@").replaceFirstChar { it.uppercase() },
                role = if (isOwner) UserRole.ADMIN else UserRole.LISTENER,
                isVerified = isOwner
            )
            return@withContext Result.success(user)
        }
        try {
            val url = "${SupabaseConfig.supabaseUrl}/auth/v1/token?grant_type=password"
            val json = JSONObject().apply {
                put("email", email)
                put("password", pass)
            }
            val request = Request.Builder()
                .url(url)
                .addHeader("apikey", SupabaseConfig.supabaseAnonKey)
                .addHeader("Content-Type", "application/json")
                .post(json.toString().toRequestBody(jsonMediaType))
                .build()

            client.newCall(request).execute().use { resp ->
                val body = resp.body?.string().orEmpty()
                if (resp.isSuccessful) {
                    val obj = JSONObject(body)
                    val token = obj.optString("access_token")
                    val userObj = obj.optJSONObject("user")
                    val uid = userObj?.optString("id") ?: "u_remote"
                    val metadata = userObj?.optJSONObject("user_metadata")
                    val fullName = metadata?.optString("full_name") ?: email.substringBefore("@")
                    val roleStr = metadata?.optString("role") ?: UserRole.LISTENER.name
                    val role = runCatching { UserRole.valueOf(roleStr) }.getOrDefault(UserRole.LISTENER)
                    val isOwner = SupabaseConfig.isOwnerEmail(email)

                    val user = User(
                        id = uid,
                        email = email,
                        fullName = fullName,
                        role = if (isOwner) UserRole.ADMIN else role,
                        authToken = token,
                        isVerified = isOwner
                    )
                    Result.success(user)
                } else {
                    Result.failure(Exception("Sign in failed (${resp.code}): $body"))
                }
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
