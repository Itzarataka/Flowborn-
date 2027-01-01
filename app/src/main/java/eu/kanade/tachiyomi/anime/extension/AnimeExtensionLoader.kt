package eu.kanade.tachiyomi.anime.extension

import android.content.Context
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.core.content.pm.PackageInfoCompat
import eu.kanade.tachiyomi.animesource.AnimeSource
import eu.kanade.tachiyomi.animesource.AnimeSourceFactory
import eu.kanade.tachiyomi.util.lang.Hash
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.withContext
import logcat.LogPriority
import mihon.data.dalvik.DelegateLastClassLoaderCompat
import tachiyomi.core.common.util.system.logcat
import java.io.File

internal object AnimeExtensionLoader {
    const val EXTENSION_FEATURE = "tachiyomi.animeextension"
    private const val PRIVATE_EXTENSION_SUFFIX = "apk"
    private const val PRIVATE_DIR = "animeextensions"

    val SUPPORTED_LIB_VERSIONS = listOf(14.0, 16.0, 17.0)

    // extensions-lib v16+ metadata (see aniyomiorg/extensions-lib README).
    private const val METADATA_NAME = "aniyomix.name"
    // Older Aniyomi extensions used the label "Aniyomi: <name>" instead of metadata.
    private const val METADATA_NAME_LEGACY = "tachiyomix.anime.name"
    private const val METADATA_NAME_FALLBACK = "tachiyomix.name"
    private const val METADATA_EXTENSION_LIB = "aniyomix.extensionLib"
    private const val METADATA_EXTENSION_LIB_LEGACY = "tachiyomix.extensionLib"
    private const val METADATA_EXTENSION_LIB_FALLBACK = "tachiyomix.animeExtensionLib"
    private const val METADATA_SOURCE_CLASS = "tachiyomi.animeextension.class"
    private const val METADATA_SOURCE_CLASS_LEGACY = "tachiyomix.anime.class"
    private const val METADATA_SOURCE_CLASS_FALLBACK = "tachiyomix.extension.class"
    private const val METADATA_SOURCE_CLASS_FALLBACK_LEGACY = "tachiyomi.extension.class"
    private const val METADATA_SOURCE_FACTORY = "tachiyomi.animeextension.factory"
    private const val METADATA_SOURCE_FACTORY_LEGACY = "tachiyomix.anime.factory"
    private const val METADATA_SOURCE_FACTORY_FALLBACK = "tachiyomix.extension.factory"

    private val NAME_PREFIX_REGEX = Regex(
        "^(?:Aniyomi|Tachiyomi|Mihon|Flowborn|Komikku|Yokai)\\s*:\\s*",
        RegexOption.IGNORE_CASE,
    )

