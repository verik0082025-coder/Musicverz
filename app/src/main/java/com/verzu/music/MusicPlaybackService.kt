package com.verzu.music

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.media.app.NotificationCompat.MediaStyle
import android.support.v4.media.MediaMetadataCompat
import android.support.v4.media.session.MediaSessionCompat
import android.support.v4.media.session.PlaybackStateCompat

class MusicPlaybackService : Service() {
    private lateinit var session: MediaSessionCompat
    private var title = "VERZU MUSIC"
    private var artist = "Музыка не выбрана"
    private var playing = false
    private var duration = 0L
    private var position = 0L

    override fun onCreate() {
        super.onCreate()
        createChannel()
        session = MediaSessionCompat(this, "VERZU_MUSIC").apply {
            setCallback(object : MediaSessionCompat.Callback() {
                override fun onPlay() = sendControl(ACTION_PLAY)
                override fun onPause() = sendControl(ACTION_PAUSE)
                override fun onSkipToNext() = sendControl(ACTION_NEXT)
                override fun onSkipToPrevious() = sendControl(ACTION_PREVIOUS)
                override fun onSeekTo(pos: Long) {
                    val intent = Intent(ACTION_CONTROL).setPackage(packageName).putExtra(EXTRA_ACTION, ACTION_SEEK).putExtra(EXTRA_POSITION, pos)
                    sendBroadcast(intent)
                }
            })
            isActive = true
        }
        startForeground(NOTIFICATION_ID, buildNotification())
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_UPDATE -> {
                title = intent.getStringExtra(EXTRA_TITLE) ?: title
                artist = intent.getStringExtra(EXTRA_ARTIST) ?: artist
                duration = intent.getLongExtra(EXTRA_DURATION, duration)
                position = intent.getLongExtra(EXTRA_POSITION, position)
                playing = intent.getBooleanExtra(EXTRA_PLAYING, playing)
                updateSession()
                updateNotification()
            }
            ACTION_PLAY -> sendControl(ACTION_PLAY)
            ACTION_PAUSE -> sendControl(ACTION_PAUSE)
            ACTION_NEXT -> sendControl(ACTION_NEXT)
            ACTION_PREVIOUS -> sendControl(ACTION_PREVIOUS)
            ACTION_STOP -> { stopForeground(STOP_FOREGROUND_REMOVE); stopSelf() }
        }
        return START_STICKY
    }

    private fun sendControl(action: String) {
        sendBroadcast(Intent(ACTION_CONTROL).setPackage(packageName).putExtra(EXTRA_ACTION, action))
    }

    private fun updateSession() {
        session.setMetadata(MediaMetadataCompat.Builder()
            .putString(MediaMetadataCompat.METADATA_KEY_TITLE, title)
            .putString(MediaMetadataCompat.METADATA_KEY_ARTIST, artist)
            .putLong(MediaMetadataCompat.METADATA_KEY_DURATION, duration)
            .build())
        val state = if (playing) PlaybackStateCompat.STATE_PLAYING else PlaybackStateCompat.STATE_PAUSED
        session.setPlaybackState(PlaybackStateCompat.Builder()
            .setActions(PlaybackStateCompat.ACTION_PLAY or PlaybackStateCompat.ACTION_PAUSE or PlaybackStateCompat.ACTION_PLAY_PAUSE or PlaybackStateCompat.ACTION_SKIP_TO_NEXT or PlaybackStateCompat.ACTION_SKIP_TO_PREVIOUS or PlaybackStateCompat.ACTION_SEEK_TO)
            .setState(state, position, if (playing) 1f else 0f)
            .build())
    }

    private fun buildNotification(): Notification {
        val open = PendingIntent.getActivity(this, 1, Intent(this, MainActivity::class.java), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        fun action(icon: Int, label: String, code: String, request: Int) =
            NotificationCompat.Action(icon, label, PendingIntent.getService(this, request, Intent(this, MusicPlaybackService::class.java).setAction(code), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE))
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_media_play)
            .setContentTitle(title).setContentText(artist)
            .setContentIntent(open).setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setOnlyAlertOnce(true).setOngoing(playing)
            .addAction(action(android.R.drawable.ic_media_previous, "Предыдущий", ACTION_PREVIOUS, 2))
            .addAction(action(if (playing) android.R.drawable.ic_media_pause else android.R.drawable.ic_media_play, if (playing) "Пауза" else "Играть", if (playing) ACTION_PAUSE else ACTION_PLAY, 3))
            .addAction(action(android.R.drawable.ic_media_next, "Следующий", ACTION_NEXT, 4))
            .setStyle(MediaStyle().setMediaSession(session.sessionToken).setShowActionsInCompactView(0, 1, 2))
            .build()
    }

    private fun updateNotification() {
        updateSession()
        (getSystemService(NOTIFICATION_SERVICE) as NotificationManager).notify(NOTIFICATION_ID, buildNotification())
    }

    private fun createChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(CHANNEL_ID, "VERZU MUSIC — воспроизведение", NotificationManager.IMPORTANCE_LOW)
            (getSystemService(NOTIFICATION_SERVICE) as NotificationManager).createNotificationChannel(channel)
        }
    }

    override fun onDestroy() {
        session.isActive = false
        session.release()
        super.onDestroy()
    }
    override fun onBind(intent: Intent?): IBinder? = null

    companion object {
        const val ACTION_UPDATE = "com.verzu.music.UPDATE"
        const val ACTION_CONTROL = "com.verzu.music.CONTROL"
        const val ACTION_PLAY = "com.verzu.music.PLAY"
        const val ACTION_PAUSE = "com.verzu.music.PAUSE"
        const val ACTION_NEXT = "com.verzu.music.NEXT"
        const val ACTION_PREVIOUS = "com.verzu.music.PREVIOUS"
        const val ACTION_SEEK = "com.verzu.music.SEEK"
        const val ACTION_STOP = "com.verzu.music.STOP"
        const val EXTRA_ACTION = "control"
        const val EXTRA_TITLE = "title"
        const val EXTRA_ARTIST = "artist"
        const val EXTRA_DURATION = "duration"
        const val EXTRA_POSITION = "position"
        const val EXTRA_PLAYING = "playing"
        private const val CHANNEL_ID = "verzu_music_playback"
        private const val NOTIFICATION_ID = 7001
    }
}