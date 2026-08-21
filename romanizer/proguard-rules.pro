# Keep the initializer for reflection
-keep class com.metrolist.romanizer.RomanizerInitializer { *; }
-keep class com.metrolist.romanizer.JapaneseRomanizerImpl { *; }
-keep class com.metrolist.romanizer.MandarinRomanizerImpl { *; }

# Pinyin library uses Class.newInstance()
-keep,allowobfuscation class com.github.houbb.pinyin.** {
    <init>();
}

# Kuromoji dictionary and tokenizer classes
-keep class com.atilika.kuromoji.** { *; }

