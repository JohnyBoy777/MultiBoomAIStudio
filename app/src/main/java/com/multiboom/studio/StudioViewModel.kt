package com.multiboom.studio

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.multiboom.studio.ai.StoryEngine
import com.multiboom.studio.data.*
import com.multiboom.studio.media.VideoExporter
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*

class StudioViewModel(application: Application) : AndroidViewModel(application) {
    private val dao = (application as StudioApplication).database.dao()
    private val selectedSeriesId = MutableStateFlow<Long?>(null)
    private val selectedEpisodeId = MutableStateFlow<Long?>(null)

    val series = dao.series().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val characters = selectedSeriesId.flatMapLatest { id ->
        if (id == null) flowOf(emptyList()) else dao.characters(id)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val episodes = selectedSeriesId.flatMapLatest { id ->
        if (id == null) flowOf(emptyList()) else dao.episodes(id)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val scenes = selectedEpisodeId.flatMapLatest { id ->
        if (id == null) flowOf(emptyList()) else dao.scenes(id)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val renderJobs = dao.jobs().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val activeSeries = selectedSeriesId.asStateFlow()
    val activeEpisode = selectedEpisodeId.asStateFlow()
    val busy = MutableStateFlow(false)
    val renderPercent = MutableStateFlow(0)
    val message = MutableStateFlow("")
    val lastExport = MutableStateFlow<String?>(null)
    private var renderTask: Job? = null

    fun selectSeries(id: Long) { selectedSeriesId.value = id; selectedEpisodeId.value = null }
    fun selectEpisode(id: Long) { selectedEpisodeId.value = id }
    fun clearSeries() { selectedSeriesId.value = null; selectedEpisodeId.value = null }
    fun clearEpisode() { selectedEpisodeId.value = null }
    fun resetMessage() { message.value = "" }

    fun createSeries(title: String, synopsis: String, age: String, style: String, world: String) = viewModelScope.launch {
        if (title.isBlank()) return@launch
        val id = dao.insertSeries(SeriesEntity(title=title.trim(), synopsis=synopsis, targetAge=age, artStyle=style, world=world))
        selectSeries(id)
    }

    fun updateSeries(item: SeriesEntity) = viewModelScope.launch { dao.updateSeries(item) }
    fun removeSeries(id: Long) = viewModelScope.launch { dao.deleteSeries(id); clearSeries() }

    fun addCharacter(name: String, appearance: String, personality: String, voice: String, ref: String?) = viewModelScope.launch {
        val id = selectedSeriesId.value ?: return@launch
        if (name.isBlank()) return@launch
        dao.insertCharacter(CharacterEntity(seriesId=id, name=name.trim(), appearance=appearance,
            personality=personality, voiceDescription=voice, referenceUri=ref))
    }
    fun changeCharacter(item: CharacterEntity) = viewModelScope.launch { dao.updateCharacter(item) }
    fun removeCharacter(item: CharacterEntity) = viewModelScope.launch { dao.deleteCharacter(item.id) }

    fun addEpisode(title: String, premise: String, season: Int, number: Int) = viewModelScope.launch {
        val seriesId = selectedSeriesId.value ?: return@launch
        if (title.isBlank()) return@launch
        val id = dao.insertEpisode(EpisodeEntity(seriesId=seriesId, title=title.trim(), outline=premise,
            season=season.coerceAtLeast(1), number=number.coerceAtLeast(1)))
        selectEpisode(id)
    }
    fun removeEpisode(item: EpisodeEntity) = viewModelScope.launch { dao.deleteEpisode(item.id); clearEpisode() }

    fun createOfflineDraft(idea: String) = viewModelScope.launch {
        val seriesId=selectedSeriesId.value ?: return@launch
        val project=dao.seriesById(seriesId) ?: return@launch
        val draft=StoryEngine.make(project, characters.value, idea)
        val count=episodes.value.count { it.season == 1 } + 1
        val id=dao.insertEpisode(EpisodeEntity(seriesId=seriesId, title=draft.episodeTitle,
            outline=draft.outline, season=1, number=count))
        draft.scenes.forEach { dao.insertScene(it.copy(episodeId=id)) }
        selectEpisode(id)
        message.value = "Создан офлайн-черновик из ${draft.scenes.size} сцен. Это шаблон, не генерация облачного ИИ."
    }

    fun storyboardFromEpisode() = viewModelScope.launch {
        val seriesId=selectedSeriesId.value
        val episodeId=selectedEpisodeId.value
        if(seriesId==null||episodeId==null){
            message.value="Сначала открой серию, для которой нужна раскадровка."
            return@launch
        }
        try {
            val series=dao.seriesById(seriesId) ?: error("Мультсериал не найден")
            val episode=dao.episodeById(episodeId) ?: error("Серия не найдена")
            val existing=dao.scenesOnce(episodeId)
            if(existing.isNotEmpty()){
                message.value="В серии уже есть сцены. Добавьте новую серию, чтобы не потерять работу."
                return@launch
            }
            val heroes=dao.allCharactersOnce(seriesId)
            val draft=StoryEngine.forEpisode(series,heroes,episode.title,episode.outline,episodeId)
            draft.scenes.forEach { dao.insertScene(it) }
            message.value="Создана раскадровка из ${draft.scenes.size} сцен. Добавьте иллюстрации для MP4."
        } catch(e:Exception) {
            message.value="Ошибка создания раскадровки: ${e.message ?: "Неизвестная ошибка"}"
        }
    }

    fun addScene(title: String, action: String, dialogue: String, duration: Int) = viewModelScope.launch {
        val episode=selectedEpisodeId.value ?: return@launch
        dao.insertScene(SceneEntity(episodeId=episode, position=scenes.value.size, title=title.ifBlank { "Новая сцена" },
            action=action, dialogue=dialogue, durationSec=duration.coerceIn(1,30)))
    }
    fun updateScene(item: SceneEntity) = viewModelScope.launch { dao.updateScene(item) }
    fun removeScene(item: SceneEntity) = viewModelScope.launch { dao.deleteScene(item.id) }
    fun setSceneImage(item: SceneEntity, uri: Uri) = viewModelScope.launch { dao.updateScene(item.copy(imageUri=uri.toString())) }
    fun swapScenes(first: SceneEntity, second: SceneEntity) = viewModelScope.launch {
        // Temporary negative position prevents a possible unique-position constraint in future schema.
        dao.updateScene(first.copy(position=second.position))
        dao.updateScene(second.copy(position=first.position))
    }

    fun exportBackup(uri: Uri) = viewModelScope.launch {
        try {
            val n=withContext(Dispatchers.IO){ ProjectBackup(getApplication(), dao).export(uri) }
            message.value="Сохранена копия $n сериалов. Изображения хранятся отдельно."
        }catch(e:Exception){ message.value="Ошибка резервной копии: ${e.message}" }
    }
    fun importBackup(uri: Uri) = viewModelScope.launch {
        try {
            val n=withContext(Dispatchers.IO){ ProjectBackup(getApplication(), dao).importProjects(uri) }
            message.value="Импортировано сериалов: $n"
        }catch(e:Exception){ message.value="Не удалось восстановить: ${e.message}" }
    }
    fun exportEpisode(highDefinition: Boolean = false) {
        val id=selectedEpisodeId.value ?: return
        if (busy.value) return
        renderTask=viewModelScope.launch {
            busy.value=true; renderPercent.value=0; lastExport.value=null
            val jobId=dao.insertJob(RenderJobEntity(episodeId=id, status="RUNNING"))
            try {
                val sceneList=dao.scenesOnce(id)
                if (sceneList.isEmpty()) error("Добавьте хотя бы одну сцену")
                val episode=dao.episodeById(id) ?: error("Серия не найдена")
                val uri=withContext(Dispatchers.Default) {
                    VideoExporter.export(getApplication(), episode.title, sceneList, highDefinition) { value ->
                        renderPercent.value=value
                    }
                }
                dao.updateEpisode(episode.copy(exportedUri=uri.toString()))
                dao.updateJob(RenderJobEntity(id=jobId, episodeId=id, status="DONE", progress=100))
                lastExport.value=uri.toString()
                message.value="MP4 сохранён в Movies/MultiBoom. Пока экспортируется без звуковой дорожки."
            } catch (e: Exception) {
                dao.updateJob(RenderJobEntity(id=jobId, episodeId=id, status="FAILED", error=e.message))
                message.value="Не удалось экспортировать: ${e.message ?: "ошибка кодека"}"
            } finally { busy.value=false }
        }
    }
}
