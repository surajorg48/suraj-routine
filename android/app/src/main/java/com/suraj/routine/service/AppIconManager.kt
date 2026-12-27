package com.suraj.routine.service

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.Rect
import android.net.Uri
import androidx.core.content.pm.ShortcutInfoCompat
import androidx.core.content.pm.ShortcutManagerCompat
import androidx.core.graphics.drawable.IconCompat
import com.suraj.routine.MainActivity
import java.io.File

data class AppIconVariant(
    val id: String,
    val title: String,
    val aliasClassName: String,
    val previewBgHex: Long,
    val previewFgHex: Long
)

object AppIconManager {

    val PRESET_ICONS = listOf(
        AppIconVariant("lime", "Electric Lime (Default)", "com.suraj.routine.IconLime", 0xFF0E0E10, 0xFFA3E635),
        AppIconVariant("orange", "Flame Orange", "com.suraj.routine.IconOrange", 0xFF263137, 0xFFF4510B),
        AppIconVariant("blue", "Azure Blue", "com.suraj.routine.IconBlue", 0xFF0B192E, 0xFF0A84FF),
        AppIconVariant("green", "Emerald Green", "com.suraj.routine.IconGreen", 0xFF0B2214, 0xFF30D158),
        AppIconVariant("red", "Crimson Power", "com.suraj.routine.IconRed", 0xFF2B0D0C, 0xFFFF453A),
        AppIconVariant("christmas", "Christmas Pine", "com.suraj.routine.IconChristmas", 0xFF102418, 0xFF30D158)
    )

    fun switchLauncherIconPreset(context: Context, iconId: String): Boolean {
        val chosen = PRESET_ICONS.firstOrNull { it.id == iconId } ?: return false
        val pm = context.packageManager
        val pkg = context.packageName
        return try {
            // Enable the newly chosen alias first, then disable others so launcher retains an active entry cleanly
            pm.setComponentEnabledSetting(
                ComponentName(pkg, chosen.aliasClassName),
                PackageManager.COMPONENT_ENABLED_STATE_ENABLED,
                PackageManager.DONT_KILL_APP
            )
            PRESET_ICONS.forEach { item ->
                if (item.id != chosen.id) {
                    pm.setComponentEnabledSetting(
                        ComponentName(pkg, item.aliasClassName),
                        PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
                        PackageManager.DONT_KILL_APP
                    )
                }
            }
            true
        } catch (_: Exception) {
            false
        }
    }

    /**
     * Saves user's Gallery photo locally and optionally creates a Pinned Home Screen Launcher Shortcut
     * displaying that custom photo as its icon (Android OS permits custom bitmap icons via pinned shortcuts).
     */
    fun saveCustomIconPhoto(context: Context, uri: Uri): File? {
        return try {
            val dest = File(context.filesDir, "custom_app_icon.jpg")
            context.contentResolver.openInputStream(uri)?.use { input ->
                val bmp = BitmapFactory.decodeStream(input) ?: return null
                val cropped = cropSquare(bmp, 512)
                dest.outputStream().use { out ->
                    cropped.compress(Bitmap.CompressFormat.JPEG, 92, out)
                }
            }
            if (dest.exists()) dest else null
        } catch (_: Exception) {
            null
        }
    }

    fun getSavedCustomIconFile(context: Context): File? {
        val f = File(context.filesDir, "custom_app_icon.jpg")
        return if (f.exists()) f else null
    }

    fun pinCustomPhotoHomeShortcut(context: Context, photoFile: File): Boolean {
        return try {
            if (!ShortcutManagerCompat.isRequestPinShortcutSupported(context)) return false
            val raw = BitmapFactory.decodeFile(photoFile.absolutePath) ?: return false
            val squared = cropSquare(raw, 256)
            val rounded = roundBitmap(squared)
            val launchIntent = Intent(context, MainActivity::class.java).apply {
                action = Intent.ACTION_VIEW
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            val shortcut = ShortcutInfoCompat.Builder(context, "suraj_custom_photo_icon_${System.currentTimeMillis()}")
                .setShortLabel("Suraj Routine")
                .setLongLabel("Suraj Routine ${com.suraj.routine.data.AppVersion.VERSION_LABEL}")
                .setIcon(IconCompat.createWithBitmap(rounded))
                .setIntent(launchIntent)
                .build()
            ShortcutManagerCompat.requestPinShortcut(context, shortcut, null)
            true
        } catch (_: Exception) {
            false
        }
    }

    private fun cropSquare(src: Bitmap, targetSize: Int): Bitmap {
        val side = minOf(src.width, src.height)
        val xOff = (src.width - side) / 2
        val yOff = (src.height - side) / 2
        val square = Bitmap.createBitmap(src, xOff, yOff, side, side)
        return Bitmap.createScaledBitmap(square, targetSize, targetSize, true)
    }

    private fun roundBitmap(src: Bitmap): Bitmap {
        val out = Bitmap.createBitmap(src.width, src.height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        val rect = Rect(0, 0, src.width, src.height)
        canvas.drawCircle(src.width / 2f, src.height / 2f, src.width / 2f, paint)
        paint.xfermode = PorterDuffXfermode(PorterDuff.Mode.SRC_IN)
        canvas.drawBitmap(src, rect, rect, paint)
        return out
    }
}

