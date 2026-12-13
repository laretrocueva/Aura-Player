package com.aura.musicplayer.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.aura.musicplayer.model.AudioBookmark
import com.aura.musicplayer.model.OutputDeviceType
import com.aura.musicplayer.model.Playlist
import com.aura.musicplayer.model.RadioStation
import com.aura.musicplayer.model.ReverbSpace
import com.aura.musicplayer.model.SavedDeviceEqProfile
import com.aura.musicplayer.model.TrackMetadataOverride
import com.aura.musicplayer.model.VisualizerStyle
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject

private val Context.auraDataStore: DataStore<Preferences> by preferencesDataStore(name = "aura_player_prefs")

data class PersistedSettings(
    val favorites: Set<String> = emptySet(),
    val playlists: List<Playlist> = emptyList(),
    val playCounts: Map<String, Int> = emptyMap(),
    val recentIds: List<String> = emptyList(),
    val importedUris: Set<String> = emptySet(),
    val blacklistedFolders: Set<String> = emptySet(),
    val metadataOverrides: Map<String, TrackMetadataOverride> = emptyMap(),
    val bookmarks: List<AudioBookmark> = emptyList(),
    val customRadioStations: List<RadioStation> = emptyList(),
    val deviceEqProfiles: Map<OutputDeviceType, SavedDeviceEqProfile> = emptyMap(),
    val totalListenSeconds: Long = 0L,
    val hourlyListenSeconds: Map<Int, Long> = emptyMap(),
    val showDemoTracks: Boolean = true,
    val eqEnabled: Boolean = true,
    val activePreset: String = "Studio Hi-Fi",
    val customBandsMb: List<Int> = emptyList(),
    val bassBoost: Float = 0.25f,
    val virtualizer: Float = 0.20f,
    val loudnessMb: Int = 0,
    val reverbSpace: ReverbSpace = ReverbSpace.OFF,
    val stereoBalance: Float = 0f,
    val monoDownmix: Boolean = false,
    val smartNormalization: Boolean = false,
    val skipSilence: Boolean = false,
    val autoEqPerDevice: Boolean = true,
    val speed: Float = 1.0f,
    val pitch: Float = 1.0f,
    val crossfadeSeconds: Int = 4,
    val visualizerStyle: VisualizerStyle = VisualizerStyle.AURORA_HALO,
    val shakeToSkipEnabled: Boolean = false,
    val shakeSensitivity: Float = 0.5f
)

class PreferencesRepository(private val context: Context) {

    private object Keys {
        val FAVORITES = stringSetPreferencesKey("favorites")
        val PLAYLISTS_JSON = stringPreferencesKey("playlists_json")
        val PLAY_COUNTS_JSON = stringPreferencesKey("play_counts_json")
        val RECENT_IDS_JSON = stringPreferencesKey("recent_ids_json")
        val IMPORTED_URIS = stringSetPreferencesKey("imported_uris")
        val BLACKLIST_FOLDERS = stringSetPreferencesKey("blacklist_folders")
        val METADATA_OVERRIDES_JSON = stringPreferencesKey("metadata_overrides_json")
        val BOOKMARKS_JSON = stringPreferencesKey("bookmarks_json")
        val CUSTOM_RADIO_JSON = stringPreferencesKey("custom_radio_json")
        val DEVICE_EQ_PROFILES_JSON = stringPreferencesKey("device_eq_profiles_json")
        val TOTAL_LISTEN_SEC = longPreferencesKey("total_listen_sec")
        val HOURLY_LISTEN_JSON = stringPreferencesKey("hourly_listen_json")
        val SHOW_DEMO = booleanPreferencesKey("show_demo_tracks")
        val EQ_ENABLED = booleanPreferencesKey("eq_enabled")
        val EQ_PRESET = stringPreferencesKey("eq_preset")
        val EQ_BANDS_CSV = stringPreferencesKey("eq_bands_csv")
        val BASS_BOOST = floatPreferencesKey("bass_boost")
        val VIRTUALIZER = floatPreferencesKey("virtualizer")
        val LOUDNESS_MB = intPreferencesKey("loudness_mb")
        val REVERB_SPACE = stringPreferencesKey("reverb_space")
        val STEREO_BALANCE = floatPreferencesKey("stereo_balance")
        val MONO_DOWNMIX = booleanPreferencesKey("mono_downmix")
        val SMART_NORM = booleanPreferencesKey("smart_norm")
        val SKIP_SILENCE = booleanPreferencesKey("skip_silence")
        val AUTO_EQ_DEVICE = booleanPreferencesKey("auto_eq_device")
        val SPEED = floatPreferencesKey("speed")
        val PITCH = floatPreferencesKey("pitch")
        val CROSSFADE_SEC = intPreferencesKey("crossfade_sec")
        val VISUALIZER_STYLE = stringPreferencesKey("visualizer_style")
        val SHAKE_ENABLED = booleanPreferencesKey("shake_enabled")
        val SHAKE_SENSITIVITY = floatPreferencesKey("shake_sensitivity")
    }

