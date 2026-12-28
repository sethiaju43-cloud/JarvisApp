package com.jarvis.app

import java.util.TimeZone

/** Kis kaam ka ustad kaun */
enum class Ustad { MANA, TODO, YAAD, SAFAR, JAANKARI, SHANT, SANDESH, DRIVING, COPY, JAANCH, FILE, SETTING }

/**
 * Manager ka dimaag (pure code): ek baat sun kar tay karta hai ki kaam kis ustad ka hai.
 * null = manager ko pakka nahi, to purana raasta chalta hai.
 * Naya ustad jodo to JobDeskTest (hazri register) mein uske vaakya bhi likho.
 */
object JobDesk {
    private val YAD = Regex("\\byad(?=\\s+(?:dila|kar))", RegexOption.IGNORE_CASE)

    // bhejne/likhne wali baat doosre ustad ki hai
    private val SEND = Regex("bhej|भेज|likh|लिख|type|टाइप", RegexOption.IGNORE_CASE)

    /** "yad dila dena" = "yaad dila dena" */
    fun clean(text: String): String = YAD.replace(text, "yaad")

    fun pick(text: String, now: Long = System.currentTimeMillis(), zone: TimeZone = TimeZone.getDefault()): Ustad? {
        if (NegationGuard.blocks(text)) return Ustad.MANA
        val t = clean(text)
        // "yaad rakhna ..." yaaddasht ka kaam hai, wahi purana ustad kare
        if (ExplicitMemory.extract(t) != null) return null
        // todo aur reminder pehle: unke andar "volume kam karna" jaise shabd ho sakte hain
        if (TodoLogic.parse(t) != null) return Ustad.TODO
        if (ReminderLogic.parse(t, now, zone) != null) return Ustad.YAAD
        if (TripLogic.parse(t) != null || TripLogic.modeReply(t) != null) return Ustad.SAFAR
        if (DeviceInfoLogic.parse(t) != null) return Ustad.JAANKARI
        if (SetupCheckLogic.wants(t)) return Ustad.JAANCH
        if (SettingsMapLogic.wantsList(t) || SettingsMapLogic.find(t) != null) return Ustad.SETTING
        if (SEND.containsMatchIn(t)) return null
        if (LocalSkillsLogic.parse(t) is LocalCmd.ClipRead) return Ustad.COPY
        if (FileFindLogic.query(t) != null || FileCmdLogic.parse(t) != null) return Ustad.FILE
        if (QuietLogic.command(t) != null) return Ustad.SHANT
        if (NotificationLogic.parseCommand(t) != null) return Ustad.SANDESH
        if (DrivingLogic.parse(t) != null) return Ustad.DRIVING
        return null
    }
}
