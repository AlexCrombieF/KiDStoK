# kotlinx.serialization keeps generated serializers via @Serializable.
# Keep serializer companion accessors for our model classes.
-keepclassmembers class com.kidstok.core.model.** {
    *** Companion;
}
-keepclasseswithmembers class com.kidstok.core.model.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class com.kidstok.core.model.**$$serializer { *; }