    val settingsFlow: Flow<PersistedSettings> = context.auraDataStore.data.map { prefs ->
        PersistedSettings(
            favorites = prefs[Keys.FAVORITES] ?: emptySet(),
            playlists = parsePlaylists(prefs[Keys.PLAYLISTS_JSON]),
            playCounts = parsePlayCounts(prefs[Keys.PLAY_COUNTS_JSON]),
            recentIds = parseStringList(prefs[Keys.RECENT_IDS_JSON]),
            importedUris = prefs[Keys.IMPORTED_URIS] ?: emptySet(),
            blacklistedFolders = prefs[Keys.BLACKLIST_FOLDERS] ?: emptySet(),
            metadataOverrides = parseMetadataOverrides(prefs[Keys.METADATA_OVERRIDES_JSON]),
            bookmarks = parseBookmarks(prefs[Keys.BOOKMARKS_JSON]),
            customRadioStations = parseRadioStations(prefs[Keys.CUSTOM_RADIO_JSON]),
            deviceEqProfiles = parseDeviceEqProfiles(prefs[Keys.DEVICE_EQ_PROFILES_JSON]),
            totalListenSeconds = prefs[Keys.TOTAL_LISTEN_SEC] ?: 0L,
            hourlyListenSeconds = parseHourlyMap(prefs[Keys.HOURLY_LISTEN_JSON]),
            showDemoTracks = prefs[Keys.SHOW_DEMO] ?: true,
            eqEnabled = prefs[Keys.EQ_ENABLED] ?: true,
            activePreset = prefs[Keys.EQ_PRESET] ?: "Studio Hi-Fi",
            customBandsMb = prefs[Keys.EQ_BANDS_CSV]
                ?.split(",")
                ?.mapNotNull { it.trim().toIntOrNull() }
                ?: emptyList(),
            bassBoost = prefs[Keys.BASS_BOOST] ?: 0.25f,
            virtualizer = prefs[Keys.VIRTUALIZER] ?: 0.20f,
            loudnessMb = prefs[Keys.LOUDNESS_MB] ?: 0,
            reverbSpace = prefs[Keys.REVERB_SPACE]?.let {
                runCatching { ReverbSpace.valueOf(it) }.getOrNull()
            } ?: ReverbSpace.OFF,
            stereoBalance = prefs[Keys.STEREO_BALANCE] ?: 0f,
            monoDownmix = prefs[Keys.MONO_DOWNMIX] ?: false,
            smartNormalization = prefs[Keys.SMART_NORM] ?: false,
            skipSilence = prefs[Keys.SKIP_SILENCE] ?: false,
            autoEqPerDevice = prefs[Keys.AUTO_EQ_DEVICE] ?: true,
            speed = prefs[Keys.SPEED] ?: 1.0f,
            pitch = prefs[Keys.PITCH] ?: 1.0f,
            crossfadeSeconds = prefs[Keys.CROSSFADE_SEC] ?: 4,
            visualizerStyle = prefs[Keys.VISUALIZER_STYLE]?.let {
                runCatching { VisualizerStyle.valueOf(it) }.getOrNull()
            } ?: VisualizerStyle.AURORA_HALO,
            shakeToSkipEnabled = prefs[Keys.SHAKE_ENABLED] ?: false,
            shakeSensitivity = prefs[Keys.SHAKE_SENSITIVITY] ?: 0.5f
        )
    }

    suspend fun toggleFavorite(trackId: String) {
        context.auraDataStore.edit { prefs ->
            val current = prefs[Keys.FAVORITES]?.toMutableSet() ?: mutableSetOf()
            if (!current.add(trackId)) current.remove(trackId)
            prefs[Keys.FAVORITES] = current
        }
    }

