package com.stailegrow.lifevpn.core

import android.content.Context
import android.content.Intent
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import com.stailegrow.lifevpn.BuildConfig
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

/**
 * Проверка обновлений через GitHub Releases открытого репозитория
 * (github.com/stailegrow/lifevpn-android, куда публикуются готовые APK) —
 * по прямой просьбе пользователя: у приложения нет ни Google Play, ни
 * своего сервера обновлений, только GitHub-релизы, поэтому и проверять
 * новую версию естественно там же.
 *
 * API GitHub отдаёт JSON последнего релиза (tag_name, body-описание,
 * список assets) без авторизации — публичный репозиторий, обычного лимита
 * в 60 запросов/час с IP с большим запасом хватает на проверку раз за
 * запуск приложения плюс редкие ручные нажатия в Настройках.
 *
 * По прямой просьбе пользователя обновление не просто открывает страницу
 * релиза в браузере, а качает APK и сразу предлагает установить —
 * см. downloadApkBlocking()/installUpdate() ниже.
 */
object UpdateChecker {

    private const val CANONICAL_REPO = "stailegrow/Life"
    private const val LEGACY_REPO = "stailegrow/lifevpn-android"
    private const val TV_CHANNEL = false
    private val releaseHosts = setOf("github.com", "release-assets.githubusercontent.com", "objects.githubusercontent.com", "github-releases.githubusercontent.com")
    private val rejectedAssets = java.util.Collections.synchronizedSet(linkedSetOf<String>())
    private const val CONNECT_TIMEOUT_MS = 8_000
    private const val READ_TIMEOUT_MS = 15_000

    /** retryable — сбой сети или ответ 408/429/5xx: имеет смысл повторить. */
    class UpdateException(message: String, val retryable: Boolean = false) : Exception(message)

    data class UpdateInfo(
        val version: String,
        val tagName: String,
        val notes: String,
        val downloadUrl: String,
        val apkSizeBytes: Long,
        val sha256: String = "",
        val repository: String = LEGACY_REPO,
    )

    sealed class State {
        object Idle : State()
        object Checking : State()
        object UpToDate : State()
        data class Available(val info: UpdateInfo) : State()
        data class Downloading(val info: UpdateInfo, val progress: Int) : State()
        data class ReadyToInstall(val info: UpdateInfo, val apkFile: File) : State()
        data class Failed(val info: UpdateInfo?, val message: String, val duringDownload: Boolean) : State()
    }

    private val _state = MutableStateFlow<State>(State.Idle)
    val state: StateFlow<State> = _state.asStateFlow()

    // Свой скоуп, а не переданный снаружи — загрузка APK должна пережить
    // экран, с которого её запустили (пользователь мог уйти с Настроек,
    // пока файл ещё качается), тот же приём, что у ServerStore.ioScope.
    private val ioScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    /** Тихая проверка при каждом запуске приложения — как и у
     *  GeoAssets.refreshOnLaunchBlocking(), ошибку (нет сети, GitHub
     *  недоступен) никому не показываем, приложение просто остаётся в
     *  Idle: раздражать баннером на ровном месте не нужно, а как только
     *  реальная новая версия появится, эта же проверка её найдёт при
     *  следующем запуске. */
    @Volatile private var lastAutoCheck = 0L

    /** Каждое открытие приложения (onResume): проверяем снова, если с прошлой
     *  автоматической проверки прошло больше 10 минут и обновление ещё не
     *  найдено, — процесс на телефоне может жить днями. */
    fun checkOnOpen() {
        when (_state.value) {
            is State.Checking, is State.Available, is State.Downloading, is State.ReadyToInstall -> return
            else -> Unit
        }
        if (System.currentTimeMillis() - lastAutoCheck < 10 * 60 * 1000L) return
        checkOnLaunch()
    }

    fun checkOnLaunch() {
        lastAutoCheck = System.currentTimeMillis()
        _state.value = State.Checking
        ioScope.launch {
            try {
                val info = checkBlocking(BuildConfig.VERSION_NAME)
                _state.value = if (info != null) State.Available(info) else State.Idle
            } catch (e: Exception) {
                _state.value = State.Idle
            }
        }
    }

