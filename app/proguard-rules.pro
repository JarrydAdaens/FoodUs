-keep class com.maksimowiczm.foodyou.common.domain.measurement.MeasurementType

# Ktor 3.4.0 checks for an IntelliJ debugger via desktop JMX. Its optional
# probe catches Throwable and returns false on Android. Keep other warnings.
-dontwarn java.lang.management.ManagementFactory
-dontwarn java.lang.management.RuntimeMXBean
-assumenosideeffects class io.ktor.util.debug.IntellijIdeaDebugDetector {
    public boolean isDebuggerConnected() return false;
}