    suspend fun savePlaylists(playlists: List<Playlist>) {
        context.auraDataStore.edit { prefs ->
            prefs[Keys.PLAYLISTS_JSON] = encodePlaylists(playlists)
        }
    }

    suspend fun recordPlay(trackId: String) {
        context.auraDataStore.edit { prefs ->
            val counts = parsePlayCounts(prefs[Keys.PLAY_COUNTS_JSON]).toMutableMap()
            counts[trackId] = (counts[trackId] ?: 0) + 1
            prefs[Keys.PLAY_COUNTS_JSON] = encodePlayCounts(counts)

            val recent = parseStringList(prefs[Keys.RECENT_IDS_JSON]).toMutableList()
            recent.remove(trackId)
            recent.add(0, trackId)
            prefs[Keys.RECENT_IDS_JSON] = encodeStringList(recent.take(35))
        }
    }

    suspend fun addListenSeconds(deltaSec: Long, hourOfDay: Int) {
        if (deltaSec <= 0L) return
        context.auraDataStore.edit { prefs ->
            prefs[Keys.TOTAL_LISTEN_SEC] = (prefs[Keys.TOTAL_LISTEN_SEC] ?: 0L) + deltaSec
            val map = parseHourlyMap(prefs[Keys.HOURLY_LISTEN_JSON]).toMutableMap()
            map[hourOfDay] = (map[hourOfDay] ?: 0L) + deltaSec
            prefs[Keys.HOURLY_LISTEN_JSON] = encodeHourlyMap(map)
        }
    }

    suspend fun addImportedUris(uris: Collection<String>) {
        context.auraDataStore.edit { prefs ->
            val current = prefs[Keys.IMPORTED_URIS]?.toMutableSet() ?: mutableSetOf()
            current.addAll(uris)
            prefs[Keys.IMPORTED_URIS] = current
        }
    }

    suspend fun toggleFolderBlacklist(folderName: String) {
        context.auraDataStore.edit { prefs ->
            val current = prefs[Keys.BLACKLIST_FOLDERS]?.toMutableSet() ?: mutableSetOf()
            if (!current.add(folderName)) current.remove(folderName)
            prefs[Keys.BLACKLIST_FOLDERS] = current
        }
    }

    suspend fun saveMetadataOverride(trackId: String, override: TrackMetadataOverride) {
        context.auraDataStore.edit { prefs ->
            val current = parseMetadataOverrides(prefs[Keys.METADATA_OVERRIDES_JSON]).toMutableMap()
            current[trackId] = override
            prefs[Keys.METADATA_OVERRIDES_JSON] = encodeMetadataOverrides(current)
        }
    }

    suspend fun saveBookmarks(bookmarks: List<AudioBookmark>) {
        context.auraDataStore.edit { prefs ->
            prefs[Keys.BOOKMARKS_JSON] = encodeBookmarks(bookmarks)
        }
    }

    suspend fun saveCustomRadioStations(stations: List<RadioStation>) {
        context.auraDataStore.edit { prefs ->
            prefs[Keys.CUSTOM_RADIO_JSON] = encodeRadioStations(stations)
        }
    }

    suspend fun saveDeviceEqProfile(device: OutputDeviceType, profile: SavedDeviceEqProfile) {
        context.auraDataStore.edit { prefs ->
            val map = parseDeviceEqProfiles(prefs[Keys.DEVICE_EQ_PROFILES_JSON]).toMutableMap()
            map[device] = profile
            prefs[Keys.DEVICE_EQ_PROFILES_JSON] = encodeDeviceEqProfiles(map)
        }
    }

    suspend fun setShowDemoTracks(show: Boolean) {
        context.auraDataStore.edit { it[Keys.SHOW_DEMO] = show }
    }

    suspend fun setVisualizerStyle(style: VisualizerStyle) {
        context.auraDataStore.edit { it[Keys.VISUALIZER_STYLE] = style.name }
    }

    suspend fun setShakeSettings(enabled: Boolean, sensitivity: Float) {
        context.auraDataStore.edit { prefs ->
            prefs[Keys.SHAKE_ENABLED] = enabled
            prefs[Keys.SHAKE_SENSITIVITY] = sensitivity
        }
    }

