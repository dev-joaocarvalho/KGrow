-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.**
-keepclassmembers @kotlinx.serialization.Serializable class com.kgrow.app.** {
    *** Companion;
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class com.kgrow.app.**$$serializer { *; }

# OpenTelemetry (vem junto do SDK da Anthropic) usa a anotacao do AutoValue so na compilacao.
-dontwarn com.google.auto.value.AutoValue

# O SDK da Anthropic e o Jackson leem as classes por reflexao: os nomes ficam como estao.
-keepnames class com.anthropic.** { *; }
-keepnames class com.fasterxml.jackson.** { *; }
