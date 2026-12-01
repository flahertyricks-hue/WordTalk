# 没有任何反射/生成代码的第三方库了：保持默认规则即可。
# 保留应用自身的 model 类名，便于崩溃栈定位（release 也没开混淆）。
-keep class com.wordtalk.app.data.** { *; }