    suspend fun saveAudioPro(
        eqEnabled: Boolean,
        preset: String,
        bandsMb: List<Int>,
        bassBoost: Float,
        virtualizer: Float,
        loudnessMb: Int,
        reverbSpace: ReverbSpace,
        stereoBalance: Float,
        monoDownmix: Boolean,
        smartNormalization: Boolean,
        skipSilence: Boolean,
        autoEqPerDevice: Boolean,
        speed: Float,
        pitch: Float,
        crossfadeSeconds: Int
    ) {
        context.auraDataStore.edit { prefs ->
            prefs[Keys.EQ_ENABLED] = eqEnabled
            prefs[Keys.EQ_PRESET] = preset
            prefs[Keys.EQ_BANDS_CSV] = bandsMb.joinToString(",")
            prefs[Keys.BASS_BOOST] = bassBoost
            prefs[Keys.VIRTUALIZER] = virtualizer
            prefs[Keys.LOUDNESS_MB] = loudnessMb
            prefs[Keys.REVERB_SPACE] = reverbSpace.name
            prefs[Keys.STEREO_BALANCE] = stereoBalance
            prefs[Keys.MONO_DOWNMIX] = monoDownmix
            prefs[Keys.SMART_NORM] = smartNormalization
            prefs[Keys.SKIP_SILENCE] = skipSilence
            prefs[Keys.AUTO_EQ_DEVICE] = autoEqPerDevice
            prefs[Keys.SPEED] = speed
            prefs[Keys.PITCH] = pitch
            prefs[Keys.CROSSFADE_SEC] = crossfadeSeconds
        }
    }

    /**
     * Full portable JSON Backup of playlists, favorites, stats, bookmarks, custom radio, metadata & EQ.
     */
    suspend fun exportBackupJson(): String {
        val s = settingsFlow.first()
        val root = JSONObject().apply {
            put("app", "AURA_ULTRA")
            put("version", 2)
            put("favorites", JSONArray(s.favorites.toList()))
            put("playlists", JSONArray(encodePlaylists(s.playlists)))
            put("playCounts", JSONObject(encodePlayCounts(s.playCounts)))
            put("blacklistedFolders", JSONArray(s.blacklistedFolders.toList()))
            put("metadataOverrides", JSONObject(encodeMetadataOverrides(s.metadataOverrides)))
            put("bookmarks", JSONArray(encodeBookmarks(s.bookmarks)))
            put("customRadio", JSONArray(encodeRadioStations(s.customRadioStations)))
            put("totalListenSeconds", s.totalListenSeconds)
            put("eqPreset", s.activePreset)
            put("eqBands", JSONArray(s.customBandsMb))
            put("bassBoost", s.bassBoost.toDouble())
            put("virtualizer", s.virtualizer.toDouble())
            put("reverb", s.reverbSpace.name)
            put("crossfadeSeconds", s.crossfadeSeconds)
        }
        return root.toString(2)
    }

    suspend fun importBackupJson(rawJson: String): Boolean {
        return try {
            val root = JSONObject(rawJson)
            if (root.optString("app") != "AURA_ULTRA") return false
            context.auraDataStore.edit { prefs ->
                root.optJSONArray("favorites")?.let { arr ->
                    prefs[Keys.FAVORITES] = (0 until arr.length()).map { arr.getString(it) }.toSet()
                }
                root.optJSONArray("playlists")?.let { prefs[Keys.PLAYLISTS_JSON] = it.toString() }
                root.optJSONObject("playCounts")?.let { prefs[Keys.PLAY_COUNTS_JSON] = it.toString() }
                root.optJSONArray("blacklistedFolders")?.let { arr ->
                    prefs[Keys.BLACKLIST_FOLDERS] = (0 until arr.length()).map { arr.getString(it) }.toSet()
                }
                root.optJSONObject("metadataOverrides")?.let { prefs[Keys.METADATA_OVERRIDES_JSON] = it.toString() }
                root.optJSONArray("bookmarks")?.let { prefs[Keys.BOOKMARKS_JSON] = it.toString() }
                root.optJSONArray("customRadio")?.let { prefs[Keys.CUSTOM_RADIO_JSON] = it.toString() }
                if (root.has("totalListenSeconds")) {
                    prefs[Keys.TOTAL_LISTEN_SEC] = root.optLong("totalListenSeconds", 0L)
                }
                root.optString("eqPreset").takeIf { it.isNotBlank() }?.let { prefs[Keys.EQ_PRESET] = it }
                root.optJSONArray("eqBands")?.let { arr ->
                    prefs[Keys.EQ_BANDS_CSV] = (0 until arr.length()).map { arr.getInt(it) }.joinToString(",")
                }
                if (root.has("bassBoost")) prefs[Keys.BASS_BOOST] = root.optDouble("bassBoost", 0.25).toFloat()
                if (root.has("virtualizer")) prefs[Keys.VIRTUALIZER] = root.optDouble("virtualizer", 0.20).toFloat()
                root.optString("reverb").takeIf { it.isNotBlank() }?.let { prefs[Keys.REVERB_SPACE] = it }
                if (root.has("crossfadeSeconds")) prefs[Keys.CROSSFADE_SEC] = root.optInt("crossfadeSeconds", 4)
            }
            true
        } catch (_: Throwable) {
            false
        }
    }