    /** Проверка по кнопке "Проверить обновления" в Настройках — в отличие
     *  от checkOnLaunch(), тут результат (и "версия последняя", и ошибку)
     *  нужно показать явно, раз пользователь сам попросил проверить. */
    fun checkManually() {
        _state.value = State.Checking
        ioScope.launch {
            try {
                val info = checkBlocking(BuildConfig.VERSION_NAME)
                _state.value = if (info != null) State.Available(info) else State.UpToDate
            } catch (e: Exception) {
                _state.value = State.Failed(
                    info = null,
                    message = e.message ?: L.t("Не удалось проверить обновления.", "Could not check for updates."),
                    duringDownload = false,
                )
            }
        }
    }

    fun startDownload(context: Context, info: UpdateInfo) {
        _state.value = State.Downloading(info, 0)
        val appContext = context.applicationContext
        ioScope.launch {
            try {
                val file = downloadApkBlocking(appContext, info) { progress ->
                    _state.value = State.Downloading(info, progress)
                }
                _state.value = State.ReadyToInstall(info, file)
            } catch (e: Exception) {
                if (rejectedAssets.contains(info.downloadUrl + "#" + info.sha256)) {
                    val alternate = runCatching { checkBlocking(BuildConfig.VERSION_NAME) }.getOrNull()
                    if (alternate != null) { _state.value = State.Available(alternate); return@launch }
                }
                // Сбой сети/GitHub после всех попыток — даём скачать вручную.
                val manual = e is UpdateException && e.retryable && openReleasePage(appContext, info)
                val reason = e.message ?: L.t("Не удалось скачать обновление.", "Could not download the update.")
                _state.value = State.Failed(
                    info = info,
                    message = if (manual) {
                        L.t("$reason Страница релиза открыта в браузере — можно скачать вручную.",
                            "$reason The release page opened in the browser — you can download it manually.")
                    } else {
                        reason
                    },
                    duringDownload = true,
                )
            }
        }
    }

    /** Скрыть баннер/сбросить статус (например, после закрытия сообщения
     *  об ошибке) — саму найденную версию не забываем, при следующем
     *  запуске или ручной проверке она найдётся снова. */
    fun dismiss() {
        _state.value = State.Idle
    }

    /** Блокирующий вызов — звать только с Dispatchers.IO. Возвращает
     *  null, если релиз на GitHub не новее текущей версии. */
    fun checkBlocking(currentVersion: String): UpdateInfo? = discover { repo -> loadRepo(repo, currentVersion) }

    internal fun discover(load: (String) -> UpdateInfo?): UpdateInfo? {
        val sources = if (TV_CHANNEL) listOf(CANONICAL_REPO) else listOf(CANONICAL_REPO, LEGACY_REPO)
        val executor = Executors.newFixedThreadPool(sources.size)
        try {
            val tasks = sources.map { repo -> java.util.concurrent.Callable { load(repo) } }
            // One shared deadline, not two sequential network timeouts.
            val futures = executor.invokeAll(tasks, 25, TimeUnit.SECONDS)
            var succeeded = false
            val candidates = futures.mapNotNull { f ->
                try { f.get().also { succeeded = true } } catch (_: Exception) { null }
            }
            if (!succeeded) throw UpdateException(L.t("Не удалось проверить источники обновлений.", "Could not check update sources."), true)
            return candidates.reduceOrNull { best, next -> if (isNewerVersion(next.version, best.version)) next else best }
        } finally { executor.shutdownNow() }
    }

