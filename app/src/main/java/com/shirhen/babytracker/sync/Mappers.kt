package com.shirhen.babytracker.sync

import com.shirhen.babytracker.data.BabyProfile
import com.shirhen.babytracker.data.MilestoneMark
import com.shirhen.babytracker.data.Event
import com.shirhen.babytracker.data.EventType
import com.shirhen.babytracker.data.FeedKind
import com.shirhen.babytracker.data.Medication
import com.shirhen.babytracker.data.Weight

// Firestore returns whole numbers as Long and may omit fields written by older versions,
// so every read has a default.

private fun Map<String, Any?>.int(key: String) = (this[key] as? Number)?.toInt() ?: 0
private fun Map<String, Any?>.long(key: String) = (this[key] as? Number)?.toLong() ?: 0L
private fun Map<String, Any?>.bool(key: String) = this[key] as? Boolean ?: false
private fun Map<String, Any?>.str(key: String) = this[key] as? String

fun Event.toMap(): Map<String, Any?> = mapOf(
    "type" to type.name,
    "time" to time,
    "feedKind" to feedKind?.name,
    "leftMin" to leftMin,
    "rightMin" to rightMin,
    "breastTotalMin" to breastTotalMin,
    "lastSide" to lastSide,
    "breastSides" to breastSides,
    "medId" to medId,
    "medName" to medName,
    "checkScope" to checkScope,
    "cryLevel" to cryLevel,
    "alertLevel" to alertLevel,
    "gasLevel" to gasLevel,
    "tummyMin" to tummyMin,
    "symptoms" to symptoms,
    "tempC" to tempC,
    "formulaMl" to formulaMl,
    "expressedMl" to expressedMl,
    "wet" to wet,
    "dirty" to dirty,
    "pumpLeftMl" to pumpLeftMl,
    "pumpRightMl" to pumpRightMl,
    "durationMin" to durationMin,
    "note" to note,
    "createdBy" to createdBy,
    "updatedAt" to updatedAt,
    "deleted" to deleted,
)

fun eventFromMap(id: String, m: Map<String, Any?>): Event? {
    val type = m.str("type")?.let { runCatching { EventType.valueOf(it) }.getOrNull() } ?: return null
    return Event(
        id = id,
        type = type,
        time = m.long("time"),
        feedKind = m.str("feedKind")?.let { runCatching { FeedKind.valueOf(it) }.getOrNull() },
        leftMin = m.int("leftMin"),
        rightMin = m.int("rightMin"),
        breastTotalMin = m.int("breastTotalMin"),
        lastSide = m.str("lastSide"),
        breastSides = m.str("breastSides"),
        medId = m.str("medId"),
        medName = m.str("medName"),
        checkScope = m.str("checkScope"),
        cryLevel = (m["cryLevel"] as? Number)?.toInt(),
        alertLevel = (m["alertLevel"] as? Number)?.toInt(),
        gasLevel = (m["gasLevel"] as? Number)?.toInt(),
        tummyMin = (m["tummyMin"] as? Number)?.toInt(),
        symptoms = m.str("symptoms"),
        tempC = (m["tempC"] as? Number)?.toDouble(),
        formulaMl = m.int("formulaMl"),
        expressedMl = m.int("expressedMl"),
        wet = m.bool("wet"),
        dirty = m.bool("dirty"),
        pumpLeftMl = m.int("pumpLeftMl"),
        pumpRightMl = m.int("pumpRightMl"),
        durationMin = m.int("durationMin"),
        note = m.str("note") ?: "",
        createdBy = m.str("createdBy") ?: "",
        updatedAt = m.long("updatedAt"),
        deleted = m.bool("deleted"),
    )
}

fun Weight.toMap(): Map<String, Any?> = mapOf(
    "time" to time,
    "grams" to grams,
    "updatedAt" to updatedAt,
    "deleted" to deleted,
)

fun weightFromMap(id: String, m: Map<String, Any?>) = Weight(
    id = id,
    time = m.long("time"),
    grams = m.int("grams"),
    updatedAt = m.long("updatedAt"),
    deleted = m.bool("deleted"),
)

fun BabyProfile.toMap(): Map<String, Any?> = mapOf(
    "name" to name,
    "birthEpochDay" to birthEpochDay,
    "gestWeeks" to gestWeeks,
    "gestDays" to gestDays,
    "birthWeightG" to birthWeightG,
    "updatedAt" to updatedAt,
)

fun profileFromMap(m: Map<String, Any?>) = BabyProfile(
    id = 1,
    name = m.str("name") ?: "",
    birthEpochDay = (m["birthEpochDay"] as? Number)?.toLong(),
    gestWeeks = (m["gestWeeks"] as? Number)?.toInt() ?: 40,
    gestDays = m.int("gestDays"),
    birthWeightG = m.int("birthWeightG"),
    updatedAt = m.long("updatedAt"),
)

fun Medication.toMap(): Map<String, Any?> = mapOf(
    "name" to name,
    "dose" to dose,
    "times" to times,
    "active" to active,
    "updatedAt" to updatedAt,
    "deleted" to deleted,
)

fun medFromMap(id: String, m: Map<String, Any?>) = Medication(
    id = id,
    name = m.str("name") ?: "",
    dose = m.str("dose") ?: "",
    times = m.str("times") ?: "",
    active = m["active"] as? Boolean ?: true,
    updatedAt = m.long("updatedAt"),
    deleted = m.bool("deleted"),
)

fun MilestoneMark.toMap(): Map<String, Any?> = mapOf(
    "epochDay" to epochDay,
    "updatedAt" to updatedAt,
    "deleted" to deleted,
)

fun milestoneFromMap(id: String, m: Map<String, Any?>) = MilestoneMark(
    id = id,
    epochDay = m.long("epochDay"),
    updatedAt = m.long("updatedAt"),
    deleted = m["deleted"] as? Boolean ?: false,
)
