package com.yinzijun.focusguard.core.sync

import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.util.concurrent.TimeUnit

/** 同步过程中对用户有意义的失败。message 直接显示在设置页，不要塞堆栈。 */
class SyncException(message: String) : Exception(message)

/** 待上传的一行。client_id 用「设备 id:本机自增 id」，重复上传是幂等的。 */
data class SyncRow(
    val clientId: String,
    val userId: String,
    val deviceId: String,
    val deviceName: String,
    val kind: String,
    val packageName: String,
    val label: String,
    val atMs: Long,
    val minutes: Int
)

/** 从云端拉到的一行。 */
data class RemoteRow(
    val clientId: String,
    val deviceId: String,
    val deviceName: String,
    val kind: String,
    val packageName: String,
    val label: String,
    val atMs: Long,
    val minutes: Int
)

/**
 * 直接用 OkHttp 打 Supabase 的 REST 接口，不引官方 SDK：
 * 需要的就三个接口（注册、登录、一张表读写），SDK 的体积和初始化成本不值。
 */
class SupabaseClient(private val baseUrl: String, private val anonKey: String) {

    private val jsonType = "application/json; charset=utf-8".toMediaType()

    private val http = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .writeTimeout(20, TimeUnit.SECONDS)
        .build()

    // ---------- 账号 ----------

    /** 注册。返回 null 表示「注册成功但需要先去邮箱点确认」。 */
    fun signUp(email: String, password: String): AuthSession? {
        val body = JSONObject().put("email", email).put("password", password).toString()
        val text = call(
            Request.Builder()
                .url("$baseUrl/auth/v1/signup")
                .post(body.toRequestBody(jsonType))
                .header("apikey", anonKey)
                .header("Content-Type", "application/json")
        )
        val obj = JSONObject(text)
        if (!obj.has("access_token")) return null
        return obj.toSession(email)
    }

    fun signIn(email: String, password: String): AuthSession {
        val body = JSONObject().put("email", email).put("password", password).toString()
        val text = call(
            Request.Builder()
                .url("$baseUrl/auth/v1/token?grant_type=password")
                .post(body.toRequestBody(jsonType))
                .header("apikey", anonKey)
                .header("Content-Type", "application/json")
        )
        return JSONObject(text).toSession(email)
    }

    fun refresh(refreshToken: String): AuthSession {
        val body = JSONObject().put("refresh_token", refreshToken).toString()
        val text = call(
            Request.Builder()
                .url("$baseUrl/auth/v1/token?grant_type=refresh_token")
                .post(body.toRequestBody(jsonType))
                .header("apikey", anonKey)
                .header("Content-Type", "application/json")
        )
        val obj = JSONObject(text)
        return AuthSession(
            accessToken = obj.getString("access_token"),
            refreshToken = obj.optString("refresh_token", refreshToken),
            userId = obj.optJSONObject("user")?.optString("id").orEmpty(),
            expiresInSec = obj.optLong("expires_in", 3600L)
        )
    }

    // ---------- 数据 ----------

    fun push(accessToken: String, rows: List<SyncRow>) {
        if (rows.isEmpty()) return
        val arr = JSONArray()
        rows.forEach { r ->
            arr.put(
                JSONObject()
                    .put("client_id", r.clientId)
                    .put("user_id", r.userId)
                    .put("device_id", r.deviceId)
                    .put("device_name", r.deviceName)
                    .put("kind", r.kind)
                    .put("package_name", r.packageName)
                    .put("label", r.label)
                    .put("at_ms", r.atMs)
                    .put("minutes", r.minutes)
            )
        }
        call(
            Request.Builder()
                .url("$baseUrl/rest/v1/fg_event?on_conflict=client_id")
                .post(arr.toString().toRequestBody(jsonType))
                .header("apikey", anonKey)
                .header("Authorization", "Bearer $accessToken")
                .header("Content-Type", "application/json")
                .header("Prefer", "resolution=merge-duplicates,return=minimal")
        )
    }

    fun pull(accessToken: String, sinceMs: Long, limit: Int = 2000): List<RemoteRow> {
        val url = "$baseUrl/rest/v1/fg_event" +
            "?select=client_id,device_id,device_name,kind,package_name,label,at_ms,minutes" +
            "&at_ms=gte.$sinceMs&order=at_ms.desc&limit=$limit"
        val text = call(
            Request.Builder()
                .url(url)
                .get()
                .header("apikey", anonKey)
                .header("Authorization", "Bearer $accessToken")
        )
        val arr = JSONArray(text)
        val out = ArrayList<RemoteRow>(arr.length())
        for (i in 0 until arr.length()) {
            val o = arr.getJSONObject(i)
            out += RemoteRow(
                clientId = o.optString("client_id"),
                deviceId = o.optString("device_id"),
                deviceName = o.optString("device_name"),
                kind = o.optString("kind"),
                packageName = o.optString("package_name"),
                label = o.optString("label"),
                atMs = o.optLong("at_ms"),
                minutes = o.optInt("minutes")
            )
        }
        return out
    }

    // ---------- 底座 ----------

    private fun call(builder: Request.Builder): String {
        val request = builder.header("Accept", "application/json").build()
        try {
            http.newCall(request).execute().use { resp ->
                val text = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) throw SyncException(explain(resp.code, text))
                return text
            }
        } catch (e: SyncException) {
            throw e
        } catch (e: IOException) {
            throw SyncException("连不上服务器，检查一下网络（${e.message ?: "未知错误"}）")
        }
    }

    /** 把 Supabase 的英文报错翻成一句人话。 */
    private fun explain(code: Int, body: String): String {
        val raw = runCatching {
            val o = JSONObject(body)
            o.optString("error_description").ifBlank {
                o.optString("msg").ifBlank { o.optString("message").ifBlank { body } }
            }
        }.getOrDefault(body)
        return when {
            raw.contains("Invalid login credentials", true) -> "邮箱或密码不对"
            raw.contains("already registered", true) -> "这个邮箱已经注册过了，直接登录就行"
            raw.contains("Email not confirmed", true) -> "邮箱还没确认，先去收件箱点一下验证链接"
            raw.contains("Password should be", true) -> "密码太短，至少 6 位"
            raw.contains("Unable to validate email", true) -> "邮箱格式不对"
            raw.contains("relation", true) && raw.contains("does not exist", true) ->
                "云端还没建表，先把 supabase_schema.sql 粘进 SQL Editor 跑一遍"
            raw.contains("row-level security", true) -> "云端权限策略没配对（回看 sql 里的 RLS 那几行）"
            code == 401 -> "登录已过期，请重新登录"
            raw.isBlank() -> "服务器返回 $code"
            else -> raw.take(160)
        }
    }

    private fun JSONObject.toSession(email: String): AuthSession = AuthSession(
        accessToken = getString("access_token"),
        refreshToken = optString("refresh_token"),
        userId = optJSONObject("user")?.optString("id").orEmpty(),
        expiresInSec = optLong("expires_in", 3600L),
        email = email
    )
}