    // Testable transport seam: production still uses the exact same HTTPS
    // URLConnection, deadlines, parser and redirect policy; no endpoint override.
    internal fun loadRepo(repo: String, currentVersion: String,
        openConnection: (String) -> HttpURLConnection = { URL(it).openConnection() as HttpURLConnection }): UpdateInfo? {
        val canonical = repo == CANONICAL_REPO
        val api = "https://api.github.com/repos/$repo/releases" + if (canonical) "?per_page=100" else "/latest"
        val connection = openConnection(api)
        connection.connectTimeout = CONNECT_TIMEOUT_MS
        connection.readTimeout = READ_TIMEOUT_MS
        connection.setRequestProperty("Accept", "application/vnd.github+json")
        connection.instanceFollowRedirects = false
        try {
            val code = connection.responseCode
            if (code == 404) return null
            if (code != 200) throw UpdateException("GitHub HTTP $code")
            val out = java.io.ByteArrayOutputStream()
            connection.inputStream.use { input ->
                val buffer = ByteArray(8192)
                while (true) { val n = input.read(buffer); if (n < 0) break; if (out.size() + n > 4 * 1024 * 1024) throw UpdateException("Release metadata too large"); out.write(buffer,0,n) }
            }
            val body = out.toString("UTF-8")
            val releases = if (canonical) JSONArray(body) else JSONArray().put(JSONObject(body))
            if (releases.length() > 100) throw UpdateException("Release list too large")
            return (0 until releases.length()).mapNotNull { i -> releases.optJSONObject(i)?.let { parseRelease(it, repo, currentVersion) } }
                .filterNot { rejectedAssets.contains(it.downloadUrl + "#" + it.sha256) }
                .reduceOrNull { best, next -> if (isNewerVersion(next.version, best.version)) next else best }
        } finally { connection.disconnect() }
    }

    internal fun parseRelease(json: JSONObject, repo: String, currentVersion: String): UpdateInfo? {
        if (repo != CANONICAL_REPO && (TV_CHANNEL || repo != LEGACY_REPO)) return null
        if (!json.has("draft") || !json.has("prerelease") || json.optBoolean("draft", true) || json.optBoolean("prerelease", true)) return null
        val prefix = if (repo == CANONICAL_REPO) (if (TV_CHANNEL) "android-tv-v" else "android-v") else "v"
        val tag = json.optString("tag_name", "")
        if (!tag.startsWith(prefix)) return null
        val version = tag.removePrefix(prefix)
        if (!isNewerVersion(version, currentVersion)) return null
        val expected = if (TV_CHANNEL) "LifeVPN-TV-$version.apk" else "LifeVPN-$version.apk"
        val assets = json.optJSONArray("assets") ?: return null
        if (assets.length() > 100) return null
        val matches = (0 until assets.length()).mapNotNull { assets.optJSONObject(it) }.filter { it.optString("name") == expected }
        val asset = matches.singleOrNull() ?: return null
        val url = asset.optString("browser_download_url")
        val size = asset.optLong("size", 0L)
        val digest = asset.optString("digest")
        if (url != "https://github.com/$repo/releases/download/$tag/$expected" || size !in 1..MAX_APK_BYTES || !Regex("sha256:[0-9a-f]{64}").matches(digest)) return null
        return UpdateInfo(version, tag, json.optString("body", "").take(65536), url, size, digest.removePrefix("sha256:"), repo)
    }

    internal fun isOwnReleaseAsset(url: String): Boolean {
        val repositories = if (TV_CHANNEL) listOf(CANONICAL_REPO) else listOf(CANONICAL_REPO, LEGACY_REPO)
        return repositories.any { repo ->
            val base = "https://github.com/$repo/releases/download/"
            if (!url.startsWith(base)) false else {
                val path = url.removePrefix(base).split('/')
                val prefix = if (repo == CANONICAL_REPO) (if (TV_CHANNEL) "android-tv-v" else "android-v") else "v"
                val tag = path.firstOrNull().orEmpty()
                val version = tag.removePrefix(prefix)
                path.size == 2 && tag.startsWith(prefix) && versionParts(version) != null && path[1] == (if (TV_CHANNEL) "LifeVPN-TV-$version.apk" else "LifeVPN-$version.apk")
            }
        }
    }

    /** Верхняя граница размера APK — защита от бесконечной загрузки. */
    private const val MAX_APK_BYTES = 400L * 1024 * 1024

