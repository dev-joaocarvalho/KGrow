package com.kgrow.app.data

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.permission.HealthPermission
import androidx.health.connect.client.records.ExerciseSessionRecord
import androidx.health.connect.client.records.metadata.Device
import androidx.health.connect.client.records.metadata.Metadata
import java.time.Instant
import java.time.ZoneId

/**
 * Grava os treinos concluídos no Health Connect. Apps como GymRats, Google Fit,
 * Samsung Health e Strava leem as sessões de lá e registram o treino sozinhos.
 */
object HealthSync {

    private const val PROVIDER = "com.google.android.apps.healthdata"

    val permissions = setOf(HealthPermission.getWritePermission(ExerciseSessionRecord::class))

    enum class Status { AVAILABLE, NEEDS_INSTALL, UNAVAILABLE }

    fun status(context: Context): Status = when (HealthConnectClient.getSdkStatus(context, PROVIDER)) {
        HealthConnectClient.SDK_AVAILABLE -> Status.AVAILABLE
        HealthConnectClient.SDK_UNAVAILABLE_PROVIDER_UPDATE_REQUIRED -> Status.NEEDS_INSTALL
        else -> Status.UNAVAILABLE
    }

    fun installIntent(): Intent = Intent(Intent.ACTION_VIEW).apply {
        setPackage("com.android.vending")
        data = Uri.parse("market://details?id=$PROVIDER&url=healthconnect%3A%2F%2Fonboarding")
        putExtra("overlay", true)
        putExtra("callerId", "com.kgrow.app")
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }

    private fun client(context: Context) = HealthConnectClient.getOrCreate(context, PROVIDER)

    suspend fun hasPermissions(context: Context): Boolean =
        status(context) == Status.AVAILABLE &&
            client(context).permissionController.getGrantedPermissions().containsAll(permissions)

    /** Usa o id do treino como clientRecordId, então reenviar o mesmo treino só atualiza o registro. */
    suspend fun writeWorkout(context: Context, w: Workout, exerciseName: (String) -> String) {
        val end = w.endedAt ?: return
        val start = Instant.ofEpochMilli(w.startedAt)
        val finish = Instant.ofEpochMilli(maxOf(end, w.startedAt + 60_000))
        val rules = ZoneId.systemDefault().rules
        val sets = w.exercises.sumOf { it.sets.size }
        val notes = buildString {
            append("${w.exercises.size} exercícios · $sets séries")
            w.exercises.forEach { ex -> append("\n${ex.sets.size}× ${exerciseName(ex.exerciseId)}") }
        }.take(900)
        val record = ExerciseSessionRecord(
            startTime = start,
            startZoneOffset = rules.getOffset(start),
            endTime = finish,
            endZoneOffset = rules.getOffset(finish),
            metadata = Metadata.activelyRecorded(
                device = Device(type = Device.TYPE_PHONE),
                clientRecordId = w.id,
                clientRecordVersion = end,
            ),
            exerciseType = ExerciseSessionRecord.EXERCISE_TYPE_STRENGTH_TRAINING,
            title = w.name,
            notes = notes,
        )
        client(context).insertRecords(listOf(record))
    }

    suspend fun deleteWorkout(context: Context, id: String) {
        client(context).deleteRecords(ExerciseSessionRecord::class, emptyList(), listOf(id))
    }
}