    // --- JSON Codec Helpers ---
    private fun parsePlaylists(json: String?): List<Playlist> {
        if (json.isNullOrBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(json)
            List(arr.length()) { i ->
                val obj = arr.getJSONObject(i)
                val tracksArr = obj.optJSONArray("tracks") ?: JSONArray()
                Playlist(
                    id = obj.getString("id"),
                    name = obj.getString("name"),
                    trackIds = List(tracksArr.length()) { idx -> tracksArr.getString(idx) },
                    createdAt = obj.optLong("createdAt", System.currentTimeMillis())
                )
            }
        }.getOrDefault(emptyList())
    }

    private fun encodePlaylists(playlists: List<Playlist>): String {
        val arr = JSONArray()
        playlists.forEach { pl ->
            arr.put(JSONObject().apply {
                put("id", pl.id)
                put("name", pl.name)
                put("createdAt", pl.createdAt)
                put("tracks", JSONArray(pl.trackIds))
            })
        }
        return arr.toString()
    }

    private fun parsePlayCounts(json: String?): Map<String, Int> {
        if (json.isNullOrBlank()) return emptyMap()
        return runCatching {
            val obj = JSONObject(json)
            buildMap {
                val keys = obj.keys()
                while (keys.hasNext()) {
                    val k = keys.next()
                    put(k, obj.optInt(k, 0))
                }
            }
        }.getOrDefault(emptyMap())
    }

    private fun encodePlayCounts(map: Map<String, Int>): String {
        val obj = JSONObject()
        map.forEach { (k, v) -> obj.put(k, v) }
        return obj.toString()
    }

    private fun parseHourlyMap(json: String?): Map<Int, Long> {
        if (json.isNullOrBlank()) return emptyMap()
        return runCatching {
            val obj = JSONObject(json)
            buildMap {
                val keys = obj.keys()
                while (keys.hasNext()) {
                    val k = keys.next()
                    k.toIntOrNull()?.let { put(it, obj.optLong(k, 0L)) }
                }
            }
        }.getOrDefault(emptyMap())
    }

    private fun encodeHourlyMap(map: Map<Int, Long>): String {
        val obj = JSONObject()
        map.forEach { (k, v) -> obj.put(k.toString(), v) }
        return obj.toString()
    }

    private fun parseMetadataOverrides(json: String?): Map<String, TrackMetadataOverride> {
        if (json.isNullOrBlank()) return emptyMap()
        return runCatching {
            val obj = JSONObject(json)
            buildMap {
                val keys = obj.keys()
                while (keys.hasNext()) {
                    val id = keys.next()
                    val item = obj.getJSONObject(id)
                    put(
                        id,
                        TrackMetadataOverride(
                            title = item.optString("title").takeIf { it.isNotBlank() },
                            artist = item.optString("artist").takeIf { it.isNotBlank() },
                            album = item.optString("album").takeIf { it.isNotBlank() },
                            genre = item.optString("genre").takeIf { it.isNotBlank() },
                            customCoverUri = item.optString("cover").takeIf { it.isNotBlank() },
                            customLyrics = item.optString("lyrics").takeIf { it.isNotBlank() }
                        )
                    )
                }
            }
        }.getOrDefault(emptyMap())
    }