    /**
     * Проверка скачанного APK ДО запуска системного установщика: тот же
     * пакет, более новый versionCode и тот же сертификат подписи, что
     * закреплён в IntegrityGuard (ключ издателя). Системный установщик всё
     * равно проверит подпись сам — это лишь раннее и понятное отклонение
     * чужого файла, а не замена его проверки.
     */
    @Suppress("DEPRECATION")
    internal fun verifyDownloadedApk(context: Context, apk: File, expectedVersion: String? = null) {
        val pm = context.packageManager
        val flags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) PackageManager.GET_SIGNING_CERTIFICATES else PackageManager.GET_SIGNATURES
        val archive: PackageInfo = pm.getPackageArchiveInfo(apk.absolutePath, flags)
            ?: throw UpdateException(L.t("Скачанный файл не является APK.", "The downloaded file is not an APK."))
        if (expectedVersion != null && archive.versionName != expectedVersion) throw UpdateException("APK version does not match release")
        if (archive.packageName != context.packageName) {
            throw UpdateException(L.t("В скачанном APK другое приложение — обновление не установлено.", "The downloaded APK is a different app — the update was not installed."))
        }
        val installed = pm.getPackageInfo(context.packageName, 0)
        val archiveCode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) archive.longVersionCode else archive.versionCode.toLong()
        val installedCode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) installed.longVersionCode else installed.versionCode.toLong()
        if (archiveCode <= installedCode) {
            throw UpdateException(L.t("Скачанный APK не новее установленной версии.", "The downloaded APK is not newer than the installed version."))
        }
        val signers = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val info = archive.signingInfo ?: throw UpdateException(L.t("APK не подписан.", "The APK is not signed."))
            // При ротации ключа допустима цепочка: в истории должен быть наш сертификат.
            if (info.hasMultipleSigners()) info.apkContentsSigners else info.signingCertificateHistory
        } else {
            archive.signatures
        }
        val hashes = signers?.map { IntegrityGuard.sha256Hex(it.toByteArray()) }.orEmpty()
        if (hashes.none { it.equals(IntegrityGuard.EXPECTED_SHA256, ignoreCase = true) }) {
            throw UpdateException(L.t("APK подписан чужим ключом — обновление не установлено.", "The APK is signed with a different key — the update was not installed."))
        }
    }

    /** Простое сравнение версий вида "2.3.0" по числовым компонентам —
     *  ни SemVer с суффиксами (-beta и т.п.), ни версии другой длины тут
     *  не встречаются, у проекта всегда versionName вида "X.Y.Z". */
    private fun versionParts(value: String): List<Int>? {
        val basic = "(0|[1-9][0-9]{0,8})\\.(0|[1-9][0-9]{0,8})\\.(0|[1-9][0-9]{0,8})"
        val pattern = if (TV_CHANNEL) "$basic(?:-tv\\.([1-9][0-9]{0,8}))?" else basic
        val match = Regex(pattern).matchEntire(value) ?: return null
        val base = match.groupValues.drop(1).take(3).map { it.toIntOrNull() ?: return null }
        if (!TV_CHANNEL) return base
        // A final TV release outranks its preview, but phone tags never enter this feed.
        return base + (match.groupValues.getOrNull(4)?.toIntOrNull() ?: Int.MAX_VALUE)
    }
    private fun isNewerVersion(remote: String, current: String): Boolean {
        val a = versionParts(remote) ?: return false; val b = versionParts(current) ?: return false
        for (i in a.indices) if (a[i] != b[i]) return a[i] > b[i]
        return false
    }

    /** Страница релиза на GitHub: запасной путь, если скачать не вышло. */
    private fun openReleasePage(context: Context, info: UpdateInfo): Boolean = try {
        val page = "https://github.com/${info.repository}/releases/tag/${Uri.encode(info.tagName)}"
        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(page)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        true
    } catch (e: Exception) {
        false
    }

    /** Ответ сервера, который стоит повторить: 408, 429 и 5xx. */
    internal fun isRetryableStatus(code: Int): Boolean = code == 408 || code == 429 || code in 500..599

    /**
     * План попыток скачивания: хранилище файлов GitHub временами отвечает
     * 503/504 или не отвечает вовсе, а путь через VPN-сервер может быть хуже
     * прямого. Две попытки обычным путём (через туннель, если VPN включён),
     * затем две напрямую мимо туннеля, с паузами. Подлинность от пути не
     * зависит: APK всё равно проверяется по сертификату издателя.
     */
    internal data class Step(val direct: Boolean, val delayMs: Long)

    internal val DOWNLOAD_PLAN = listOf(Step(false, 0), Step(false, 2_000), Step(true, 3_000), Step(true, 6_000))

    /** Прогоняет план: повторяет только UpdateException с retryable. */
    internal fun <T> withRetries(
        plan: List<Step> = DOWNLOAD_PLAN,
        sleep: (Long) -> Unit = { Thread.sleep(it) },
        attempt: (direct: Boolean) -> T,
    ): T {
        var last: Exception = UpdateException(L.t("Не удалось скачать обновление.", "Could not download the update."))
        for (step in plan) {
            if (step.delayMs > 0) sleep(step.delayMs)
            try {
                return attempt(step.direct)
            } catch (e: UpdateException) {
                last = e
                if (!e.retryable) throw e
            }
        }
        throw last
    }

    /** Открытый ответ на скачивание — одинаковый для обоих путей. */
    private class Opened(val code: Int, val contentLength: Long, val input: java.io.InputStream, val close: () -> Unit)

    private fun open(url: URL, direct: Boolean): Opened {
        if (direct) {
            val response = DirectHttp.get(url, "LifeVPN/${BuildConfig.VERSION_NAME}", READ_TIMEOUT_MS, releaseHosts)
            return Opened(response.code, response.contentLength, response.body) { response.close() }
        }
        var current = url
        repeat(6) { step ->
            if (current.protocol != "https" || current.host !in releaseHosts || current.port != -1 || current.userInfo != null) throw UpdateException("Untrusted release redirect")
            val connection = current.openConnection() as HttpURLConnection
            connection.connectTimeout = CONNECT_TIMEOUT_MS
            connection.readTimeout = READ_TIMEOUT_MS
            connection.instanceFollowRedirects = false
            val code = try { connection.responseCode } catch (e: Exception) { connection.disconnect(); throw e }
            if (code in setOf(301, 302, 303, 307, 308)) {
                val location = connection.getHeaderField("Location"); connection.disconnect()
                if (location == null || step == 5) throw UpdateException("Invalid release redirect")
                current = URL(current, location)
            } else {
                val input = if (code in 200..299) connection.inputStream else java.io.ByteArrayInputStream(ByteArray(0))
                return Opened(code, connection.contentLengthLong, input) { connection.disconnect() }
            }
        }
        throw UpdateException("Too many release redirects")
    }

    /** Блокирующий вызов — звать только с Dispatchers.IO. Качает APK во
     *  временный файл в кэше приложения (через staging-файл, чтобы
     *  оборванная закачка не оставила на диске огрызок) и возвращает
     *  готовый проверенный файл. onProgress зовётся с процентом (0..100),
     *  если сервер прислал Content-Length. */
    private fun downloadApkBlocking(context: Context, info: UpdateInfo, onProgress: (Int) -> Unit): File {
        if (!isOwnReleaseAsset(info.downloadUrl)) {
            throw UpdateException(L.t("Неверная ссылка на APK.", "Invalid APK link."))
        }
        val url = URL(info.downloadUrl)
        val dir = File(context.cacheDir, "updates").apply { mkdirs() }
        val staging = File(dir, "update.apk.part")
        val destination = File(dir, "LifeVPN-${info.version}.apk")

        withRetries { direct ->
            onProgress(0)
            downloadOnce(url, direct, info, staging, onProgress)
        }

        try {
            val digest = MessageDigest.getInstance("SHA-256")
            staging.inputStream().use { input -> val buffer = ByteArray(65536); while (true) { val n = input.read(buffer); if (n < 0) break; digest.update(buffer, 0, n) } }
            val actual = digest.digest().joinToString("") { "%02x".format(it) }
            if (info.sha256.isNotEmpty() && actual != info.sha256) throw UpdateException("APK release digest mismatch")
            verifyDownloadedApk(context, staging, info.version)
        } catch (e: Exception) {
            staging.delete()
            synchronized(rejectedAssets) { if (rejectedAssets.size >= 32) rejectedAssets.clear(); rejectedAssets.add(info.downloadUrl + "#" + info.sha256) }
            throw e
        }
        if (destination.exists()) destination.delete()
        if (!staging.renameTo(destination)) {
            throw UpdateException(L.t("Не удалось сохранить APK на диск.", "Could not save the APK to disk."))
        }
        onProgress(100)
        return destination
    }

    /** Одна попытка: сетевые сбои и 408/429/5xx — retryable. */
    private fun downloadOnce(url: URL, direct: Boolean, info: UpdateInfo, staging: File, onProgress: (Int) -> Unit) {
        val opened = try {
            open(url, direct)
        } catch (e: java.io.IOException) {
            throw UpdateException(
                L.t("Не удалось подключиться к GitHub (${e.message ?: "таймаут"}).", "Could not connect to GitHub (${e.message ?: "timeout"})."),
                retryable = true,
            )
        }
        try {
            val code = opened.code
            if (code !in 200..299) {
                throw UpdateException(
                    L.t("GitHub вернул код $code при скачивании.", "GitHub returned code $code while downloading."),
                    retryable = isRetryableStatus(code),
                )
            }
            val total = opened.contentLength
            var readBytes = 0L
            try {
                opened.input.use { input ->
                    staging.outputStream().use { output ->
                        val buffer = ByteArray(64 * 1024)
                        while (true) {
                            val n = input.read(buffer)
                            if (n == -1) break
                            output.write(buffer, 0, n)
                            readBytes += n
                            val cap = if (info.apkSizeBytes > 0) info.apkSizeBytes else MAX_APK_BYTES
                            if (readBytes > cap) {
                                throw UpdateException(L.t("Файл больше, чем объявлено в релизе.", "The file is larger than the release declares."))
                            }
                            if (total > 0) {
                                onProgress(((readBytes * 100) / total).toInt().coerceIn(0, 100))
                            }
                        }
                    }
                }
            } catch (e: java.io.IOException) {
                staging.delete()
                throw UpdateException(
                    L.t("Скачивание оборвалось (${e.message ?: "таймаут"}).", "The download was interrupted (${e.message ?: "timeout"})."),
                    retryable = true,
                )
            } catch (e: UpdateException) {
                staging.delete()
                throw e
            }

            if ((total > 0 && readBytes != total) || (info.apkSizeBytes > 0 && readBytes != info.apkSizeBytes)) {
                staging.delete()
                throw UpdateException(L.t("Файл пришёл обрезанным.", "The file arrived truncated."), retryable = true)
            }
        } finally {
            opened.close()
        }
    }

    /** На Android 8+ система разрешает установку из конкретных источников
     *  индивидуально (per-app) — до неё это был один общий тумблер
     *  "Неизвестные источники", и попытка установки сама по себе
     *  провоцирует системный запрос, поэтому раньше проверять нечего. */
    fun canInstallPackages(context: Context): Boolean =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            context.packageManager.canRequestPackageInstalls()
        } else {
            true
        }

    fun openInstallPermissionSettings(context: Context) {
        val intent = Intent(
            Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
            Uri.parse("package:${context.packageName}"),
        ).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }

    /** Запускает системный установщик пакетов на скачанном APK через
     *  FileProvider (content:// URI — начиная с Android 7 обычный
     *  file:// URI из другого приложения запрещён StrictMode). */
    fun installUpdate(context: Context, apkFile: File) {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", apkFile)
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(intent)
    }
}
