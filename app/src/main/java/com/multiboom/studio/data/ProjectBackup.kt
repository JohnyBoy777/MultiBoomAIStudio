package com.multiboom.studio.data

import android.content.Context
import android.net.Uri
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream

/** Own metadata only. Image URIs reference media on the original phone; media bytes are not bundled. */
class ProjectBackup(private val context: Context, private val dao: StudioDao) {
    suspend fun export(uri: Uri): Int {
        val root = JSONObject().put("format", "multi-boom-projects-v1")
        val projects = JSONArray()
        for (series in dao.allSeriesOnce()) {
            val p = JSONObject().put("title", series.title).put("synopsis", series.synopsis)
                .put("targetAge", series.targetAge).put("artStyle", series.artStyle).put("world", series.world)
            val cast = JSONArray()
            for (hero in dao.allCharactersOnce(series.id)) cast.put(JSONObject()
                .put("name", hero.name).put("appearance", hero.appearance)
                .put("personality", hero.personality).put("voiceDescription", hero.voiceDescription)
                .put("referenceUri", hero.referenceUri ?: ""))
            p.put("characters", cast)
            val episodes = JSONArray()
            for (ep in dao.allEpisodesOnce(series.id)) {
                val e = JSONObject().put("title", ep.title).put("outline", ep.outline)
                    .put("season", ep.season).put("number", ep.number)
                val scenes = JSONArray()
                for (scene in dao.scenesOnce(ep.id)) scenes.put(JSONObject()
                    .put("position", scene.position).put("title", scene.title)
                    .put("action", scene.action).put("dialogue", scene.dialogue)
                    .put("camera", scene.camera).put("durationSec", scene.durationSec)
                    .put("imageUri", scene.imageUri ?: ""))
                episodes.put(e.put("scenes", scenes))
            }
            projects.put(p.put("episodes", episodes))
        }
        root.put("projects", projects)
        context.contentResolver.openOutputStream(uri)?.use { out ->
            out.write(root.toString(2).toByteArray(Charsets.UTF_8))
        } ?: error("Не удалось открыть файл для записи")
        return projects.length()
    }

    suspend fun importProjects(uri: Uri): Int {
        val bytes = ByteArrayOutputStream()
        context.contentResolver.openInputStream(uri)?.use { input ->
            val chunk=ByteArray(8192);var n:Int;var total=0
            while (true) {
                n=input.read(chunk);if(n<0)break
                total+=n;require(total<=5_000_000) { "Файл резервной копии слишком большой" }
                bytes.write(chunk,0,n)
            }
        } ?: error("Не удалось прочитать файл")
        val obj=JSONObject(bytes.toString("UTF-8"))
        require(obj.optString("format")=="multi-boom-projects-v1") { "Неподдерживаемый формат" }
        val projects=obj.getJSONArray("projects")
        require(projects.length()<=100) { "Слишком много сериалов в копии" }
        for (i in 0 until projects.length()) {
            val p=projects.getJSONObject(i)
            val seriesId=dao.insertSeries(SeriesEntity(
                title=p.getString("title"),synopsis=p.optString("synopsis"),
                targetAge=p.optString("targetAge","6–9"),artStyle=p.optString("artStyle","2D"),
                world=p.optString("world")))
            val cast=p.optJSONArray("characters") ?: JSONArray()
            for(j in 0 until cast.length()){
                val h=cast.getJSONObject(j)
                dao.insertCharacter(CharacterEntity(seriesId=seriesId,name=h.getString("name"),
                    appearance=h.optString("appearance"),personality=h.optString("personality"),
                    voiceDescription=h.optString("voiceDescription"),
                    referenceUri=h.optString("referenceUri").ifBlank { null }))
            }
            val episodes=p.optJSONArray("episodes") ?: JSONArray()
            for(j in 0 until episodes.length()){
                val e=episodes.getJSONObject(j)
                val episodeId=dao.insertEpisode(EpisodeEntity(seriesId=seriesId,title=e.getString("title"),
                    outline=e.optString("outline"),season=e.optInt("season",1),number=e.optInt("number",1)))
                val scenes=e.optJSONArray("scenes") ?: JSONArray()
                for(k in 0 until scenes.length()){
                    val sc=scenes.getJSONObject(k)
                    dao.insertScene(SceneEntity(episodeId=episodeId,position=sc.optInt("position",k),
                        title=sc.optString("title","Сцена"),action=sc.optString("action"),
                        dialogue=sc.optString("dialogue"),camera=sc.optString("camera"),
                        durationSec=sc.optInt("durationSec",4).coerceIn(1,30),
                        imageUri=sc.optString("imageUri").ifBlank { null }))
                }
            }
        }
        return projects.length()
    }
}
