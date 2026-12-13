package com.aura.musicplayer.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import com.aura.musicplayer.MainActivity
import com.aura.musicplayer.R
import com.aura.musicplayer.audio.AuraPlaybackController

class AuraAppWidgetProvider : AppWidgetProvider() {

    companion object {
        const val ACTION_PLAY_PAUSE = "com.aura.musicplayer.WIDGET_PLAY_PAUSE"
        const val ACTION_NEXT = "com.aura.musicplayer.WIDGET_NEXT"
        const val ACTION_PREV = "com.aura.musicplayer.WIDGET_PREV"

        fun updateAllWidgets(
            context: Context,
            title: String,
            artist: String,
            isPlaying: Boolean
        ) {
            val manager = AppWidgetManager.getInstance(context)
            val ids = manager.getAppWidgetIds(ComponentName(context, AuraAppWidgetProvider::class.java))
            if (ids.isEmpty()) return

            val views = buildRemoteViews(context, title, artist, isPlaying)
            ids.forEach { id ->
                manager.updateAppWidget(id, views)
            }
        }

        private fun buildRemoteViews(
            context: Context,
            title: String,
            artist: String,
            isPlaying: Boolean
        ): RemoteViews {
            val views = RemoteViews(context.packageName, R.layout.widget_aura_player)
            views.setTextViewText(R.id.widget_title, title)
            views.setTextViewText(R.id.widget_artist, artist)
            views.setImageViewResource(
                R.id.widget_play_pause,
                if (isPlaying) android.R.drawable.ic_media_pause else android.R.drawable.ic_media_play
            )

            val openIntent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
            }
            val openPi = PendingIntent.getActivity(
                context, 0, openIntent, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
            )
            views.setOnClickPendingIntent(R.id.widget_root, openPi)

            views.setOnClickPendingIntent(R.id.widget_play_pause, actionPi(context, ACTION_PLAY_PAUSE, 1))
            views.setOnClickPendingIntent(R.id.widget_next, actionPi(context, ACTION_NEXT, 2))
            views.setOnClickPendingIntent(R.id.widget_prev, actionPi(context, ACTION_PREV, 3))
            return views
        }

        private fun actionPi(context: Context, action: String, reqCode: Int): PendingIntent {
            val intent = Intent(context, AuraAppWidgetProvider::class.java).apply {
                this.action = action
            }
            return PendingIntent.getBroadcast(
                context,
                reqCode,
                intent,
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
            )
        }
    }

    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        val views = buildRemoteViews(
            context = context,
            title = "AURA Ultra",
            artist = "Reproductor Hi-Fi OLED",
            isPlaying = AuraPlaybackController.isPlaying.value
        )
        appWidgetIds.forEach { id ->
            appWidgetManager.updateAppWidget(id, views)
        }
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        when (intent.action) {
            ACTION_PLAY_PAUSE -> {
                val cb = AuraPlaybackController.onWidgetPlayPauseRequested
                if (cb != null) cb.invoke() else AuraPlaybackController.service?.togglePlayPause()
            }
            ACTION_NEXT -> AuraPlaybackController.onWidgetNextRequested?.invoke()
            ACTION_PREV -> AuraPlaybackController.onWidgetPrevRequested?.invoke()
        }
    }
}
