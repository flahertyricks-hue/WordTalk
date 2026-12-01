package com.wordtalk.app.data

/** 把 "3;17;42" 这种关联字段拆成 id 列表，解析不出来的直接丢掉。 */
internal fun splitIds(raw: String): List<Int> =
    if (raw.isBlank()) emptyList()
    else raw.split(';', ',', ' ', '|')
        .mapNotNull { it.trim().takeIf { s -> s.isNotEmpty() }?.toIntOrNull() }
        .distinct()

/**
 * 一个主题下的单词卡。
 *
 * 这一版没有「书」和「单元」：整个 App 只有一个主题（日常交流），
 * 唯一的分级维度是 level —— L1 入门 / L2 基础 / L3 进阶，按词频三等分，各 1000 个。
 * 内容之间靠 phraseIds / sentenceIds 互相串联，不再靠章节。
 */
data class WordEntity(
    val id: Int,
    val level: String,
    val headword: String,
    val pos: String,
    val ipaUs: String,
    val zhCore: String,
    val zhFull: String,
    val freqRank: Int,
    val examTags: String,
    val wordForms: String,
    val englishDef: String,
    val collocations: String,
    val exampleEn: String,
    val exampleZh: String,
    val phraseIds: String,
    val sentenceIds: String,
    val imageType: String,
    val imageQuery: String,
    val imageFile: String,
) {
    val phraseIdList: List<Int> get() = splitIds(phraseIds)
    val sentenceIdList: List<Int> get() = splitIds(sentenceIds)

    /** 考试标签 "gk/cet4/ky" → ["gk","cet4","ky"]。 */
    val examTagList: List<String>
        get() = examTags.split('/').map { it.trim() }.filter { it.isNotEmpty() }

    /** 词形变化按「；」拆，详情页一行一条。 */
    val formLines: List<String>
        get() = wordForms.split('；', ';').map { it.trim() }.filter { it.isNotEmpty() }

    /** 搭配按「、」拆。 */
    val collocationList: List<String>
        get() = collocations.split('、', ',', ';').map { it.trim() }.filter { it.isNotEmpty() }

    /** 英文释义按 " / " 拆（ECDICT 用 " / " 分隔多条义项）。 */
    val defLines: List<String>
        get() = englishDef.split(" / ").map { it.trim() }.filter { it.isNotEmpty() }

    /** 中文全义按 " / " 拆，UI 用换行显示。 */
    val zhFullLines: List<String>
        get() = zhFull.split(" / ").map { it.trim() }.filter { it.isNotEmpty() }
}

/**
 * 常用词块 / 短语。kind: phrasal（动词短语）/ chunk（固定搭配）。
 * wordIds 指向它由哪些词组成，点进去能回到单词卡。
 */
data class PhraseEntity(
    val id: Int,
    val level: String,
    val phrase: String,
    val zh: String,
    val ipaUs: String,
    val wordIds: String,
    val kind: String,
    val imageType: String,
    val imageQuery: String,
    val imageFile: String,
) {
    val wordIdList: List<Int> get() = splitIds(wordIds)
}

/**
 * 整句。听写 / 跟读都以它为最小单位。
 * wordIds 让句子能反查回单词，这是「词 ↔ 句」串联的那根线。
 */
data class SentenceEntity(
    val id: Int,
    val level: String,
    val sentenceEn: String,
    val sentenceZh: String,
    val wordIds: String,
    val dictationMode: String,
    val scoreMode: String,
    val imageType: String,
    val imageQuery: String,
    val imageFile: String,
) {
    val wordIdList: List<Int> get() = splitIds(wordIds)
}

/**
 * 一条网络热词（2026-11-30）。
 *
 * 和单词卡不是一类东西：热词不背、不考、不进 FSRS，它只负责"看一眼、
 * 知道老美遇到这场景会怎么说"。所以它没有 level / freqRank / 词形变化，
 * 只有四样：词本身、中文解释、口语说法、场景标签。
 */
data class SlangEntity(
    val id: Int,
    val term: String,
    val meaning: String,
    /** 美式口语说法。不是直译，是"这话在美国怎么说"，允许不标准。 */
    val enSay: String,
    val scene: String,
    val tag: String,
    val exampleEn: String = "",
    val exampleZh: String = "",
) {
    /** 场景标签：scene + tag 合成一枚小签，空白的不占位。 */
    val chips: List<String>
        get() = listOf(scene, tag).map { it.trim() }.filter { it.isNotEmpty() }
}

/** 三档掌握度分开记录：listen（听得出）/ speak（说得出）/ write（拼得对）。 */
data class LearnStateEntity(
    val entryRef: Int,
    val entryKind: String = "word",
    val dimension: String = "write",
    val stability: Double = 0.0,
    val difficulty: Double = 5.0,
    val dueAt: Long = 0L,
    val reps: Int = 0,
    val lapses: Int = 0,
    val lastGrade: Int = 0,
    val lastReviewAt: Long = 0L,
)

data class PronLogEntity(
    val id: Long = 0L,
    val entryRef: Int,
    val entryKind: String,
    val ts: Long,
    val engine: String,
    val pronScore: Int,
    val accuracy: Int? = null,
    val fluency: Int? = null,
    val completeness: Int? = null,
    val prosody: Int? = null,
    val wordErrorsJson: String = "[]",
    val audioPathLocal: String? = null,
)

// 糖豆已移除（2026-11-27）：WalletEntity / CandyLedgerEntity /
// CandyClaimEntity / CosmeticEntity 随糖豆奖励与主题商店一并删除。
// 旧用户本地已有的糖豆余额不迁移、不兑换，直接废弃；旧表如已存在于
// 老用户手机上不再读写，机票与学习进度相关的数据不受影响。
