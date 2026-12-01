package com.wordtalk.app.ui.reading

/**
 * 阅读模块的第一批原创短文（2026-12-01）。
 *
 * 为什么先做原创：新概念/教材/新闻全文都有版权，不能直接塞进 APK。
 * 这 10 篇是 A2–B1 的原创小故事/科普，先验证「阅读卡带 → 点词 → 朗读 → 读后三题」，
 * 后面按同一个数据模板继续加文章即可。
 */
data class ReadingArticle(
    val id: String,
    val title: String,
    val titleZh: String,
    val level: String,
    val topic: String,
    val minutes: Int,
    val introZh: String,
    val paragraphs: List<ReadingParagraph>,
    val questions: List<ReadingQuestion>,
    val focusWords: List<String> = emptyList(),
) {
    val wordCount: Int = paragraphs.sumOf { p ->
        Regex("[A-Za-z][A-Za-z'’\\-]*").findAll(p.en).count()
    }

    val fullText: String get() = paragraphs.joinToString("\n\n") { it.en }
}

data class ReadingParagraph(val en: String, val zh: String)

data class ReadingQuestion(
    val prompt: String,
    val options: List<String>,
    val answer: Int,
    val explain: String,
)

object ReadingLibrary {
    val articles: List<ReadingArticle> = listOf(
        ReadingArticle(
            id = "umbrella",
            title = "The Umbrella on the Bus",
            titleZh = "公交车上的伞",
            level = "A2",
            topic = "日常",
            minutes = 3,
            introZh = "一把被落在座位上的蓝伞，让两个陌生人在雨里同行了一段路。",
            focusWords = listOf("umbrella", "seat", "empty", "surprised", "share", "corner"),
            paragraphs = listOf(
                ReadingParagraph(
                    en = "On a rainy Tuesday, Mina left work late. She ran to the bus stop with her bag over her head. When the bus came, she sat down and found a small blue umbrella on the seat beside her. It was still wet. She looked around, but the bus was almost empty.",
                    zh = "一个下雨的星期二，米娜下班很晚。她把包顶在头上跑到公交站。公交车来了，她坐下后，发现旁边的座位上有一把蓝色的小伞。伞还是湿的。她环顾四周，但车上几乎空了。",
                ),
                ReadingParagraph(
                    en = "At the next stop, an old man got on. He had no umbrella, and his coat was dark with rain. Mina held out the blue umbrella. \"Is this yours?\" she asked. The man looked surprised. \"It was,\" he said. \"I left it here yesterday. I thought I had lost it.\"",
                    zh = "下一站，一位老人上了车。他没有伞，外套被雨淋得发黑。米娜把蓝伞递过去。“这是您的吗？”她问。老人看起来很惊讶。“曾经是，”他说，“我昨天把它落在这儿了。我还以为丢了。”",
                ),
                ReadingParagraph(
                    en = "Mina gave him the umbrella. He thanked her and opened it. Then he looked at her wet hair and said, \"We can share it to the corner.\" They walked together under the small umbrella, talking about the rain. At the corner, they said goodbye like old friends.",
                    zh = "米娜把伞给了他。老人道谢后撑开伞，又看了看她湿漉漉的头发，说：“我们可以一起撑到街角。”他们挤在这把小伞下一起走，聊着这场雨。到了街角，他们像老朋友一样道别。",
                ),
            ),
            questions = listOf(
                ReadingQuestion(
                    prompt = "米娜为什么拿着那把蓝伞？",
                    options = listOf("她在座位上捡到的", "她刚从商店买的", "老人送给她的", "她向同事借的"),
                    answer = 0,
                    explain = "第二段之前写得很清楚：她在座位上发现了这把伞。",
                ),
                ReadingQuestion(
                    prompt = "老人为什么感到惊讶？",
                    options = listOf("他认出了自己的伞", "公交车太慢了", "米娜认识他", "雨突然停了"),
                    answer = 0,
                    explain = "他说“It was”，说明这正是他昨天落在车上的伞。",
                ),
                ReadingQuestion(
                    prompt = "故事主要想表达什么？",
                    options = listOf("雨天出门一定要带伞", "一个小举动能让陌生人变得亲近", "公交车比走路快", "老人记性不好"),
                    answer = 1,
                    explain = "一把伞让两个人一起走、一起聊天，重点在陌生人之间的善意。",
                ),
            ),
        ),
        ReadingArticle(
            id = "night-train",
            title = "The Night Train",
            titleZh = "夜行列车",
            level = "A2",
            topic = "旅行",
            minutes = 3,
            introZh = "第一次在火车上过夜的男孩，遇到了一位带着橘子的陌生人。",
            focusWords = listOf("carriage", "midnight", "orange", "company", "platform", "realize"),
            paragraphs = listOf(
                ReadingParagraph(
                    en = "Daniel had never slept on a train before. At ten o'clock, he climbed into the small bed and looked out of the window. The lights of the city moved slowly behind him, and then there was only darkness.",
                    zh = "丹尼尔以前从未在火车上睡过觉。十点钟，他爬上小床，望向窗外。城市的灯光在身后缓缓移动，然后只剩下一片黑暗。",
                ),
                ReadingParagraph(
                    en = "He could not sleep. At midnight, he went to the end of the carriage. A woman was sitting there with a bag of oranges. \"Can't sleep?\" she asked. Daniel shook his head. She gave him an orange. They talked quietly about their trips. She was going to visit her sister; Daniel was going to see his grandmother.",
                    zh = "他睡不着。午夜时，他走到车厢尽头。一位女士坐在那里，身边有一袋橘子。“睡不着？”她问。丹尼尔摇了摇头。她递给他一个橘子。他们轻声聊起各自的旅程。她去看姐姐，丹尼尔去看奶奶。",
                ),
                ReadingParagraph(
                    en = "In the morning, the train crossed a wide river. The woman smiled and said, \"We are almost there.\" Daniel realized that he had slept for two hours after all. He thanked her for the orange and the company. When he stepped off the train, his grandmother was waiting on the platform.",
                    zh = "早晨，火车穿过一条宽阔的河。女士笑着说：“我们快到了。”丹尼尔这才意识到，自己其实睡了两个小时。他感谢她的橘子和陪伴。走下火车时，奶奶正在站台上等他。",
                ),
            ),
            questions = listOf(
                ReadingQuestion(
                    prompt = "丹尼尔为什么去车厢尽头？",
                    options = listOf("他睡不着", "他去找厕所", "他去买橘子", "他去见朋友"),
                    answer = 0,
                    explain = "文中说他“could not sleep”，所以走到车厢尽头。",
                ),
                ReadingQuestion(
                    prompt = "女士给了丹尼尔什么？",
                    options = listOf("一个橘子", "一本书", "一张车票", "一杯茶"),
                    answer = 0,
                    explain = "她递给他一个橘子，之后他们聊起各自的旅程。",
                ),
                ReadingQuestion(
                    prompt = "故事结尾丹尼尔发现什么？",
                    options = listOf("他其实睡了一会儿", "他坐错了车", "奶奶没有来", "女士是他的亲戚"),
                    answer = 0,
                    explain = "他意识到自己“had slept for two hours after all”。",
                ),
            ),
        ),
        ReadingArticle(
            id = "garden",
            title = "The Garden Between Buildings",
            titleZh = "楼间花园",
            level = "A2",
            topic = "社区",
            minutes = 3,
            introZh = "两栋楼之间无人问津的角落，被六棵番茄苗变成了一块会说话的地方。",
            focusWords = listOf("corner", "clear", "neighbor", "seed", "bench", "plant"),
            paragraphs = listOf(
                ReadingParagraph(
                    en = "The corner between two buildings was full of dry grass and old boxes. Nobody used it. One spring, a woman named Rosa cleared the boxes and planted six tomato plants.",
                    zh = "两栋楼之间的角落长满干草，堆着旧箱子。没人用它。一个春天，一位叫罗莎的女士清走箱子，种下六棵番茄苗。",
                ),
                ReadingParagraph(
                    en = "At first, the neighbors only watched. Then a boy asked if he could help. He carried water. An old man brought seeds. A family gave them a wooden bench. By summer, the corner had tomatoes, beans, and sunflowers.",
                    zh = "起初，邻居们只是看着。后来，一个男孩问能不能帮忙。他负责提水。一位老人送来种子。一家人送来一条木长椅。到了夏天，这个角落有了番茄、豆角和向日葵。",
                ),
                ReadingParagraph(
                    en = "People began to meet there after work. They talked about the weather, shared vegetables, and watched the sun go down. The garden was small, but it made the tall buildings feel less cold. Rosa said, \"We did not just plant tomatoes. We planted a place to meet.\"",
                    zh = "人们下班后开始在那里碰面。他们聊天气、分蔬菜、看日落。花园很小，却让高楼不那么冷。罗莎说：“我们种下的不只是番茄，是一个见面之处。”",
                ),
            ),
            questions = listOf(
                ReadingQuestion(
                    prompt = "这块角落一开始是什么样？",
                    options = listOf("干草和旧箱子", "一个小公园", "一个停车场", "一家商店"),
                    answer = 0,
                    explain = "第一段写它是“dry grass and old boxes”。",
                ),
                ReadingQuestion(
                    prompt = "邻居们后来做了什么？",
                    options = listOf("帮忙浇水、送种子、搬长椅", "把花园拆了", "叫来了警察", "都搬走了"),
                    answer = 0,
                    explain = "男孩提水、老人送种子、一家人送长椅。",
                ),
                ReadingQuestion(
                    prompt = "罗莎说的“种下了一个见面之处”是什么意思？",
                    options = listOf("花园让邻居们开始交往", "她只种了番茄", "她买了一条长椅", "她想搬家"),
                    answer = 0,
                    explain = "花园成了邻居们聊天、分享、相聚的地方。",
                ),
            ),
        ),
        ReadingArticle(
            id = "platform-dog",
            title = "The Dog at Platform Three",
            titleZh = "三号站台的狗",
            level = "A2",
            topic = "温情",
            minutes = 3,
            introZh = "每天傍晚五点，一只棕色的狗都会来三号站台，等一个出海的人。",
            focusWords = listOf("platform", "ticket gate", "station master", "owner", "believe", "bark"),
            paragraphs = listOf(
                ReadingParagraph(
                    en = "Every evening at five o'clock, a brown dog came to Platform Three. He sat by the ticket gate and watched the people coming out. The station master, Mr. Chen, always gave him a bowl of water.",
                    zh = "每天傍晚五点，一只棕色的狗都会来到三号站台。它坐在检票口旁，看着人流走出。站长陈先生总会给它一碗水。",
                ),
                ReadingParagraph(
                    en = "\"He is waiting for his owner,\" Mr. Chen told a passenger. \"The man works on a ship. He left a month ago.\" The passenger looked at the dog. \"Will he come back?\" she asked. \"I don't know,\" Mr. Chen said. \"But the dog believes he will.\"",
                    zh = "“它在等主人，”陈先生对一位乘客说，“那人在船上工作，一个月前走了。”乘客看着狗问：“他会回来吗？”“我不知道，”陈先生说，“但狗相信他会。”",
                ),
                ReadingParagraph(
                    en = "One Friday, the dog stood up suddenly. A man in a blue coat walked through the gate. The dog ran to him, jumping and barking. The man dropped his bag and held the dog. Mr. Chen smiled and put away the water bowl. That evening, for the first time in a month, the dog did not stay at the station.",
                    zh = "一个星期五，狗突然站了起来。一个穿蓝外套的男人穿过检票口。狗跑过去，又跳又叫。男人丢下包，抱住了狗。陈先生笑了，收起了水碗。那天傍晚，一个月来第一次，狗没有留在车站。",
                ),
            ),
            questions = listOf(
                ReadingQuestion(
                    prompt = "狗每天傍晚在哪里等？",
                    options = listOf("三号站台", "公园", "船上", "陈先生家"),
                    answer = 0,
                    explain = "第一句就点明是 Platform Three。",
                ),
                ReadingQuestion(
                    prompt = "狗在等谁？",
                    options = listOf("它的主人", "陈先生", "一位乘客", "另一只狗"),
                    answer = 0,
                    explain = "陈先生说它在等出海工作的主人。",
                ),
                ReadingQuestion(
                    prompt = "星期五发生了什么？",
                    options = listOf("主人回来了", "狗离开了车站", "陈先生关站了", "下起了大雨"),
                    answer = 0,
                    explain = "穿蓝外套的男人出现，狗跑过去，主人把它抱起来。",
                ),
            ),
        ),
        ReadingArticle(
            id = "bees",
            title = "The Language of Bees",
            titleZh = "蜜蜂的语言",
            level = "B1",
            topic = "科普",
            minutes = 4,
            introZh = "蜜蜂不会说话，却能用一个“8 字舞”告诉同伴食物在哪个方向、有多远。",
            focusWords = listOf("hive", "perform", "direction", "distance", "communicate", "nature"),
            paragraphs = listOf(
                ReadingParagraph(
                    en = "Bees do not speak, but they can tell each other where food is. A bee that finds flowers returns to the hive and performs a special dance. The dance is a kind of map.",
                    zh = "蜜蜂不会说话，却能告诉同伴食物在哪里。找到花的蜜蜂会回到蜂巢，跳一支特别的舞。这支舞就像一张地图。",
                ),
                ReadingParagraph(
                    en = "If the food is close, the bee moves in a small circle. If it is far away, the bee moves in a figure eight. The direction of the dance shows the direction of the food compared with the sun. The longer the dance, the farther the food.",
                    zh = "如果食物很近，蜜蜂就转一个小圈；如果很远，就走一个“8”字。舞蹈的方向表示食物相对太阳的方向；舞跳得越久，食物越远。",
                ),
                ReadingParagraph(
                    en = "Scientists have studied this dance for many years. They found that bees can make mistakes, and other bees may follow the wrong dance. But most of the time, the dance works. It is one of the most surprising ways of communication in nature.",
                    zh = "科学家研究这种舞很多年了。他们发现蜜蜂也会犯错，其他蜜蜂可能跟着错误的舞走。但大多数时候，这支舞是有效的。这是自然界最令人惊讶的交流方式之一。",
                ),
            ),
            questions = listOf(
                ReadingQuestion(
                    prompt = "蜜蜂用什么方式告诉同伴食物在哪里？",
                    options = listOf("跳舞", "叫喊", "留下气味", "拍打翅膀"),
                    answer = 0,
                    explain = "第一段说蜜蜂回到蜂巢“performs a special dance”。",
                ),
                ReadingQuestion(
                    prompt = "如果食物很远，蜜蜂怎么跳？",
                    options = listOf("走 8 字形", "转小圈", "走直线", "一动不动"),
                    answer = 0,
                    explain = "第二段说食物远时“moves in a figure eight”。",
                ),
                ReadingQuestion(
                    prompt = "科学家发现了什么？",
                    options = listOf("蜜蜂有时也会跳错", "蜜蜂从不犯错", "蜜蜂不交流", "蜜蜂只吃花"),
                    answer = 0,
                    explain = "第三段说蜜蜂会犯错，其他蜜蜂可能跟错。",
                ),
            ),
        ),
        ReadingArticle(
            id = "old-bicycle",
            title = "The Old Bicycle",
            titleZh = "旧自行车",
            level = "A2",
            topic = "家庭",
            minutes = 3,
            introZh = "车库里那辆掉漆的红自行车，载着爷爷三十年的路。",
            focusWords = listOf("garage", "paint", "tire", "chain", "smoothly", "imagine"),
            paragraphs = listOf(
                ReadingParagraph(
                    en = "In the back of the garage, Leo found an old bicycle. It was red, but most of the paint had gone. The tires were flat, and the chain was covered with dust. His mother said it was his grandfather's bicycle.",
                    zh = "在车库深处，利奥发现了一辆旧自行车。它是红色的，但大部分漆已经掉了。轮胎瘪了，链条上全是灰。妈妈说，这是爷爷的自行车。",
                ),
                ReadingParagraph(
                    en = "Leo and his father cleaned it for a whole weekend. They changed the tires and oiled the chain. On Sunday evening, Leo rode it around the block. The bicycle was heavy and made a small noise, but it moved smoothly.",
                    zh = "利奥和爸爸花了整个周末清理它。他们换了轮胎，给链条上了油。星期日傍晚，利奥骑着它绕街区转了一圈。自行车很重，发出一点小声音，但骑起来很顺。",
                ),
                ReadingParagraph(
                    en = "\"Your grandfather rode this to work for thirty years,\" his father said. Leo looked at the old red frame. He began to imagine his grandfather on it, young and in a hurry. Suddenly, the bicycle did not feel old anymore. It felt like a story he could ride.",
                    zh = "“你爷爷骑这辆车上班，骑了三十年，”爸爸说。利奥看着旧红色的车架，开始想象爷爷骑着它的样子，年轻、匆匆忙忙。突然间，这辆车不再显得旧了。它像一段他可以骑上去的故事。",
                ),
            ),
            questions = listOf(
                ReadingQuestion(
                    prompt = "利奥在哪里找到自行车？",
                    options = listOf("车库后面", "商店里", "学校里", "公园里"),
                    answer = 0,
                    explain = "第一段开头就是“In the back of the garage”。",
                ),
                ReadingQuestion(
                    prompt = "自行车原来是谁的？",
                    options = listOf("爷爷的", "爸爸的", "邻居的", "利奥新买的"),
                    answer = 0,
                    explain = "妈妈说这是爷爷的自行车。",
                ),
                ReadingQuestion(
                    prompt = "骑上自行车后利奥有什么感觉？",
                    options = listOf("它像一段可以骑的故事", "它太旧了想扔掉", "它骑得飞快", "他感到害怕"),
                    answer = 0,
                    explain = "结尾说他觉得这辆车像“a story he could ride”。",
                ),
            ),
        ),
        ReadingArticle(
            id = "cup-of-tea",
            title = "A Cup of Tea",
            titleZh = "一杯茶",
            level = "A2",
            topic = "友情",
            minutes = 3,
            introZh = "一场早上的争吵，被下午厨房里的一杯茶慢慢化开。",
            focusWords = listOf("argument", "colleague", "report", "kettle", "kindness", "apologize"),
            paragraphs = listOf(
                ReadingParagraph(
                    en = "Nina and her colleague Ben had a small argument in the morning. Ben said Nina's report was late. Nina said Ben had not given her the numbers. They did not speak for the rest of the day.",
                    zh = "妮娜和同事本早上吵了一小架。本说妮娜的报告交晚了，妮娜说本没把数字给她。那天剩下的时间，他们没再说话。",
                ),
                ReadingParagraph(
                    en = "In the afternoon, Nina went to the kitchen. Ben was there, waiting for the kettle. Neither of them said anything. Nina took two cups from the shelf. \"Tea?\" she asked. Ben looked at her for a moment. \"Yes,\" he said. \"Thank you.\"",
                    zh = "下午，妮娜去了茶水间。本在那里等水壶。两个人都没说话。妮娜从架子上拿了两个杯子。“喝茶吗？”她问。本看了她一会儿。“好，”他说，“谢谢。”",
                ),
                ReadingParagraph(
                    en = "They sat at the small table and drank their tea. Then Ben said, \"I'm sorry. I should have asked you first.\" Nina nodded. \"Me too.\" The argument was not completely gone, but the tea had made it smaller. Sometimes a small kindness is the first step back.",
                    zh = "他们坐在小桌旁喝茶。然后本说：“对不起，我应该先问你。”妮娜点点头：“我也是。”争吵没有完全消失，但茶让它变小了。有时候，一点小善意就是和好的第一步。",
                ),
            ),
            questions = listOf(
                ReadingQuestion(
                    prompt = "妮娜和本为什么吵架？",
                    options = listOf("报告和数字的问题", "谁泡茶", "谁迟到了", "谁坐桌子"),
                    answer = 0,
                    explain = "本说报告晚了，妮娜说本没给数字。",
                ),
                ReadingQuestion(
                    prompt = "妮娜做了什么让气氛变好？",
                    options = listOf("给本倒茶", "离开厨房", "大声道歉", "打电话"),
                    answer = 0,
                    explain = "她拿了两个杯子，问本要不要喝茶。",
                ),
                ReadingQuestion(
                    prompt = "故事想告诉我们什么？",
                    options = listOf("小善意能让人重新开始", "茶很好喝", "不要和同事说话", "报告不重要"),
                    answer = 0,
                    explain = "结尾说“a small kindness is the first step back”。",
                ),
            ),
        ),
        ReadingArticle(
            id = "last-page",
            title = "The Last Page",
            titleZh = "最后一页",
            level = "B1",
            topic = "阅读",
            minutes = 4,
            introZh = "图书馆的书最后一页，藏着一行铅笔字，也藏着一个个陌生读者的回声。",
            focusWords = listOf("borrow", "pencil", "shelf", "message", "reader", "librarian"),
            paragraphs = listOf(
                ReadingParagraph(
                    en = "Every Friday, Mia borrowed a book from the small library near her school. She liked stories about faraway places. One day, she found a sentence written in pencil on the last page: \"If you like this book, leave a note for the next reader.\"",
                    zh = "每个星期五，米娅都会从学校附近的小图书馆借一本书。她喜欢关于远方地方的故事。一天，她在最后一页发现一行铅笔字：“如果你喜欢这本书，给下一位读者留句话。”",
                ),
                ReadingParagraph(
                    en = "Mia wrote a short message and put the book back. The next week, the same book was on the shelf again. A new note was under hers: \"I read this on a train. It made the trip shorter.\" Mia smiled. She began to look for books with notes inside.",
                    zh = "米娅写了一句短话，把书放回去。下个星期，同一本书又出现在书架上。她的留言下面多了一行新字：“我在火车上读的。它让旅程变短了。”米娅笑了。她开始专门找里面有留言的书。",
                ),
                ReadingParagraph(
                    en = "By the end of the year, she had found twelve notes. They were from different people: a nurse, a teacher, a boy who could not sleep. Mia never met them, but she felt like they were friends. The library was small, but the notes made it feel very large.",
                    zh = "到了年底，她找到了十二张留言。它们来自不同的人：一位护士、一位老师、一个睡不着的男孩。米娅从未见过他们，却觉得他们是朋友。图书馆很小，但这些留言让它显得很大。",
                ),
            ),
            questions = listOf(
                ReadingQuestion(
                    prompt = "米娅在书最后一页发现了什么？",
                    options = listOf("一行铅笔字", "一张车票", "一张照片", "一个电话号码"),
                    answer = 0,
                    explain = "最后一页有一行铅笔写的留言。",
                ),
                ReadingQuestion(
                    prompt = "新留言说了什么？",
                    options = listOf("有人在火车上读了这本书", "这本书很无聊", "请把书还回去", "图书馆要关门"),
                    answer = 0,
                    explain = "留言说“I read this on a train. It made the trip shorter.”",
                ),
                ReadingQuestion(
                    prompt = "为什么米娅觉得图书馆变大了？",
                    options = listOf("留言让她认识了不同的读者", "图书馆搬走了", "她读了很多书", "她当了管理员"),
                    answer = 0,
                    explain = "十二张留言来自不同的人，让她觉得和陌生读者成了朋友。",
                ),
            ),
        ),
        ReadingArticle(
            id = "why-we-forget",
            title = "Why We Forget",
            titleZh = "我们为什么会遗忘",
            level = "B1",
            topic = "心理",
            minutes = 4,
            introZh = "遗忘并不总是敌人。大脑每天要处理太多信息，忘掉一部分，反而是在帮你记住重要的。",
            focusWords = listOf("forget", "memory", "brain", "information", "review", "enemy"),
            paragraphs = listOf(
                ReadingParagraph(
                    en = "We often think forgetting is a problem. We study a word, and the next day it is gone. But scientists say forgetting is also useful. Our brains receive thousands of pieces of information every day. If we remembered everything, we would be overwhelmed.",
                    zh = "我们常觉得遗忘是个问题。学了一个单词，第二天就忘了。但科学家说，遗忘也有用。我们的大脑每天接收成千上万条信息。如果什么都记得，我们会被压垮。",
                ),
                ReadingParagraph(
                    en = "Forgetting helps the brain decide what matters. When you sleep, the brain sorts new memories and connects them with old ones. That is why a good night's sleep can help you remember what you learned.",
                    zh = "遗忘帮助大脑判断什么重要。睡觉时，大脑会整理新记忆，并把它们和旧记忆连接起来。所以，一夜好眠能帮你记住学过的东西。",
                ),
                ReadingParagraph(
                    en = "Of course, we still want to remember important things. One good way is to review them at the right time. Another is to use them. A word that you read, hear, and speak is easier to keep than a word that you only see once. Forgetting is not the enemy. It is part of how memory works.",
                    zh = "当然，我们还是想记住重要的东西。一个好办法是在合适的时间复习；另一个办法是使用它。一个你读过、听过、说过的词，比只看过一次的词更容易留住。遗忘不是敌人，它是记忆运作的一部分。",
                ),
            ),
            questions = listOf(
                ReadingQuestion(
                    prompt = "科学家为什么说遗忘也有用？",
                    options = listOf("大脑每天信息太多，需要筛选", "遗忘让人更聪明", "记忆不重要", "睡觉会忘事"),
                    answer = 0,
                    explain = "文章说如果什么都记得，人会被信息压垮。",
                ),
                ReadingQuestion(
                    prompt = "睡眠对记忆有什么帮助？",
                    options = listOf("整理新记忆并和旧记忆连接", "让大脑完全休息", "让人忘记烦恼", "让人做梦"),
                    answer = 0,
                    explain = "第二段说睡眠时大脑会“sorts new memories and connects them with old ones”。",
                ),
                ReadingQuestion(
                    prompt = "文章建议怎样记住重要的东西？",
                    options = listOf("在合适的时间复习并使用它", "只看一次", "不睡觉", "努力忘记它"),
                    answer = 0,
                    explain = "最后一段给了两个办法：按时复习、实际使用。",
                ),
            ),
        ),
        ReadingArticle(
            id = "morning-market",
            title = "The Morning Market",
            titleZh = "清晨的市场",
            level = "A2",
            topic = "生活",
            minutes = 3,
            introZh = "星期六清晨，莉娜跟着奶奶去市场，学会了挑“有太阳味道”的番茄。",
            focusWords = listOf("market", "basket", "vegetable", "heavy", "fresh", "together"),
            paragraphs = listOf(
                ReadingParagraph(
                    en = "On Saturday morning, Lina's grandmother took her to the market. The market opened before six, but the street was already full of people. There were baskets of tomatoes, piles of green vegetables, and small stands selling hot breakfast.",
                    zh = "星期六早上，莉娜的奶奶带她去市场。市场六点前就开了，街上已经挤满了人。一篮篮番茄、一堆堆青菜，还有卖热早餐的小摊。",
                ),
                ReadingParagraph(
                    en = "\"Look at the tomatoes,\" her grandmother said. \"Pick the ones that are heavy and smell like the sun.\" Lina laughed. \"Tomatoes don't smell like the sun.\" Her grandmother smiled. \"Try one.\" Lina held a warm tomato near her nose. It smelled sweet and a little like grass.",
                    zh = "“看看这些番茄，”奶奶说，“挑重的、有太阳味道的。”莉娜笑了：“番茄哪有太阳的味道。”奶奶笑笑：“你闻闻。”莉娜把一个温热的番茄凑到鼻子前，闻到甜味，还有一点青草味。",
                ),
                ReadingParagraph(
                    en = "They bought tomatoes, eggs, and fresh bread. Then they sat on a low wall and ate breakfast while the market woke up around them. Lina understood why her grandmother came every week. It was not only about food. It was about the morning, the voices, and the time they spent together.",
                    zh = "她们买了番茄、鸡蛋和新鲜面包，然后坐在一堵矮墙上吃早餐，市场在她们周围慢慢醒来。莉娜明白了奶奶为什么每星期都来。不只是为了食物，还为了清晨、人声，以及她们一起度过的时光。",
                ),
            ),
            questions = listOf(
                ReadingQuestion(
                    prompt = "市场什么时候开门？",
                    options = listOf("六点前", "八点", "中午", "晚上"),
                    answer = 0,
                    explain = "第一段说“The market opened before six”。",
                ),
                ReadingQuestion(
                    prompt = "奶奶怎么挑番茄？",
                    options = listOf("挑重的、有太阳味道的", "挑最小的", "挑最红的", "随便拿"),
                    answer = 0,
                    explain = "奶奶说“Pick the ones that are heavy and smell like the sun”。",
                ),
                ReadingQuestion(
                    prompt = "莉娜明白了什么？",
                    options = listOf("奶奶每周来市场不只是为了食物", "市场很吵", "番茄很贵", "奶奶不喜欢做饭"),
                    answer = 0,
                    explain = "结尾说还有清晨、人声和她们一起度过的时光。",
                ),
            ),
        ),
    )

    fun byId(id: String): ReadingArticle? = articles.firstOrNull { it.id == id }
}