    private val PACKAGE_FLAGS: Int = PackageManager.GET_CONFIGURATIONS or
        PackageManager.GET_META_DATA or
        PackageManager.GET_SIGNATURES or
        (if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) PackageManager.GET_SIGNING_CERTIFICATES else 0)

    fun getPrivateExtensionDir(context: Context): File = File(context.filesDir, PRIVATE_DIR).apply { mkdirs() }

    fun installPrivateExtensionFile(context: Context, sourceFile: File, pkgName: String) {
        val dir = getPrivateExtensionDir(context)
        val target = File(dir, "$pkgName.$PRIVATE_EXTENSION_SUFFIX")
        val staged = File(dir, "${target.name}.part")
        try {
            sourceFile.copyTo(staged, overwrite = true)
            staged.setReadOnly()
            if (!staged.renameTo(target)) {
                target.setWritable(true)
                staged.copyTo(target, overwrite = true)
                staged.delete()
            }
            target.setReadOnly()
        } finally {
            if (staged.exists()) staged.delete()
        }
    }

    fun uninstallPrivateExtension(context: Context, pkgName: String) {
        File(getPrivateExtensionDir(context), "$pkgName.$PRIVATE_EXTENSION_SUFFIX").delete()
    }

    fun getPrivateExtensionFile(context: Context, pkgName: String): File =
        File(getPrivateExtensionDir(context), "$pkgName.$PRIVATE_EXTENSION_SUFFIX")

    fun getArchivePackageInfo(context: Context, file: File): PackageInfo? {
        return context.packageManager.getPackageArchiveInfo(file.absolutePath, PACKAGE_FLAGS)
            ?.also { fixBasePaths(it, file.absolutePath) }
    }

    fun getPackageInfo(context: Context, pkgName: String): PackageInfo? {
        val privateFile = getPrivateExtensionFile(context, pkgName)
        val privateInfo = if (privateFile.isFile) {
            context.packageManager.getPackageArchiveInfo(privateFile.absolutePath, PACKAGE_FLAGS)
                ?.also { fixBasePaths(it, privateFile.absolutePath) }
        } else {
            null
        }
        val sharedInfo = try {
            context.packageManager.getPackageInfo(pkgName, PACKAGE_FLAGS)
        } catch (_: PackageManager.NameNotFoundException) {
            null
        }
        return listOfNotNull(sharedInfo, privateInfo)
            .maxByOrNull { PackageInfoCompat.getLongVersionCode(it) }
    }

    fun isPackageAnAnimeExtension(pkgInfo: PackageInfo): Boolean =
        pkgInfo.reqFeatures.orEmpty().any { it.name == EXTENSION_FEATURE }

    fun isPrivateExtensionInstalled(context: Context, pkgName: String): Boolean =
        getPrivateExtensionFile(context, pkgName).isFile

    suspend fun loadExtensions(
        context: Context,
        trustedSignatures: Set<String>,
        alreadyLoaded: Map<String, AnimeExtension.Loaded> = emptyMap(),
    ): List<AnimeExtension> {
        val pkgManager = context.packageManager
        val installedPkgs = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pkgManager.getInstalledPackages(PackageManager.PackageInfoFlags.of(PACKAGE_FLAGS.toLong()))
        } else {
            @Suppress("DEPRECATION")
            pkgManager.getInstalledPackages(PACKAGE_FLAGS)
        }

        val sharedPkgs = installedPkgs
            .asSequence()
            .filter { isPackageAnAnimeExtension(it) }
            .map { ExtensionPackage(it, isShared = true) }

        val privatePkgs = getPrivateExtensionDir(context)
            .listFiles()
            ?.asSequence()
            ?.filter { it.isFile && it.extension == PRIVATE_EXTENSION_SUFFIX }
            ?.mapNotNull { file ->
                val info = pkgManager.getPackageArchiveInfo(file.absolutePath, PACKAGE_FLAGS)
                    ?: return@mapNotNull null
                fixBasePaths(info, file.absolutePath)
                info.takeIf { isPackageAnAnimeExtension(it) }?.let { ExtensionPackage(it, isShared = false) }
            }
            .orEmpty()

        val packages = (sharedPkgs + privatePkgs)
            .groupBy { it.info.packageName }
            .values
            .mapNotNull { candidates ->
                selectPackage(candidates.firstOrNull { it.isShared }, candidates.firstOrNull { !it.isShared })
            }

        if (packages.isEmpty()) return emptyList()

        return withContext(Dispatchers.IO) {
            packages.map { pkg ->
                async {
                    loadCatching(context, pkg, trustedSignatures, alreadyLoaded[pkg.info.packageName])
                }
            }.awaitAll()
        }
    }

    private fun selectPackage(shared: ExtensionPackage?, private: ExtensionPackage?): ExtensionPackage? {
        if (shared == null) return private
        if (private == null) return shared
        return if (PackageInfoCompat.getLongVersionCode(shared.info) >=
            PackageInfoCompat.getLongVersionCode(private.info)
        ) {
            shared
        } else {
            private
        }
    }

    private suspend fun loadCatching(
        context: Context,
        extensionPackage: ExtensionPackage,
        trustedSignatures: Set<String>,
        alreadyLoaded: AnimeExtension.Loaded?,
    ): AnimeExtension {
        return try {
            loadExtension(context, extensionPackage, trustedSignatures, alreadyLoaded)
        } catch (e: Throwable) {
            logcat(LogPriority.ERROR, e) { "Anime extension load error: ${extensionPackage.info.packageName}" }
            val pkgInfo = extensionPackage.info
            AnimeExtension.NotLoaded(
                name = pkgInfo.packageName,
                pkgName = pkgInfo.packageName,
                versionName = pkgInfo.versionName.orEmpty(),
                versionCode = PackageInfoCompat.getLongVersionCode(pkgInfo),
                isShared = extensionPackage.isShared,
                signatures = getSignatures(pkgInfo).orEmpty(),
                reason = AnimeExtension.NotLoaded.Reason.Failed,
            )
        }
    }

    private fun loadExtension(
        context: Context,
        extensionPackage: ExtensionPackage,
        trustedSignatures: Set<String>,
        alreadyLoaded: AnimeExtension.Loaded?,
    ): AnimeExtension {
        val pkgInfo = extensionPackage.info
        val appInfo = pkgInfo.applicationInfo
        val metaData = appInfo?.metaData
        val pkgName = pkgInfo.packageName
        val versionName = pkgInfo.versionName.orEmpty()
        val versionCode = PackageInfoCompat.getLongVersionCode(pkgInfo)
        val signatures = getSignatures(pkgInfo).orEmpty()

        val extName = metaData?.getString(METADATA_NAME)?.takeIf { it.isNotBlank() }
            ?: metaData?.getString(METADATA_NAME_LEGACY)?.takeIf { it.isNotBlank() }
            ?: metaData?.getString(METADATA_NAME_FALLBACK)?.takeIf { it.isNotBlank() }
            ?: appInfo?.let { info ->
                runCatching { context.packageManager.getApplicationLabel(info).toString() }
                    .getOrNull()
                    ?.replace(NAME_PREFIX_REGEX, "")
                    ?.takeIf { it.isNotBlank() }
            }
            ?: pkgName

        fun notLoaded(
            reason: AnimeExtension.NotLoaded.Reason,
            libVersion: Double? = null,
        ) = AnimeExtension.NotLoaded(
            name = extName,
            pkgName = pkgName,
            versionName = versionName,
            versionCode = versionCode,
            isShared = extensionPackage.isShared,
            signatures = signatures,
            libVersion = libVersion,
            reason = reason,
        )

        if (appInfo == null || metaData == null || versionName.isBlank()) {
            return notLoaded(AnimeExtension.NotLoaded.Reason.Malformed)
        }

        val rawLib = metaData.metaFloat(METADATA_EXTENSION_LIB)?.takeIf { it > 0f }
            ?: metaData.metaFloat(METADATA_EXTENSION_LIB_LEGACY)?.takeIf { it > 0f }
            ?: metaData.metaFloat(METADATA_EXTENSION_LIB_FALLBACK)?.takeIf { it > 0f }
        val libVersion = rawLib?.toDouble()?.let { if (it > 1000) it / 1000.0 else it }
            ?: parseLibVersion(versionName)
        if (libVersion == null || libVersion !in SUPPORTED_LIB_VERSIONS) {
            return notLoaded(AnimeExtension.NotLoaded.Reason.UnsupportedLibVersion, libVersion)
        }

        if (signatures.isEmpty()) {
            return notLoaded(AnimeExtension.NotLoaded.Reason.Unsigned, libVersion)
        }

        val isTrusted = signatures.any { it in trustedSignatures }
        if (!isTrusted) {
            return notLoaded(AnimeExtension.NotLoaded.Reason.Untrusted, libVersion)
        }

        if (alreadyLoaded != null &&
            alreadyLoaded.versionCode == versionCode &&
            alreadyLoaded.isShared == extensionPackage.isShared
        ) {
            return alreadyLoaded
        }

        val classLoader = DelegateLastClassLoaderCompat(appInfo.sourceDir, null, context.classLoader)
        val sourceClasses = metaData.getString(METADATA_SOURCE_CLASS)
            ?: metaData.getString(METADATA_SOURCE_CLASS_LEGACY)
            ?: metaData.getString(METADATA_SOURCE_CLASS_FALLBACK)
            ?: metaData.getString(METADATA_SOURCE_CLASS_FALLBACK_LEGACY)
        val factoryClass = metaData.getString(METADATA_SOURCE_FACTORY)
            ?: metaData.getString(METADATA_SOURCE_FACTORY_LEGACY)
            ?: metaData.getString(METADATA_SOURCE_FACTORY_FALLBACK)

        val sources = mutableListOf<AnimeSource>()
        if (!sourceClasses.isNullOrBlank()) {
            val classNames = sourceClasses.split(';').map { it.trim() }.filter { it.isNotEmpty() }
            for (className in classNames) {
                val resolved = if (className.startsWith(".")) pkgName + className else className
                try {
                    val instance = Class.forName(resolved, false, classLoader).getDeclaredConstructor().newInstance()
                    when (instance) {
                        is AnimeSource -> sources += instance
                        is AnimeSourceFactory -> sources += instance.createSources()
                        else -> return notLoaded(AnimeExtension.NotLoaded.Reason.Malformed, libVersion)
                    }
                } catch (e: Throwable) {
                    logcat(LogPriority.ERROR, e) { "Anime extension source error: $extName ($resolved)" }
                    return notLoaded(AnimeExtension.NotLoaded.Reason.Failed, libVersion)
                }
            }
        } else if (!factoryClass.isNullOrBlank()) {
            val resolved = if (factoryClass.startsWith(".")) pkgName + factoryClass else factoryClass
            try {
                val factory = Class.forName(resolved, true, classLoader)
                    .getDeclaredConstructor().newInstance() as? AnimeSourceFactory
                    ?: return notLoaded(AnimeExtension.NotLoaded.Reason.Malformed, libVersion)
                sources += factory.createSources()
            } catch (e: Throwable) {
                logcat(LogPriority.ERROR, e) { "Anime extension factory error: $extName" }
                return notLoaded(AnimeExtension.NotLoaded.Reason.Failed, libVersion)
            }
        } else {
            return notLoaded(AnimeExtension.NotLoaded.Reason.Malformed, libVersion)
        }

        if (sources.isEmpty()) {
            return notLoaded(AnimeExtension.NotLoaded.Reason.Malformed, libVersion)
        }

        return AnimeExtension.Loaded(
            name = extName,
            pkgName = pkgName,
            versionName = versionName,
            versionCode = versionCode,
            libVersion = libVersion,
            lang = sources.langSummary(),
            sources = sources,
            isShared = extensionPackage.isShared,
            signatures = signatures,
        )
    }

    private fun List<AnimeSource>.langSummary(): String {
        val langs = mapNotNull { it.lang.takeIf(String::isNotBlank) }.toSet()
        return when (langs.size) {
            0 -> ""
            1 -> langs.first()
            else -> "all"
        }
    }

    fun getSignatures(pkgInfo: PackageInfo): List<String>? {
        val raw = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val signingInfo = pkgInfo.signingInfo
            when {
                signingInfo == null -> null
                signingInfo.hasMultipleSigners() -> signingInfo.apkContentsSigners
                else -> signingInfo.signingCertificateHistory
            }
        } else {
            @Suppress("DEPRECATION")
            pkgInfo.signatures
        }
        return raw?.map { Hash.sha256(it.toByteArray()) }
    }

    private fun Bundle.metaFloat(key: String): Float? {
        val value = this[key] ?: return null
        return when (value) {
            is Number -> value.toFloat()
            is String -> value.trim().toFloatOrNull()
            else -> null
        }
    }

    /**
     * Older extensions (and all lib v14 builds) store the extensions-lib version as the major
     * component of the version name, e.g. "14.15" -> 14.0.
     */
    private fun parseLibVersion(versionName: String): Double? {
        val raw = versionName.trim()
        if (raw.isEmpty()) return null
        return raw.substringBeforeLast('.').toDoubleOrNull()
            ?: raw.substringBefore('.').toDoubleOrNull()
    }

    private fun fixBasePaths(info: PackageInfo, apkPath: String) {
        val appInfo = info.applicationInfo ?: return
        if (appInfo.sourceDir == null) appInfo.sourceDir = apkPath
        if (appInfo.publicSourceDir == null) appInfo.publicSourceDir = apkPath
    }

    private data class ExtensionPackage(
        val info: PackageInfo,
        val isShared: Boolean,
    )
}
