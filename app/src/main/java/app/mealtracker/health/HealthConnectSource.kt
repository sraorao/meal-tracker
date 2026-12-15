package app.mealtracker.health

import android.content.Context
import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.aggregate.AggregateMetric
import androidx.health.connect.client.permission.HealthPermission
import androidx.health.connect.client.records.ActiveCaloriesBurnedRecord
import androidx.health.connect.client.records.DistanceRecord
import androidx.health.connect.client.records.ExerciseSessionRecord
import androidx.health.connect.client.records.HeartRateRecord
import androidx.health.connect.client.records.Record
import androidx.health.connect.client.records.RestingHeartRateRecord
import androidx.health.connect.client.records.StepsRecord
import androidx.health.connect.client.records.TotalCaloriesBurnedRecord
import androidx.health.connect.client.records.metadata.DataOrigin
import androidx.health.connect.client.request.AggregateRequest
import androidx.health.connect.client.request.ReadRecordsRequest
import androidx.health.connect.client.time.TimeRangeFilter
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/**
 * Reads workouts, steps, calories and distance from Health Connect (Android's on-phone health
 * data store). Read-only: Meal Tracker never writes there. No network is involved.
 */
class HealthConnectSource(private val context: Context) : HealthSource {

    private val client by lazy { HealthConnectClient.getOrCreate(context) }

    override val permissions: Set<String> = setOf(
        HealthPermission.getReadPermission(ExerciseSessionRecord::class),
        HealthPermission.getReadPermission(StepsRecord::class),
        HealthPermission.getReadPermission(ActiveCaloriesBurnedRecord::class),
        HealthPermission.getReadPermission(TotalCaloriesBurnedRecord::class),
        HealthPermission.getReadPermission(DistanceRecord::class),
        HealthPermission.getReadPermission(RestingHeartRateRecord::class),
        HealthPermission.getReadPermission(HeartRateRecord::class),
    )

    override fun availability(): HealthAvailability = when (HealthConnectClient.getSdkStatus(context)) {
        HealthConnectClient.SDK_AVAILABLE -> HealthAvailability.AVAILABLE
        HealthConnectClient.SDK_UNAVAILABLE_PROVIDER_UPDATE_REQUIRED -> HealthAvailability.NEEDS_INSTALL_OR_UPDATE
        else -> HealthAvailability.UNAVAILABLE
    }

    override suspend fun granted(): Set<String> = client.permissionController.getGrantedPermissions()

    /** Every record of a type in the time range, across pages. */
    private suspend fun <T : Record> readAll(type: kotlin.reflect.KClass<T>, from: Instant, to: Instant): List<T> {
        val records = mutableListOf<T>()
        var page: String? = null
        do {
            val response = client.readRecords(ReadRecordsRequest(type, TimeRangeFilter.between(from, to), pageToken = page))
            records += response.records
            page = response.pageToken
        } while (page != null)
        return records
    }

    override suspend fun restingHeartRates(from: Instant, to: Instant): List<HeartReading> =
        runCatching { readAll(RestingHeartRateRecord::class, from, to).map { HeartReading(it.time, it.beatsPerMinute) } }
            .getOrDefault(emptyList())

    override suspend fun heartRateSamples(from: Instant, to: Instant): List<HeartReading> =
        runCatching {
            readAll(HeartRateRecord::class, from, to).flatMap { r -> r.samples.map { HeartReading(it.time, it.beatsPerMinute) } }
                .filter { !it.time.isBefore(from) && it.time.isBefore(to) }
        }.getOrDefault(emptyList())

    override suspend fun workouts(from: Instant, to: Instant): List<BandWorkout> {
        val sessions = readAll(ExerciseSessionRecord::class, from, to)
        return sessions.map { s ->
            val origin = s.metadata.dataOrigin
            BandWorkout(
                id = s.metadata.id,
                start = s.startTime, end = s.endTime,
                exerciseType = s.exerciseType,
                title = s.title,
                distanceM = sum(DistanceRecord.DISTANCE_TOTAL, s.startTime, s.endTime, origin)?.inMeters,
                activeKcal = sum(ActiveCaloriesBurnedRecord.ACTIVE_CALORIES_TOTAL, s.startTime, s.endTime, origin)?.inKilocalories,
                totalKcal = sum(TotalCaloriesBurnedRecord.ENERGY_TOTAL, s.startTime, s.endTime, origin)?.inKilocalories,
                origin = origin.packageName,
            )
        }
    }

    override suspend fun steps(from: Instant, to: Instant): Long? =
        sum(StepsRecord.COUNT_TOTAL, from, to, null)

    override suspend fun check(days: List<LocalDate>): List<DayCheck> = days.map { d ->
        val zone = ZoneId.systemDefault()
        val from = d.atStartOfDay(zone).toInstant()
        val to = d.plusDays(1).atStartOfDay(zone).toInstant()
        val sources = mutableSetOf<String>()
        val steps = runCatching {
            client.aggregate(AggregateRequest(setOf(StepsRecord.COUNT_TOTAL), TimeRangeFilter.between(from, to)))
                .also { r -> sources += r.dataOrigins.map { it.packageName } }[StepsRecord.COUNT_TOTAL]
        }.getOrNull()
        val active = sum(ActiveCaloriesBurnedRecord.ACTIVE_CALORIES_TOTAL, from, to, null)?.inKilocalories
        val workouts = runCatching { workouts(from, to) }.getOrDefault(emptyList())
        sources += workouts.map { it.origin }
        val resting = restingHeartRates(from, to)
        val samples = heartRateSamples(from, to)
        DayCheck(d, steps, active, workouts.size, sources, resting.maxByOrNull { it.time }?.bpm, samples.size)
    }

    /** One aggregate, or null if there's no data or no permission for it. */
    private suspend fun <T : Any> sum(metric: AggregateMetric<T>, from: Instant, to: Instant, origin: DataOrigin?): T? =
        runCatching {
            client.aggregate(
                AggregateRequest(
                    metrics = setOf(metric),
                    timeRangeFilter = TimeRangeFilter.between(from, to),
                    dataOriginFilter = origin?.let { setOf(it) } ?: emptySet(),
                ),
            )[metric]
        }.getOrNull()
}
