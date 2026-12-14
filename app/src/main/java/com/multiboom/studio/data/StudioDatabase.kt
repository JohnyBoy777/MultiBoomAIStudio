package com.multiboom.studio.data

import androidx.room.*
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "series")
data class SeriesEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val synopsis: String = "",
    val targetAge: String = "6–9",
    val artStyle: String = "Яркая 2D-анимация",
    val world: String = "",
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "characters", foreignKeys = [ForeignKey(
    entity = SeriesEntity::class, parentColumns = ["id"], childColumns = ["seriesId"], onDelete = ForeignKey.CASCADE
)], indices = [Index("seriesId")])
data class CharacterEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val seriesId: Long,
    val name: String,
    val appearance: String,
    val personality: String = "",
    val voiceDescription: String = "",
    val referenceUri: String? = null
)

@Entity(tableName = "episodes", foreignKeys = [ForeignKey(
    entity = SeriesEntity::class, parentColumns = ["id"], childColumns = ["seriesId"], onDelete = ForeignKey.CASCADE
)], indices = [Index("seriesId")])
data class EpisodeEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val seriesId: Long,
    val season: Int = 1,
    val number: Int = 1,
    val title: String,
    val outline: String = "",
    val exportedUri: String? = null
)

@Entity(tableName = "scenes", foreignKeys = [ForeignKey(
    entity = EpisodeEntity::class, parentColumns = ["id"], childColumns = ["episodeId"], onDelete = ForeignKey.CASCADE
)], indices = [Index("episodeId")])
data class SceneEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val episodeId: Long,
    val position: Int,
    val title: String,
    val action: String = "",
    val dialogue: String = "",
    val camera: String = "Плавное приближение",
    val durationSec: Int = 4,
    val imageUri: String? = null
)

@Entity(tableName = "render_jobs", indices = [Index("episodeId")])
data class RenderJobEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val episodeId: Long,
    val status: String = "WAITING",
    val progress: Int = 0,
    val error: String? = null,
    val updatedAt: Long = System.currentTimeMillis()
)

@Dao
interface StudioDao {
    @Query("SELECT * FROM series ORDER BY createdAt DESC") fun series(): Flow<List<SeriesEntity>>
    @Query("SELECT * FROM characters WHERE seriesId=:seriesId ORDER BY id") fun characters(seriesId: Long): Flow<List<CharacterEntity>>
    @Query("SELECT * FROM episodes WHERE seriesId=:seriesId ORDER BY season, number") fun episodes(seriesId: Long): Flow<List<EpisodeEntity>>
    @Query("SELECT * FROM scenes WHERE episodeId=:episodeId ORDER BY position, id") fun scenes(episodeId: Long): Flow<List<SceneEntity>>
    @Query("SELECT * FROM render_jobs ORDER BY updatedAt DESC") fun jobs(): Flow<List<RenderJobEntity>>
    @Query("SELECT * FROM series") suspend fun allSeriesOnce(): List<SeriesEntity>
    @Query("SELECT * FROM characters WHERE seriesId=:id") suspend fun allCharactersOnce(id: Long): List<CharacterEntity>
    @Query("SELECT * FROM episodes WHERE seriesId=:id") suspend fun allEpisodesOnce(id: Long): List<EpisodeEntity>
    @Query("SELECT * FROM series WHERE id=:id LIMIT 1") suspend fun seriesById(id: Long): SeriesEntity?
    @Query("SELECT * FROM episodes WHERE id=:id LIMIT 1") suspend fun episodeById(id: Long): EpisodeEntity?
    @Query("SELECT * FROM scenes WHERE episodeId=:episodeId ORDER BY position, id") suspend fun scenesOnce(episodeId: Long): List<SceneEntity>
    @Insert suspend fun insertSeries(item: SeriesEntity): Long
    @Insert suspend fun insertCharacter(item: CharacterEntity): Long
    @Insert suspend fun insertEpisode(item: EpisodeEntity): Long
    @Insert suspend fun insertScene(item: SceneEntity): Long
    @Insert suspend fun insertJob(item: RenderJobEntity): Long
    @Update suspend fun updateSeries(item: SeriesEntity)
    @Update suspend fun updateCharacter(item: CharacterEntity)
    @Update suspend fun updateEpisode(item: EpisodeEntity)
    @Update suspend fun updateScene(item: SceneEntity)
    @Update suspend fun updateJob(item: RenderJobEntity)
    @Query("DELETE FROM series WHERE id=:id") suspend fun deleteSeries(id: Long)
    @Query("DELETE FROM characters WHERE id=:id") suspend fun deleteCharacter(id: Long)
    @Query("DELETE FROM episodes WHERE id=:id") suspend fun deleteEpisode(id: Long)
    @Query("DELETE FROM scenes WHERE id=:id") suspend fun deleteScene(id: Long)
}

@Database(entities = [SeriesEntity::class, CharacterEntity::class, EpisodeEntity::class,
    SceneEntity::class, RenderJobEntity::class], version = 1, exportSchema = true)
abstract class StudioDatabase : RoomDatabase() { abstract fun dao(): StudioDao }
