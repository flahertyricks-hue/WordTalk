package com.wordtalk.app

import android.app.Application
import android.content.Context
import com.wordtalk.app.data.AppRepository
import com.wordtalk.app.data.Db
import com.wordtalk.app.data.Net
import com.wordtalk.app.data.Prefs
import com.wordtalk.app.data.SeedImporter
import com.wordtalk.app.speech.Haptics
import com.wordtalk.app.speech.Sfx
import com.wordtalk.app.speech.TtsSpeaker
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class WordTalkApp : Application() {

    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }
}

/**
 * 手写依赖容器：MVP 不引 Hilt，六个依赖用构造注入足够，
 * 也方便以后整体替换（比如换成 Repository 接口 + Koin）。
 *
 * 全部离线：不联网、不登录、不付费。朗读靠系统 TTS（锁 en-US），
 * 跟读核对靠系统端上语音识别，都不需要 Key。
 */
class AppContainer(context: Context) {

    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    val db: Db = Db(context)
    val repo = AppRepository(db)

    /** 联网能力：只为跟读识别与连通性自检服务，不传任何学习数据。 */
    val net = Net(context)

    // 奖励体系（糖豆 / 机票）已整体移除：不迁移旧余额、不建旧表，
    // 学习进度与词库数据全部保留。

    /** 学习节奏偏好：每天新学几个词（用户可在首页当场调）。 */
    val prefs = Prefs(context)

    val tts = TtsSpeaker(context)

    /** 触感反馈（振动），开关存在 prefs 里。 */
    val sfx = Sfx(context)
    val haptics = Haptics(context, prefs, sfx)

    init {
        appScope.launch {
            runCatching { SeedImporter(context, db).ensureSeeded() }
        }
    }
}