    private fun encodeMetadataOverrides(map: Map<String, TrackMetadataOverride>): String {
        val obj = JSONObject()
        map.forEach { (id, ov) ->
            obj.put(id, JSONObject().apply {
                ov.title?.let { put("title", it) }
                ov.artist?.let { put("artist", it) }
                ov.album?.let { put("album", it) }
                ov.genre?.let { put("genre", it) }
                ov.customCoverUri?.let { put("cover", it) }
                ov.customLyrics?.let { put("lyrics", it) }
            })
        }
        return obj.toString()
    }

    private fun parseBookmarks(json: String?): List<AudioBookmark> {
        if (json.isNullOrBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(json)
            List(arr.length()) { i ->
                val o = arr.getJSONObject(i)
                AudioBookmark(
                    id = o.getString("id"),
                    trackId = o.getString("trackId"),
                    trackTitle = o.optString("trackTitle", "Pista"),
                    trackArtist = o.optString("trackArtist", ""),
                    positionMs = o.optLong("positionMs", 0L),
                    label = o.optString("label", "Marcador"),
                    createdAt = o.optLong("createdAt", System.currentTimeMillis())
                )
            }
        }.getOrDefault(emptyList())
    }

    private fun encodeBookmarks(list: List<AudioBookmark>): String {
        val arr = JSONArray()
        list.forEach { b ->
            arr.put(JSONObject().apply {
                put("id", b.id)
                put("trackId", b.trackId)
                put("trackTitle", b.trackTitle)
                put("trackArtist", b.trackArtist)
                put("positionMs", b.positionMs)
                put("label", b.label)
                put("createdAt", b.createdAt)
            })
        }
        return arr.toString()
    }

    private fun parseRadioStations(json: String?): List<RadioStation> {
        if (json.isNullOrBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(json)
            List(arr.length()) { i ->
                val o = arr.getJSONObject(i)
                RadioStation(
                    id = o.getString("id"),
                    name = o.getString("name"),
                    subtitle = o.optString("subtitle", "Stream Personalizado"),
                    streamUrl = o.getString("url"),
                    genre = o.optString("genre", "Radio"),
                    paletteSeed = o.optInt("seed", i),
                    isCustom = true
                )
            }
        }.getOrDefault(emptyList())
    }

    private fun encodeRadioStations(list: List<RadioStation>): String {
        val arr = JSONArray()
        list.forEach { st ->
            arr.put(JSONObject().apply {
                put("id", st.id)
                put("name", st.name)
                put("subtitle", st.subtitle)
                put("url", st.streamUrl)
                put("genre", st.genre)
                put("seed", st.paletteSeed)
            })
        }
        return arr.toString()
    }

    private fun parseDeviceEqProfiles(json: String?): Map<OutputDeviceType, SavedDeviceEqProfile> {
        if (json.isNullOrBlank()) return emptyMap()
        return runCatching {
            val obj = JSONObject(json)
            buildMap {
                OutputDeviceType.entries.forEach { dev ->
                    val o = obj.optJSONObject(dev.name) ?: return@forEach
                    val bandsArr = o.optJSONArray("bands") ?: JSONArray()
                    put(
                        dev,
                        SavedDeviceEqProfile(
                            presetName = o.optString("preset", "Studio Hi-Fi"),
                            bandLevelsMb = List(bandsArr.length()) { bandsArr.getInt(it) },
                            bassBoost = o.optDouble("bass", 0.25).toFloat(),
                            virtualizer = o.optDouble("virt", 0.20).toFloat(),
                            reverb = runCatching { ReverbSpace.valueOf(o.optString("reverb", "OFF")) }
                                .getOrDefault(ReverbSpace.OFF)
                        )
                    )
                }
            }
        }.getOrDefault(emptyMap())
    }

    private fun encodeDeviceEqProfiles(map: Map<OutputDeviceType, SavedDeviceEqProfile>): String {
        val obj = JSONObject()
        map.forEach { (dev, p) ->
            obj.put(dev.name, JSONObject().apply {
                put("preset", p.presetName)
                put("bands", JSONArray(p.bandLevelsMb))
                put("bass", p.bassBoost.toDouble())
                put("virt", p.virtualizer.toDouble())
                put("reverb", p.reverb.name)
            })
        }
        return obj.toString()
    }

    private fun parseStringList(json: String?): List<String> {
        if (json.isNullOrBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(json)
            List(arr.length()) { arr.getString(it) }
        }.getOrDefault(emptyList())
    }

    private fun encodeStringList(list: List<String>): String {
        return JSONArray(list).toString()
    }
}
