package com.dexdumper.xposed

import android.app.Application
import android.content.Context
import android.content.pm.ApplicationInfo
import android.os.Build
import de.robv.android.xposed.IXposedHookLoadPackage
import de.robv.android.xposed.IXposedHookZygoteInit
import de.robv.android.xposed.XC_MethodHook
import de.robv.android.xposed.XposedBridge
import de.robv.android.xposed.XposedHelpers
import de.robv.android.xposed.callbacks.XC_LoadPackage
import java.io.File
import java.io.IOException
import java.util.concurrent.atomic.AtomicBoolean
import java.util.zip.ZipEntry
import java.util.zip.ZipFile

class HookEntry : IXposedHookLoadPackage, IXposedHookZygoteInit {
    override fun initZygote(startupParam: IXposedHookZygoteInit.StartupParam) {
        modulePath = startupParam.modulePath
    }

    override fun handleLoadPackage(lpparam: XC_LoadPackage.LoadPackageParam) {
        if (!shouldHandle(lpparam)) return

        XposedHelpers.findAndHookMethod(
            Application::class.java,
            "attach",
            Context::class.java,
            object : XC_MethodHook() {
                override fun afterHookedMethod(param: MethodHookParam) {
                    val context = param.args.firstOrNull() as? Context ?: return
                    loadDexDumperOnce(context, lpparam.packageName)
                }
            },
        )
    }

    companion object {
        private const val TAG = "DexDumperXposed"
        private const val MODULE_PACKAGE = "com.dexdumper.xposed"
        private const val NATIVE_LIBRARY_NAME = "libdexdumper.so"

        private val loadedInProcess = AtomicBoolean(false)

        @Volatile
        private var modulePath: String? = null

        private fun shouldHandle(lpparam: XC_LoadPackage.LoadPackageParam?): Boolean {
            val packageName = lpparam?.packageName ?: return false
            if (packageName == MODULE_PACKAGE) return false
            if (lpparam.processName != null && packageName != lpparam.processName) return false
            return !lpparam.appInfo.isSystemApp()
        }

        private fun ApplicationInfo?.isSystemApp(): Boolean {
            if (this == null) return false
            val systemFlags = ApplicationInfo.FLAG_SYSTEM or ApplicationInfo.FLAG_UPDATED_SYSTEM_APP
            return flags and systemFlags != 0
        }

        private fun loadDexDumperOnce(context: Context, packageName: String) {
            if (!loadedInProcess.compareAndSet(false, true)) return

            runCatching {
                val libraryFile = extractNativeLibrary(context)
                System.load(libraryFile.absolutePath)
                log("loaded ${libraryFile.absolutePath} into $packageName")
            }.onFailure { throwable ->
                loadedInProcess.set(false)
                log(throwable)
            }
        }

        @Throws(IOException::class)
        private fun extractNativeLibrary(context: Context): File {
            val path = modulePath
            if (path.isNullOrEmpty()) {
                throw IOException("Xposed module path is unavailable")
            }

            val outputDirectory = File(context.codeCacheDir, "dexdumper-xposed")
            if (!outputDirectory.exists() && !outputDirectory.mkdirs()) {
                throw IOException("Failed to create ${outputDirectory.absolutePath}")
            }

            ZipFile(path).use { zipFile ->
                for (abi in supportedAbis()) {
                    val entryName = "lib/$abi/$NATIVE_LIBRARY_NAME"
                    val entry = zipFile.getEntry(entryName) ?: continue
                    val outputFile = File(outputDirectory, "$abi-$NATIVE_LIBRARY_NAME")
                    if (!outputFile.isExtracted(entry)) {
                        zipFile.copyEntry(entry, outputFile)
                    }
                    return outputFile
                }
            }

            throw IOException("No compatible $NATIVE_LIBRARY_NAME found in module APK")
        }

        private fun supportedAbis(): Array<String> =
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
                Build.SUPPORTED_ABIS
            } else {
                arrayOf(Build.CPU_ABI, Build.CPU_ABI2)
            }

        private fun File.isExtracted(entry: ZipEntry): Boolean = isFile && length() == entry.size

        @Throws(IOException::class)
        private fun ZipFile.copyEntry(entry: ZipEntry, outputFile: File) {
            val temporaryFile = File(outputFile.parentFile, "${outputFile.name}.tmp")
            getInputStream(entry).use { input ->
                temporaryFile.outputStream().use { output ->
                    input.copyTo(output, bufferSize = 16 * 1024)
                }
            }
            if (!temporaryFile.renameTo(outputFile)) {
                throw IOException("Failed to replace ${outputFile.absolutePath}")
            }
            outputFile.setReadable(true, true)
            outputFile.setExecutable(true, true)
        }

        private fun log(message: String) {
            XposedBridge.log("$TAG: $message")
        }

        private fun log(throwable: Throwable) {
            XposedBridge.log("$TAG: ${throwable.message}")
            XposedBridge.log(throwable)
        }
    }
}
